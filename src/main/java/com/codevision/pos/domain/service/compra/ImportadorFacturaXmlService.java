package com.codevision.pos.domain.service.compra;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoCodigoBarras;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.ProductoProveedor;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.catalogo.ProductoCodigoBarrasRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ProductoProveedorRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.compra.ImportacionFacturaLineaResponse;
import com.codevision.pos.domain.service.dto.compra.ImportacionFacturaXmlResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Importador de Facturas Electrónicas DIAN (Colombia) en formato UBL 2.1 (.xml o .zip).
 * Soporta tanto el documento directo {@code <Invoice>} como el sobre {@code <AttachedDocument>}
 * con el {@code <Invoice>} embebido en CDATA dentro de {@code cbc:Description}.
 */
@Service
@Transactional(readOnly = true)
public class ImportadorFacturaXmlService {

    private static final int MAX_XML_BYTES = 10 * 1024 * 1024; // 10 MB
    private static final int MAX_ZIP_ENTRIES = 25;

    private final ProveedorRepository proveedores;
    private final ProductoRepository productos;
    private final ProductoCodigoBarrasRepository codigosBarras;
    private final ProductoProveedorRepository productoProveedores;
    private final UsuarioRepository usuarios;
    private final HomologacionProveedorXmlService homologacionService;

    public ImportadorFacturaXmlService(ProveedorRepository proveedores,
                                       ProductoRepository productos,
                                       ProductoCodigoBarrasRepository codigosBarras,
                                       ProductoProveedorRepository productoProveedores,
                                       UsuarioRepository usuarios) {
        this(proveedores, productos, codigosBarras, productoProveedores, usuarios, null);
    }

    @Autowired
    public ImportadorFacturaXmlService(ProveedorRepository proveedores,
                                       ProductoRepository productos,
                                       ProductoCodigoBarrasRepository codigosBarras,
                                       ProductoProveedorRepository productoProveedores,
                                       UsuarioRepository usuarios,
                                       HomologacionProveedorXmlService homologacionService) {
        this.proveedores = proveedores;
        this.productos = productos;
        this.codigosBarras = codigosBarras;
        this.productoProveedores = productoProveedores;
        this.usuarios = usuarios;
        this.homologacionService = homologacionService;
    }

