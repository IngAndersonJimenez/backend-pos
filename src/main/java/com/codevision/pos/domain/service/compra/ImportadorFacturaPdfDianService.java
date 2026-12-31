package com.codevision.pos.domain.service.compra;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.ProductoProveedor;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ProductoProveedorRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.compra.ImportacionFacturaLineaResponse;
import com.codevision.pos.domain.service.dto.compra.ImportacionFacturaXmlResponse;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Importador de Representación Gráfica PDF de Factura Electrónica DIAN (Colombia).
 * <p>
 * Opera de forma independiente a {@link ImportadorFacturaXmlService} sin alterar
 * el comportamiento de importación .xml/.zip (UBL 2.1).
 */
@Service
@Transactional(readOnly = true)
public class ImportadorFacturaPdfDianService {

    private static final int MAX_PDF_BYTES = 10 * 1024 * 1024; // 10 MB
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final Pattern NUMERO_FACTURA = Pattern.compile("N[uú]mero\\s+de\\s+Factura\\s*:?\\s*([A-Za-z0-9\\-_]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern FECHA_EMISION = Pattern.compile("Fecha\\s+de\\s+Emisi[oó]n\\s*:?\\s*(\\d{2}/\\d{2}/\\d{4}|\\d{4}-\\d{2}-\\d{2})", Pattern.CASE_INSENSITIVE);
    private static final Pattern FECHA_VENCIMIENTO = Pattern.compile("Fecha\\s+de\\s+Vencimiento\\s*:?\\s*(\\d{2}/\\d{2}/\\d{4}|\\d{4}-\\d{2}-\\d{2})", Pattern.CASE_INSENSITIVE);
    private static final Pattern CUFE_HEX = Pattern.compile("\\b([0-9a-f]{64,128})\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern NIT_EMISOR = Pattern.compile("Nit\\s+del\\s+Emisor\\s*:?\\s*([0-9.\\-]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern RAZON_SOCIAL = Pattern.compile("Raz[oó]n\\s+Social\\s*:?\\s*([^\\r\\n]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CORREO = Pattern.compile("Correo\\s*:?\\s*([A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,})", Pattern.CASE_INSENSITIVE);
    private static final Pattern TELEFONO = Pattern.compile("Tel[eé]fono\\s*(?:/\\s*M[oó]vil)?\\s*:?\\s*([0-9+()\\-\\s]{6,25})", Pattern.CASE_INSENSITIVE);
    private static final Pattern DIRECCION = Pattern.compile("Direcci[oó]n\\s*:?\\s*([^\\r\\n]+)", Pattern.CASE_INSENSITIVE);

    // Inicio de fila en "Detalles de Productos": Nro, Código, Descripción...
    private static final Pattern ROW_START = Pattern.compile("^\\s*(\\d{1,4})\\s+([A-Za-z0-9\\-_./]{1,40})\\s+(.+)$");
    // Cola numérica típica DIAN: U/M  Cant  $ Precio  $ Desc  $ Recargo  $ IVA  %  [INC  %]  $ Total
    private static final Pattern ROW_NUMERIC_TAIL = Pattern.compile(
            "\\s+(NIU|EA|KGM|GRM|LTR|MLT|MTR|BX|PK|SET|94|WSD|[A-Z]{2,3})\\s+" +
                    "([0-9.,]+)\\s+" +
                    "\\$?\\s*([0-9.,]+)\\s+" +
                    "\\$?\\s*([0-9.,]+)\\s+" +
                    "\\$?\\s*([0-9.,]+)\\s+" +
                    "(?:\\$?\\s*([0-9.,]+)\\s+([0-9.,]+)%?\\s*)?" +
                    "(?:\\$?\\s*([0-9.,]+)\\s+([0-9.,]+)%?\\s*)?" +
                    "\\$?\\s*([0-9.,]+)\\s*$"
    );

    private final ProveedorRepository proveedores;
    private final ProductoRepository productos;
    private final ProductoProveedorRepository productoProveedores;
    private final UsuarioRepository usuarios;
    private final HomologacionProveedorXmlService homologacionService;

    public ImportadorFacturaPdfDianService(ProveedorRepository proveedores,
                                           ProductoRepository productos,
                                           ProductoProveedorRepository productoProveedores,
                                           UsuarioRepository usuarios) {
        this(proveedores, productos, productoProveedores, usuarios, null);
    }

    @Autowired
    public ImportadorFacturaPdfDianService(ProveedorRepository proveedores,
                                           ProductoRepository productos,
                                           ProductoProveedorRepository productoProveedores,
                                           UsuarioRepository usuarios,
                                           HomologacionProveedorXmlService homologacionService) {
        this.proveedores = proveedores;
        this.productos = productos;
        this.productoProveedores = productoProveedores;
        this.usuarios = usuarios;
        this.homologacionService = homologacionService;
    }

    public ImportacionFacturaXmlResponse analizarPdf(String nombreArchivo, byte[] contenido, Long actorId) {
        Usuario actor = validarActor(actorId);
        if (contenido == null || contenido.length == 0) {
            throw new IllegalArgumentException("El archivo PDF es obligatorio y no puede estar vacío");
        }
        if (contenido.length > MAX_PDF_BYTES) {
            throw new IllegalArgumentException("El archivo supera el tamaño máximo permitido de 10 MB");
        }
        if (!tieneCabeceraPdf(contenido)) {
            throw new IllegalArgumentException("El archivo adjunto no corresponde a un PDF válido");
        }

        String text = extraerTexto(contenido);
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "El PDF no contiene texto seleccionable (posiblemente es una imagen escaneada). Usa el archivo .xml o .zip de la DIAN."
            );
        }

        String safeName = (nombreArchivo == null || nombreArchivo.isBlank()) ? "factura.pdf" : nombreArchivo.trim();
        List<String> advertencias = new ArrayList<>();
        advertencias.add("Factura leída desde PDF (Representación Gráfica DIAN). Verifica cantidades, costos e impuestos antes de contabilizar.");

        String seccionEmisor = extraerSeccion(text, "Datos del Emisor", "Datos del Adquiriente");
        String seccionDoc = extraerSeccion(text, "Datos del Documento", "Datos del Emisor");
        if (seccionDoc.isBlank()) seccionDoc = text;
        if (seccionEmisor.isBlank()) seccionEmisor = text;

        String numeroFactura = buscar(NUMERO_FACTURA, seccionDoc);
        LocalDate fechaEmision = parseFecha(buscar(FECHA_EMISION, seccionDoc));
        LocalDate fechaVencimiento = parseFecha(buscar(FECHA_VENCIMIENTO, seccionDoc));
        String cufe = buscar(CUFE_HEX, seccionDoc);
        String proveedorNit = normalizarNit(buscar(NIT_EMISOR, seccionEmisor));
        String proveedorNombre = limpiarTexto(buscar(RAZON_SOCIAL, seccionEmisor));
        String proveedorCorreo = buscar(CORREO, seccionEmisor);
        String proveedorTelefono = limpiarTexto(buscar(TELEFONO, seccionEmisor));
        String proveedorDireccion = limpiarTexto(buscar(DIRECCION, seccionEmisor));

        if (proveedorDireccion != null) {
            int telIdx = proveedorDireccion.toLowerCase(Locale.ROOT).indexOf("tel");
            if (telIdx > 0) proveedorDireccion = proveedorDireccion.substring(0, telIdx).trim();
        }

        Proveedor proveedorSugerido = buscarProveedorPorNit(proveedorNit);

        HomologacionProveedorXmlService.IndiceProveedor indiceProveedor =
                (homologacionService != null && proveedorSugerido != null)
                        ? homologacionService.construirIndice(proveedorSugerido.getIdProveedor())
                        : HomologacionProveedorXmlService.IndiceProveedor.VACIO;

        List<ImportacionFacturaLineaResponse> lineas = parsearLineas(text, proveedorSugerido, indiceProveedor);
        if (lineas.isEmpty()) {
            advertencias.add("No se pudieron detectar líneas automáticamente en la tabla 'Detalles de Productos'. Agrégalas manualmente o usa el archivo .xml/.zip.");
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;
        BigDecimal impuesto = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        for (ImportacionFacturaLineaResponse linea : lineas) {
            BigDecimal gross = linea.cantidad().multiply(linea.costoUnitario()).setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(gross);
            descuento = descuento.add(linea.descuento());
            impuesto = impuesto.add(linea.impuesto());
            total = total.add(linea.totalLinea());
        }

        if (fechaEmision == null) {
            fechaEmision = LocalDate.now();
            advertencias.add("No se detectó fecha de emisión en el PDF; se asignó la fecha actual.");
        }

        return new ImportacionFacturaXmlResponse(
                safeName,
                numeroFactura != null ? numeroFactura : "",
                fechaEmision,
                fechaVencimiento,
                cufe,
                "COP",
                proveedorNit,
                proveedorNombre,
                proveedorCorreo,
                proveedorTelefono,
                proveedorDireccion,
                proveedorSugerido != null ? proveedorSugerido.getIdProveedor() : null,
                proveedorSugerido != null ? proveedorSugerido.getRazonSocial() : null,
                subtotal.setScale(2, RoundingMode.HALF_UP),
                descuento.setScale(2, RoundingMode.HALF_UP),
                impuesto.setScale(2, RoundingMode.HALF_UP),
                total.setScale(2, RoundingMode.HALF_UP),
                lineas,
                advertencias
        );
    }

    private List<ImportacionFacturaLineaResponse> parsearLineas(String fullText,
                                                                Proveedor proveedor,
                                                                HomologacionProveedorXmlService.IndiceProveedor indiceProveedor) {
        String section = extraerSeccion(fullText, "Detalles de Productos", "Totales");
        if (section.isBlank()) {
            section = extraerSeccion(fullText, "Detalles de Productos", "Descuentos y Recargos");
        }
        if (section.isBlank()) {
            section = extraerSeccion(fullText, "Detalles de Productos", "Valor Total");
        }
        if (section.isBlank()) {
            int idx = fullText.toLowerCase(Locale.ROOT).indexOf("detalles de productos");
            if (idx < 0) return List.of();
            section = fullText.substring(idx);
        }

        String[] rawLines = section.split("\\r?\\n");
        List<String> mergedRows = new ArrayList<>();
        StringBuilder current = null;

        for (String raw : rawLines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.startsWith("detalles de productos")
                    || lower.startsWith("nro.")
                    || lower.startsWith("impuestos")
                    || lower.startsWith("precio")
                    || lower.startsWith("unitario de")
                    || lower.startsWith("venta")
                    || lower.startsWith("descuento")
                    || lower.startsWith("recargo")) {
                continue;
            }
            if (lower.startsWith("subtotal")
                    || lower.startsWith("total factura")
                    || lower.startsWith("valor total")
                    || lower.startsWith("datos totales")
                    || lower.startsWith("notas")) {
                break;
            }

            if (ROW_START.matcher(line).matches()) {
                if (current != null) mergedRows.add(current.toString());
                current = new StringBuilder(line);
            } else if (current != null) {
                // Une fragmentos de descripciones partidas entre líneas (ej. "ROJA LA" + "TA")
                current.append(' ').append(line);
            }
        }
        if (current != null) mergedRows.add(current.toString());

        List<ImportacionFacturaLineaResponse> result = new ArrayList<>();
        for (String row : mergedRows) {
            ImportacionFacturaLineaResponse parsed = parsearFila(row, proveedor, indiceProveedor);
            if (parsed != null) {
                result.add(parsed);
            }
        }
        return result;
    }

    private ImportacionFacturaLineaResponse parsearFila(String row,
                                                        Proveedor proveedor,
                                                        HomologacionProveedorXmlService.IndiceProveedor indiceProveedor) {
        Matcher startMatcher = ROW_START.matcher(row);
        if (!startMatcher.matches()) return null;

        String numeroLinea = startMatcher.group(1);
        String codigoExterno = startMatcher.group(2);
        String rest = startMatcher.group(3);

        Matcher tailMatcher = ROW_NUMERIC_TAIL.matcher(rest);
        if (!tailMatcher.find()) return null;

        String descripcionRaw = rest.substring(0, tailMatcher.start()).trim();
        String descripcion = descripcionRaw.replaceAll("\\s+", " ");
        BigDecimal cantidad = parseNumeroColombiano(tailMatcher.group(2));
        BigDecimal costoUnitario = parseNumeroColombiano(tailMatcher.group(3));
        BigDecimal descuento = parseNumeroColombiano(tailMatcher.group(4));
        BigDecimal ivaValor = tailMatcher.group(6) != null ? parseNumeroColombiano(tailMatcher.group(6)) : BigDecimal.ZERO;
        BigDecimal ivaPct = tailMatcher.group(7) != null ? parseNumeroColombiano(tailMatcher.group(7)) : BigDecimal.ZERO;
        BigDecimal incValor = tailMatcher.group(8) != null ? parseNumeroColombiano(tailMatcher.group(8)) : BigDecimal.ZERO;
        BigDecimal totalLinea = parseNumeroColombiano(tailMatcher.group(10));

        if (cantidad.signum() <= 0) return null;

        BigDecimal impuestoTotal = ivaValor.add(incValor).setScale(2, RoundingMode.HALF_UP);
        Long productoId = null;
        String skuSugerido = null;
        String descripcionSugerida = null;
        Long presentacionId = null;
        String metodo = "NO_ENCONTRADO";

        if (homologacionService != null) {
            HomologacionProveedorXmlService.ResultadoEmparejamiento res =
                    homologacionService.emparejarConIndice(indiceProveedor, codigoExterno, null, descripcion);
            if (res != null && res.producto() != null) {
                Producto p = res.producto();
                productoId = p.getIdProducto();
                skuSugerido = p.getSku();
                descripcionSugerida = p.getDescripcion();
                presentacionId = res.presentacionId();
                metodo = res.metodo();
            }
        } else if (proveedor != null && codigoExterno != null && !codigoExterno.isBlank()) {
            Optional<ProductoProveedor> pp = productoProveedores
                    .findFirstByIdProveedorAndCodigoProductoProveedorIgnoreCaseAndActivoTrue(proveedor.getIdProveedor(), codigoExterno);
            if (pp.isPresent()) {
                Optional<Producto> prod = productos.findById(pp.get().getIdProducto())
                        .filter(p -> Boolean.TRUE.equals(p.getActivo()));
                if (prod.isPresent()) {
                    Producto p = prod.get();
                    productoId = p.getIdProducto();
                    skuSugerido = p.getSku();
                    descripcionSugerida = p.getDescripcion();
                    presentacionId = pp.get().getPresentacion() != null ? pp.get().getPresentacion().getIdPresentacion() : null;
                    metodo = "CODIGO_PROVEEDOR";
                }
            }
        }
        if (productoId == null && codigoExterno != null && !codigoExterno.isBlank()) {
            Optional<Producto> porSku = productos.findBySkuIgnoreCase(codigoExterno.trim());
            if (porSku.isPresent() && Boolean.TRUE.equals(porSku.get().getActivo())) {
                Producto p = porSku.get();
                productoId = p.getIdProducto();
                skuSugerido = p.getSku();
                descripcionSugerida = p.getDescripcion();
                metodo = "SKU";
            }
        }

        return new ImportacionFacturaLineaResponse(
                numeroLinea,
                codigoExterno,
                null,
                descripcion,
                cantidad.setScale(3, RoundingMode.HALF_UP),
                costoUnitario.setScale(4, RoundingMode.HALF_UP),
                descuento.setScale(2, RoundingMode.HALF_UP),
                impuestoTotal,
                ivaPct.setScale(2, RoundingMode.HALF_UP),
                totalLinea.setScale(2, RoundingMode.HALF_UP),
                productoId,
                skuSugerido,
                descripcionSugerida,
                presentacionId,
                metodo
        );
    }

    private String extraerTexto(byte[] contenido) {
        try (PDDocument document = Loader.loadPDF(contenido)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(document);
        } catch (IOException ex) {
            throw new IllegalArgumentException("No fue posible leer el archivo PDF: " + ex.getMessage(), ex);
        }
    }

    private Proveedor buscarProveedorPorNit(String nit) {
        if (nit == null || nit.isBlank()) return null;
        String baseNit = normalizarNit(nit);
        if (baseNit == null || baseNit.isBlank()) return null;
        List<Proveedor> candidatos = proveedores.findByNumeroDocumentoContainingIgnoreCase(baseNit);
        return candidatos.stream()
                .filter(p -> Boolean.TRUE.equals(p.getActivo()))
                .filter(p -> baseNit.equals(normalizarNit(p.getNumeroDocumento())))
                .findFirst()
                .orElseGet(() -> candidatos.stream()
                        .filter(p -> baseNit.equals(normalizarNit(p.getNumeroDocumento())))
                        .findFirst()
                        .orElse(null));
    }

    private Usuario validarActor(Long actorId) {
        if (actorId == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario u = usuarios.findById(actorId)
                .orElseThrow(() -> new NoSuchElementException("No existe usuario " + actorId));
        if (!Boolean.TRUE.equals(u.getActivo())) {
            throw new AccessDeniedException("El usuario está inactivo");
        }
        return u;
    }

    private static boolean tieneCabeceraPdf(byte[] contenido) {
        return contenido.length >= 5
                && contenido[0] == '%'
                && contenido[1] == 'P'
                && contenido[2] == 'D'
                && contenido[3] == 'F'
                && contenido[4] == '-';
    }

    private static String extraerSeccion(String text, String inicio, String fin) {
        String lower = text.toLowerCase(Locale.ROOT);
        int start = lower.indexOf(inicio.toLowerCase(Locale.ROOT));
        if (start < 0) return "";
        int end = lower.indexOf(fin.toLowerCase(Locale.ROOT), start + inicio.length());
        return end > start ? text.substring(start, end) : text.substring(start);
    }

    private static String buscar(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        return m.find() ? m.group(1).trim() : null;
    }

    private static String limpiarTexto(String raw) {
        if (raw == null) return null;
        String cleaned = raw.replaceAll("\\s+", " ").trim();
        return cleaned.isEmpty() ? null : cleaned;
    }

    private static String normalizarNit(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String digits = raw.trim().replace(".", "").split("-")[0].replaceAll("[^0-9]", "");
        return digits.isEmpty() ? null : digits;
    }

    private static LocalDate parseFecha(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return raw.contains("/") ? LocalDate.parse(raw.trim(), DMY) : LocalDate.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    static BigDecimal parseNumeroColombiano(String raw) {
        if (raw == null || raw.isBlank()) return BigDecimal.ZERO;
        String cleaned = raw.replace("$", "").replace(" ", "").trim();
        int lastComma = cleaned.lastIndexOf(',');
        int lastDot = cleaned.lastIndexOf('.');
        if (lastComma > lastDot) {
            // Formato colombiano: 64.000,00 -> 64000.00
            cleaned = cleaned.replace(".", "").replace(',', '.');
        } else if (lastDot > lastComma && lastComma >= 0) {
            // Formato inglés: 64,000.00 -> 64000.00
            cleaned = cleaned.replace(",", "");
        } else if (lastComma >= 0) {
            cleaned = cleaned.replace(',', '.');
        }
        try {
            return new BigDecimal(cleaned);
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }
}
