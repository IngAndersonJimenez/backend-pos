package com.codevision.pos.domain.service.compra;

import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ProductoProveedorRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.compra.ImportacionFacturaXmlResponse;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImportadorFacturaPdfDianServiceTest {

    @Mock private ProveedorRepository proveedores;
    @Mock private ProductoRepository productos;
    @Mock private ProductoProveedorRepository productoProveedores;
    @Mock private UsuarioRepository usuarios;

    private ImportadorFacturaPdfDianService service;

    @BeforeEach
    void setUp() {
        service = new ImportadorFacturaPdfDianService(proveedores, productos, productoProveedores, usuarios);
    }

    @Test
    void analizaPdfRepresentacionGraficaDianConLineasPartidasYFormatoColombiano() throws IOException {
        Usuario actor = new Usuario();
        actor.setIdUsuario(1L);
        actor.setActivo(true);
        when(usuarios.findById(1L)).thenReturn(Optional.of(actor));

        Proveedor prov = new Proveedor();
        prov.setIdProveedor(7L);
        prov.setNumeroDocumento("900378088");
        prov.setRazonSocial("LA NACIONAL AV AMERICAS");
        prov.setActivo(true);
        when(proveedores.findByNumeroDocumentoContainingIgnoreCase("900378088")).thenReturn(List.of(prov));

        byte[] pdf = crearPdf(List.of(
                "DIAN FACTURA ELECTRONICA DE VENTA",
                "Representacion Grafica",
                "Datos del Documento",
                "Codigo Unico de Factura - CUFE :",
                "7b30f2678fab0fc6ce6ebc59df5e5036060655b1dd047a91f4a865b8cfcca9c4a63a340f624bc002e81600da3f8ea8c5",
                "Numero de Factura: L42-261025",
                "Fecha de Emision: 31/12/2026",
                "Datos del Emisor / Vendedor",
                "Razon Social: LA NACIONAL AV AMERICAS",
                "Nit del Emisor: 900378088",
                "Correo: Contabilidad@lanacionaldelicores.com",
                "Datos del Adquiriente / Comprador",
                "Nombre o Razon Social: SUPERMERCADO AYJ",
                "Detalles de Productos",
                "Nro. Codigo Descripcion U/M Cantidad Precio unitario Descuento Recargo IVA % Precio unitario de venta",
                "1 3000 CLUB COLOMBIA ROJA LA",
                "TA NIU 2,00 $ 64.000,00 $ 0,00 $ 0,00 $ 16.537,35 19.00 $ 87.038,66",
                "2 6885 LYM BLUE SELECTION NIU 1,00 $ 84.400,00 $ 0,00 $ 0,00 $ 5.372,53 19.00 $ 28.276,47",
                "3 7000 CLUB COLOMBIA DORAD",
                "A LATA NIU 3,00 $ 65.900,00 $ 0,00 $ 0,00 $ 25.936,44 19.00 $ 136.507,56"
        ));

        ImportacionFacturaXmlResponse res = service.analizarPdf("L42-261025.pdf", pdf, 1L);

        assertThat(res.numeroFactura()).isEqualTo("L42-261025");
        assertThat(res.fechaEmision()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(res.proveedorNit()).isEqualTo("900378088");
        assertThat(res.proveedorIdSugerido()).isEqualTo(7L);
        assertThat(res.cufe()).startsWith("7b30f2678fab0fc6");
        assertThat(res.lineas()).hasSize(3);
        assertThat(res.lineas().get(0).codigoExterno()).isEqualTo("3000");
        assertThat(res.lineas().get(0).descripcionXml()).contains("CLUB COLOMBIA ROJA");
        assertThat(res.lineas().get(0).cantidad()).isEqualByComparingTo("2.000");
        assertThat(res.lineas().get(0).costoUnitario()).isEqualByComparingTo("64000.0000");
        assertThat(res.lineas().get(0).impuesto()).isEqualByComparingTo("16537.35");
        assertThat(res.lineas().get(0).totalLinea()).isEqualByComparingTo("87038.66");
        assertThat(res.advertencias()).anyMatch(a -> a.contains("PDF"));
    }

    @Test
    void rechazaArchivoQueNoEsPdf() {
        Usuario actor = new Usuario();
        actor.setIdUsuario(1L);
        actor.setActivo(true);
        when(usuarios.findById(1L)).thenReturn(Optional.of(actor));

        assertThatThrownBy(() -> service.analizarPdf("fake.pdf", "<Invoice/>".getBytes(), 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("PDF válido");
    }

    @Test
    void convierteFormatoNumericoColombiano() {
        assertThat(ImportadorFacturaPdfDianService.parseNumeroColombiano("$ 64.000,00"))
                .isEqualByComparingTo(new BigDecimal("64000.00"));
        assertThat(ImportadorFacturaPdfDianService.parseNumeroColombiano("2,00"))
                .isEqualByComparingTo(new BigDecimal("2.00"));
    }

    private static byte[] crearPdf(List<String> lines) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 8);
                cs.newLineAtOffset(20, 760);
                cs.setLeading(12f);
                for (String line : lines) {
                    cs.showText(line);
                    cs.newLine();
                }
                cs.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }
}