    public ImportacionFacturaXmlResponse analizarArchivo(String nombreArchivo, byte[] contenido, Long actorId) {
        validarActor(actorId);
        if (contenido == null || contenido.length == 0) {
            throw new IllegalArgumentException("El archivo XML o ZIP es obligatorio y no puede estar vacío");
        }
        if (contenido.length > MAX_XML_BYTES) {
            throw new IllegalArgumentException("El archivo supera el tamaño máximo permitido de 10 MB");
        }

        String safeName = (nombreArchivo == null || nombreArchivo.isBlank()) ? "factura.xml" : nombreArchivo.trim();
        byte[] xmlBytes = esZip(safeName, contenido) ? extraerXmlDeZip(contenido) : contenido;

        Document rootDoc = parseXmlSeguro(xmlBytes);
        Document invoiceDoc = resolverDocumentoFactura(rootDoc);
        Element root = invoiceDoc.getDocumentElement();
        if (root == null || !"Invoice".equalsIgnoreCase(localName(root))) {
            throw new IllegalArgumentException("El XML no corresponde a una Factura Electrónica UBL 2.1 (<Invoice> o <AttachedDocument>)");
        }

        List<String> advertencias = new ArrayList<>();

        String numeroFactura = childText(root, "ID");
        LocalDate fechaEmision = parseDate(childText(root, "IssueDate"));
        LocalDate fechaVencimiento = parseDate(childText(root, "DueDate"));
        String cufe = childText(root, "UUID");
        String moneda = Optional.ofNullable(childText(root, "DocumentCurrencyCode")).filter(s -> !s.isBlank()).orElse("COP");

        // Proveedor (AccountingSupplierParty)
        Element supplierParty = firstDescendant(root, "AccountingSupplierParty");
        String proveedorNit = extraerNitProveedor(supplierParty);
        String proveedorNombre = extraerNombreProveedor(supplierParty);
        String proveedorCorreo = firstDescendantText(supplierParty, "ElectronicMail");
        String proveedorTelefono = firstDescendantText(supplierParty, "Telephone");
        String proveedorDireccion = firstDescendantText(supplierParty, "Line");

        Proveedor proveedorEmparejado = buscarProveedorPorNit(proveedorNit);
        if (proveedorEmparejado == null && proveedorNit != null && !proveedorNit.isBlank()) {
            advertencias.add("No se encontró un proveedor con documento " + proveedorNit
                    + ". Puedes seleccionarlo manualmente o crearlo rápido antes de guardar.");
        }

        // Totales monetarios
        Element monetaryTotal = firstChild(root, "LegalMonetaryTotal");
        BigDecimal subtotalXml = parseMoney(childText(monetaryTotal, "LineExtensionAmount"), BigDecimal.ZERO);
        BigDecimal descuentoXml = parseMoney(childText(monetaryTotal, "AllowanceTotalAmount"), BigDecimal.ZERO);
        BigDecimal totalXml = parseMoney(childText(monetaryTotal, "PayableAmount"), BigDecimal.ZERO);
        BigDecimal impuestoXml = sumarImpuestosEncabezado(root);
        if (totalXml.signum() == 0 && subtotalXml.signum() > 0) {
            totalXml = subtotalXml.subtract(descuentoXml).add(impuestoXml).setScale(2, RoundingMode.HALF_UP);
        }

        // Líneas de factura
        List<Element> invoiceLines = directChildren(root, "InvoiceLine");
        if (invoiceLines.isEmpty()) {
            throw new IllegalArgumentException("La factura XML no contiene líneas (<InvoiceLine>)");
        }

        HomologacionProveedorXmlService.IndiceProveedor indiceProveedor =
                (homologacionService != null && proveedorEmparejado != null)
                        ? homologacionService.construirIndice(proveedorEmparejado.getIdProveedor())
                        : HomologacionProveedorXmlService.IndiceProveedor.VACIO;

        List<ImportacionFacturaLineaResponse> lineas = new ArrayList<>();
        int sinEmparejar = 0;
        for (int idx = 0; idx < invoiceLines.size(); idx++) {
            Element lineEl = invoiceLines.get(idx);
            ImportacionFacturaLineaResponse linea = mapearLinea(lineEl, idx + 1, proveedorEmparejado, indiceProveedor);
            if (linea.productoIdSugerido() == null) {
                sinEmparejar++;
            }
            lineas.add(linea);
        }

        if (sinEmparejar > 0) {
            advertencias.add(sinEmparejar + " de " + lineas.size()
                    + " líneas no se emparejaron automáticamente con el catálogo. Selecciónalas antes de guardar el borrador.");
        }

        return new ImportacionFacturaXmlResponse(
                safeName,
                numeroFactura,
                fechaEmision != null ? fechaEmision : LocalDate.now(),
                fechaVencimiento,
                cufe,
                moneda,
                proveedorNit,
                proveedorNombre,
                proveedorCorreo,
                proveedorTelefono,
                proveedorDireccion,
                proveedorEmparejado != null ? proveedorEmparejado.getIdProveedor() : null,
                proveedorEmparejado != null ? proveedorEmparejado.getRazonSocial() : null,
                subtotalXml,
                descuentoXml,
                impuestoXml,
                totalXml,
                lineas,
                advertencias);
    }

