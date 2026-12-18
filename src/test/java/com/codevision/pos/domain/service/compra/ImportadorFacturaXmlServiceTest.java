package com.codevision.pos.domain.service.compra;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoCodigoBarras;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.ProductoProveedor;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.catalogo.ProductoCodigoBarrasRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ProductoProveedorRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.compra.ImportacionFacturaXmlResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImportadorFacturaXmlServiceTest {

    @Mock private ProveedorRepository proveedores;
    @Mock private ProductoRepository productos;
    @Mock private ProductoCodigoBarrasRepository codigosBarras;
    @Mock private ProductoProveedorRepository productoProveedores;
    @Mock private UsuarioRepository usuarios;

    private ImportadorFacturaXmlService service;

    private static final String SAMPLE_INVOICE_XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
                     xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2"
                     xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
              <cbc:ID>SETT9901</cbc:ID>
              <cbc:UUID>cufe-dian-9901</cbc:UUID>
              <cbc:IssueDate>2026-12-17</cbc:IssueDate>
              <cbc:DueDate>2027-01-16</cbc:DueDate>
              <cbc:DocumentCurrencyCode>COP</cbc:DocumentCurrencyCode>
              <cac:AccountingSupplierParty>
                <cac:Party>
                  <cac:PartyTaxScheme>
                    <cbc:RegistrationName>Distribuidora Lacteos Colombia SAS</cbc:RegistrationName>
                    <cbc:CompanyID>900123456</cbc:CompanyID>
                  </cac:PartyTaxScheme>
                  <cac:Contact>
                    <cbc:Telephone>3001112233</cbc:Telephone>
                    <cbc:ElectronicMail>facturacion@lacteos.co</cbc:ElectronicMail>
                  </cac:Contact>
                  <cac:PhysicalLocation>
                    <cac:Address>
                      <cac:AddressLine><cbc:Line>Calle 80 # 50-10</cbc:Line></cac:AddressLine>
                    </cac:Address>
                  </cac:PhysicalLocation>
                </cac:Party>
              </cac:AccountingSupplierParty>
              <cac:TaxTotal>
                <cbc:TaxAmount currencyID="COP">3800.00</cbc:TaxAmount>
              </cac:TaxTotal>
              <cac:LegalMonetaryTotal>
                <cbc:LineExtensionAmount currencyID="COP">40000.00</cbc:LineExtensionAmount>
                <cbc:AllowanceTotalAmount currencyID="COP">0.00</cbc:AllowanceTotalAmount>
                <cbc:PayableAmount currencyID="COP">43800.00</cbc:PayableAmount>
              </cac:LegalMonetaryTotal>
              <cac:InvoiceLine>
                <cbc:ID>1</cbc:ID>
                <cbc:InvoicedQuantity unitCode="94">10.000</cbc:InvoicedQuantity>
                <cbc:LineExtensionAmount currencyID="COP">20000.00</cbc:LineExtensionAmount>
                <cac:TaxTotal>
                  <cbc:TaxAmount currencyID="COP">3800.00</cbc:TaxAmount>
                  <cac:TaxSubtotal><cac:TaxCategory><cbc:Percent>19.00</cbc:Percent></cac:TaxCategory></cac:TaxSubtotal>
                </cac:TaxTotal>
                <cac:Item>
                  <cbc:Description>Leche Entera 1L</cbc:Description>
                  <cac:SellersItemIdentification><cbc:ID>PROV-LECHE-1</cbc:ID></cac:SellersItemIdentification>
                  <cac:StandardItemIdentification><cbc:ID>7702177022245</cbc:ID></cac:StandardItemIdentification>
                </cac:Item>
                <cac:Price><cbc:PriceAmount currencyID="COP">2000.00</cbc:PriceAmount></cac:Price>
              </cac:InvoiceLine>
              <cac:InvoiceLine>
                <cbc:ID>2</cbc:ID>
                <cbc:InvoicedQuantity unitCode="94">5.000</cbc:InvoicedQuantity>
                <cbc:LineExtensionAmount currencyID="COP">20000.00</cbc:LineExtensionAmount>
                <cac:Item>
                  <cbc:Description>Queso Campesino 500g</cbc:Description>
                  <cac:StandardItemIdentification><cbc:ID>7709998887776</cbc:ID></cac:StandardItemIdentification>
                </cac:Item>
                <cac:Price><cbc:PriceAmount currencyID="COP">4000.00</cbc:PriceAmount></cac:Price>
              </cac:InvoiceLine>
            </Invoice>
            """;

    @BeforeEach
    void setUp() {
        service = new ImportadorFacturaXmlService(proveedores, productos, codigosBarras, productoProveedores, usuarios);
        Empresa emp = new Empresa(); emp.setIdEmpresa(1L);
        Usuario actor = new Usuario(); actor.setIdUsuario(1L); actor.setEmpresa(emp); actor.setActivo(true);
        when(usuarios.findById(1L)).thenReturn(Optional.of(actor));
    }

    @Test
    void analizaFacturaUbl21YEmparejaProveedorYProductosPorCodigoProveedorYBarras() {
        Proveedor prov = new Proveedor();
        prov.setIdProveedor(7L); prov.setNumeroDocumento("900123456-1");
        prov.setRazonSocial("Distribuidora Lacteos Colombia SAS"); prov.setActivo(true);

        Producto leche = new Producto();
        leche.setIdProducto(1L); leche.setSku("LECHE-1L"); leche.setDescripcion("Leche Entera 1L"); leche.setActivo(true);

        Producto queso = new Producto();
        queso.setIdProducto(2L); queso.setSku("QUESO-500"); queso.setDescripcion("Queso Campesino"); queso.setActivo(true);

        ProductoProveedor assoc = new ProductoProveedor();
        assoc.setIdProveedor(7L); assoc.setIdProducto(1L); assoc.setCodigoProductoProveedor("PROV-LECHE-1"); assoc.setActivo(true);

        ProductoCodigoBarras barcodeQueso = new ProductoCodigoBarras();
        barcodeQueso.setCodigoBarras("7709998887776"); barcodeQueso.setProducto(queso); barcodeQueso.setActivo(true);

        when(proveedores.findByNumeroDocumentoContainingIgnoreCase("900123456")).thenReturn(List.of(prov));
        when(productoProveedores.findFirstByIdProveedorAndCodigoProductoProveedorIgnoreCaseAndActivoTrue(7L, "PROV-LECHE-1"))
                .thenReturn(Optional.of(assoc));
        when(productos.findById(1L)).thenReturn(Optional.of(leche));
        when(productoProveedores.findFirstByIdProveedorAndCodigoProductoProveedorIgnoreCaseAndActivoTrue(7L, "7709998887776"))
                .thenReturn(Optional.empty());
        when(codigosBarras.findByCodigoBarrasIgnoreCaseAndActivoTrue("7709998887776"))
                .thenReturn(Optional.of(barcodeQueso));

        ImportacionFacturaXmlResponse res = service.analizarArchivo(
                "SETT9901.xml", SAMPLE_INVOICE_XML.getBytes(StandardCharsets.UTF_8), 1L);

        assertThat(res.numeroFactura()).isEqualTo("SETT9901");
        assertThat(res.fechaEmision()).isEqualTo(LocalDate.of(2026, 12, 17));
        assertThat(res.cufe()).isEqualTo("cufe-dian-9901");
        assertThat(res.proveedorIdSugerido()).isEqualTo(7L);
        assertThat(res.totalXml()).isEqualByComparingTo("43800.00");
        assertThat(res.lineas()).hasSize(2);
        assertThat(res.lineas().get(0).productoIdSugerido()).isEqualTo(1L);
        assertThat(res.lineas().get(0).metodoEmparejamiento()).isEqualTo("CODIGO_PROVEEDOR");
        assertThat(res.lineas().get(1).productoIdSugerido()).isEqualTo(2L);
        assertThat(res.lineas().get(1).metodoEmparejamiento()).isEqualTo("CODIGO_BARRAS");
        assertThat(res.advertencias()).isEmpty();
    }

    @Test
    void extraeFacturaDesdeZipConAttachedDocumentDianCdata() throws Exception {
        String attachedDoc = """
                <?xml version="1.0" encoding="UTF-8"?>
                <AttachedDocument xmlns="urn:oasis:names:specification:ubl:schema:xsd:AttachedDocument-2"
                                  xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2"
                                  xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
                  <cac:Attachment>
                    <cac:ExternalReference>
                      <cbc:Description><![CDATA[%s]]></cbc:Description>
                    </cac:ExternalReference>
                  </cac:Attachment>
                </AttachedDocument>
                """.formatted(SAMPLE_INVOICE_XML);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            zos.putNextEntry(new ZipEntry("ad0900123456.xml"));
            zos.write(attachedDoc.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        when(proveedores.findByNumeroDocumentoContainingIgnoreCase(anyString())).thenReturn(List.of());
        when(codigosBarras.findByCodigoBarrasIgnoreCaseAndActivoTrue(anyString())).thenReturn(Optional.empty());
        when(productos.findBySkuIgnoreCase(anyString())).thenReturn(Optional.empty());

        ImportacionFacturaXmlResponse res = service.analizarArchivo("factura_dian.zip", baos.toByteArray(), 1L);

        assertThat(res.numeroFactura()).isEqualTo("SETT9901");
        assertThat(res.proveedorNit()).isEqualTo("900123456");
        assertThat(res.proveedorIdSugerido()).isNull();
        assertThat(res.lineas()).hasSize(2);
        assertThat(res.advertencias()).hasSize(2);
    }

    @Test
    void rechazaXmlConDoctypeXxe() {
        String maliciousXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
                <Invoice><cbc:ID>&xxe;</cbc:ID></Invoice>
                """;

        assertThatThrownBy(() -> service.analizarArchivo("bad.xml", maliciousXml.getBytes(StandardCharsets.UTF_8), 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no es válido");
    }
}