    private ImportacionFacturaLineaResponse mapearLinea(Element lineEl,
                                                        int fallbackIndex,
                                                        Proveedor proveedor,
                                                        HomologacionProveedorXmlService.IndiceProveedor indiceProveedor) {
        String numeroLinea = Optional.ofNullable(childText(lineEl, "ID")).filter(s -> !s.isBlank()).orElse(String.valueOf(fallbackIndex));
        BigDecimal cantidad = parseDecimal(childText(lineEl, "InvoicedQuantity"), 3, BigDecimal.ONE);
        if (cantidad.signum() <= 0) {
            cantidad = BigDecimal.ONE.setScale(3, RoundingMode.HALF_UP);
        }

        BigDecimal lineExtension = parseMoney(childText(lineEl, "LineExtensionAmount"), BigDecimal.ZERO);

        Element priceEl = firstChild(lineEl, "Price");
        BigDecimal priceAmount = parseDecimal(childText(priceEl, "PriceAmount"), 4, null);
        BigDecimal descuento = extraerDescuentoLinea(lineEl);

        if (priceAmount == null || priceAmount.signum() < 0) {
            BigDecimal bruto = lineExtension.add(descuento);
            priceAmount = bruto.divide(cantidad, 4, RoundingMode.HALF_UP);
        }

        Element taxTotalEl = firstChild(lineEl, "TaxTotal");
        BigDecimal impuesto = parseMoney(childText(taxTotalEl, "TaxAmount"), BigDecimal.ZERO);
        BigDecimal porcentajeImpuesto = parseDecimal(firstDescendantText(taxTotalEl, "Percent"), 2, BigDecimal.ZERO);

        BigDecimal totalLinea = lineExtension.add(impuesto).setScale(2, RoundingMode.HALF_UP);

        Element itemEl = firstChild(lineEl, "Item");
        String descripcionXml = Optional.ofNullable(childText(itemEl, "Description")).filter(s -> !s.isBlank())
                .orElse("Ítem " + numeroLinea);
        String codigoExterno = firstDescendantText(firstChild(itemEl, "SellersItemIdentification"), "ID");
        String codigoEstandar = firstDescendantText(firstChild(itemEl, "StandardItemIdentification"), "ID");

        EmparejamientoProducto match;
        if (homologacionService != null) {
            HomologacionProveedorXmlService.ResultadoEmparejamiento res =
                    homologacionService.emparejarConIndice(indiceProveedor, codigoExterno, codigoEstandar, descripcionXml);
            match = new EmparejamientoProducto(res.producto(), res.presentacionId(), res.metodo());
        } else {
            match = emparejarProducto(proveedor, codigoExterno, codigoEstandar);
        }

        return new ImportacionFacturaLineaResponse(
                numeroLinea,
                codigoExterno,
                codigoEstandar,
                descripcionXml,
                cantidad,
                priceAmount,
                descuento,
                impuesto,
                porcentajeImpuesto,
                totalLinea,
                match.producto() != null ? match.producto().getIdProducto() : null,
                match.producto() != null ? match.producto().getSku() : null,
                match.producto() != null ? match.producto().getDescripcion() : null,
                match.presentacionId(),
                match.metodo());
    }

    private EmparejamientoProducto emparejarProducto(Proveedor proveedor, String codigoExterno, String codigoEstandar) {
        List<String> candidatos = new ArrayList<>();
        if (codigoExterno != null && !codigoExterno.isBlank()) candidatos.add(codigoExterno.trim());
        if (codigoEstandar != null && !codigoEstandar.isBlank() && !candidatos.contains(codigoEstandar.trim())) {
            candidatos.add(codigoEstandar.trim());
        }

        // 1. Código de producto del proveedor (prioridad máxima: incluso conoce la presentación)
        if (proveedor != null) {
            for (String code : candidatos) {
                Optional<ProductoProveedor> assoc = productoProveedores
                        .findFirstByIdProveedorAndCodigoProductoProveedorIgnoreCaseAndActivoTrue(proveedor.getIdProveedor(), code);
                if (assoc.isPresent()) {
                    ProductoProveedor pp = assoc.get();
                    Optional<Producto> prod = productos.findById(pp.getIdProducto())
                            .filter(p -> Boolean.TRUE.equals(p.getActivo()));
                    if (prod.isPresent()) {
                        Long presId = pp.getPresentacion() != null ? pp.getPresentacion().getIdPresentacion() : null;
                        return new EmparejamientoProducto(prod.get(), presId, "CODIGO_PROVEEDOR");
                    }
                }
            }
        }

        // 2. Código de barras (EAN/GTIN)
        for (String code : candidatos) {
            Optional<ProductoCodigoBarras> barcode = codigosBarras.findByCodigoBarrasIgnoreCaseAndActivoTrue(code);
            if (barcode.isPresent() && Boolean.TRUE.equals(barcode.get().getProducto().getActivo())) {
                return new EmparejamientoProducto(barcode.get().getProducto(), null, "CODIGO_BARRAS");
            }
        }

        // 3. SKU interno
        for (String code : candidatos) {
            Optional<Producto> bySku = productos.findBySkuIgnoreCase(code)
                    .filter(p -> Boolean.TRUE.equals(p.getActivo()));
            if (bySku.isPresent()) {
                return new EmparejamientoProducto(bySku.get(), null, "SKU");
            }
        }

        return new EmparejamientoProducto(null, null, "NO_ENCONTRADO");
    }

    private Proveedor buscarProveedorPorNit(String nit) {
        if (nit == null || nit.isBlank()) return null;
        String baseNit = normalizarNit(nit);
        if (baseNit.isEmpty()) return null;
        List<Proveedor> candidatos = proveedores.findByNumeroDocumentoContainingIgnoreCase(baseNit);
        return candidatos.stream()
                .filter(p -> Boolean.TRUE.equals(p.getActivo()))
                .filter(p -> normalizarNit(p.getNumeroDocumento()).equals(baseNit))
                .findFirst()
                .orElseGet(() -> candidatos.stream()
                        .filter(p -> normalizarNit(p.getNumeroDocumento()).equals(baseNit))
                        .findFirst()
                        .orElse(null));
    }

    private Document resolverDocumentoFactura(Document doc) {
        Element root = doc.getDocumentElement();
        if (root == null) {
            throw new IllegalArgumentException("El documento XML está vacío");
        }
        String name = localName(root);
        if ("Invoice".equalsIgnoreCase(name)) {
            return doc;
        }
        if ("AttachedDocument".equalsIgnoreCase(name)) {
            Element attachment = firstDescendant(root, "Attachment");
            String embeddedXml = firstDescendantText(attachment, "Description");
            if (embeddedXml == null || embeddedXml.isBlank()) {
                throw new IllegalArgumentException("El AttachedDocument DIAN no contiene el XML de factura embebido");
            }
            return parseXmlSeguro(embeddedXml.trim().getBytes(StandardCharsets.UTF_8));
        }
        throw new IllegalArgumentException("Tipo de documento XML no soportado: <" + name + ">. Se esperaba <Invoice> o <AttachedDocument>.");
    }

    private byte[] extraerXmlDeZip(byte[] zipBytes) {
        byte[] bestXml = null;
        int entries = 0;
        long totalBytes = 0;

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entries++;
                if (entries > MAX_ZIP_ENTRIES) {
                    throw new IllegalArgumentException("El archivo ZIP contiene demasiadas entradas");
                }
                if (entry.isDirectory()) continue;
                String name = entry.getName().toLowerCase(Locale.ROOT);
                if (!name.endsWith(".xml")) continue;

                byte[] content = leerLimitado(zis, MAX_XML_BYTES - totalBytes);
                totalBytes += content.length;
                String preview = new String(content, 0, Math.min(content.length, 512), StandardCharsets.UTF_8);
                if (preview.contains("Invoice") || preview.contains("AttachedDocument")) {
                    bestXml = content;
                    if (preview.contains("<Invoice") || preview.contains(":Invoice")) {
                        break;
                    }
                } else if (bestXml == null) {
                    bestXml = content;
                }
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("No fue posible leer el archivo ZIP: " + ex.getMessage(), ex);
        }

        if (bestXml == null) {
            throw new IllegalArgumentException("El archivo ZIP no contiene ningún archivo .xml de factura");
        }
        return bestXml;
    }

    private byte[] leerLimitado(InputStream is, long maxRemaining) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        long readTotal = 0;
        int n;
        while ((n = is.read(buffer)) != -1) {
            readTotal += n;
            if (readTotal > maxRemaining) {
                throw new IllegalArgumentException("El contenido descomprimido del ZIP supera el límite de 10 MB");
            }
            baos.write(buffer, 0, n);
        }
        return baos.toByteArray();
    }

    private Document parseXmlSeguro(byte[] xmlBytes) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            return builder.parse(new ByteArrayInputStream(xmlBytes));
        } catch (Exception ex) {
            throw new IllegalArgumentException("El archivo XML no es válido o contiene estructuras no permitidas: " + ex.getMessage(), ex);
        }
    }

    private boolean esZip(String nombreArchivo, byte[] contenido) {
        if (nombreArchivo.toLowerCase(Locale.ROOT).endsWith(".zip")) return true;
        return contenido.length >= 2 && contenido[0] == 'P' && contenido[1] == 'K';
    }

    private String extraerNitProveedor(Element supplierParty) {
        String companyId = firstDescendantText(supplierParty, "CompanyID");
        if (companyId != null && !companyId.isBlank()) return companyId.trim();
        Element partyId = firstDescendant(supplierParty, "PartyIdentification");
        return firstDescendantText(partyId, "ID");
    }

    private String extraerNombreProveedor(Element supplierParty) {
        String reg = firstDescendantText(supplierParty, "RegistrationName");
        if (reg != null && !reg.isBlank()) return reg.trim();
        Element partyName = firstDescendant(supplierParty, "PartyName");
        return firstDescendantText(partyName, "Name");
    }

    private BigDecimal sumarImpuestosEncabezado(Element root) {
        BigDecimal total = BigDecimal.ZERO;
        for (Element taxTotal : directChildren(root, "TaxTotal")) {
            total = total.add(parseMoney(childText(taxTotal, "TaxAmount"), BigDecimal.ZERO));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal extraerDescuentoLinea(Element lineEl) {
        BigDecimal descuento = BigDecimal.ZERO;
        for (Element ac : directChildren(lineEl, "AllowanceCharge")) {
            String indicator = childText(ac, "ChargeIndicator");
            if ("false".equalsIgnoreCase(indicator)) {
                descuento = descuento.add(parseMoney(childText(ac, "Amount"), BigDecimal.ZERO));
            }
        }
        return descuento.setScale(2, RoundingMode.HALF_UP);
    }

    private void validarActor(Long actorId) {
        if (actorId == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario usuario = usuarios.findById(actorId)
                .orElseThrow(() -> new NoSuchElementException("No existe usuario " + actorId));
        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new AccessDeniedException("El usuario está inactivo");
        }
    }

    private String normalizarNit(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        int dash = trimmed.indexOf('-');
        String base = dash > 0 ? trimmed.substring(0, dash) : trimmed;
        return base.replaceAll("[^0-9A-Za-z]", "").toLowerCase(Locale.ROOT);
    }

    private LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            String trimmed = raw.trim();
            return LocalDate.parse(trimmed.length() > 10 ? trimmed.substring(0, 10) : trimmed);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private BigDecimal parseMoney(String raw, BigDecimal fallback) {
        return parseDecimal(raw, 2, fallback);
    }

    private BigDecimal parseDecimal(String raw, int scale, BigDecimal fallback) {
        if (raw == null || raw.isBlank()) return fallback == null ? null : fallback.setScale(scale, RoundingMode.HALF_UP);
        try {
            return new BigDecimal(raw.trim().replace(",", ".")).setScale(scale, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            return fallback == null ? null : fallback.setScale(scale, RoundingMode.HALF_UP);
        }
    }

    private String localName(Node node) {
        return node.getLocalName() != null ? node.getLocalName() : node.getNodeName();
    }

    private List<Element> directChildren(Element parent, String expectedLocalName) {
        if (parent == null) return List.of();
        List<Element> out = new ArrayList<>();
        NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node n = nodes.item(i);
            if (n instanceof Element el && expectedLocalName.equalsIgnoreCase(localName(el))) {
                out.add(el);
            }
        }
        return out;
    }

    private Element firstChild(Element parent, String expectedLocalName) {
        List<Element> children = directChildren(parent, expectedLocalName);
        return children.isEmpty() ? null : children.get(0);
    }

    private String childText(Element parent, String expectedLocalName) {
        Element child = firstChild(parent, expectedLocalName);
        return child == null ? null : child.getTextContent().trim();
    }

    private Element firstDescendant(Element parent, String expectedLocalName) {
        if (parent == null) return null;
        NodeList nodes = parent.getElementsByTagNameNS("*", expectedLocalName);
        if (nodes.getLength() > 0 && nodes.item(0) instanceof Element el) {
            return el;
        }
        NodeList fallback = parent.getElementsByTagName(expectedLocalName);
        if (fallback.getLength() > 0 && fallback.item(0) instanceof Element el) {
            return el;
        }
        return null;
    }

    private String firstDescendantText(Element parent, String expectedLocalName) {
        Element el = firstDescendant(parent, expectedLocalName);
        return el == null ? null : el.getTextContent().trim();
    }

    private record EmparejamientoProducto(Producto producto, Long presentacionId, String metodo) { }
}
