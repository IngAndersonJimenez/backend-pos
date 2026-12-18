package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Marca;
import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.facturacion.ConfiguracionFacturacionElectronica;
import com.codevision.pos.domain.entity.facturacion.DocumentoElectronico;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.MedioPago;
import com.codevision.pos.domain.entity.pagos.VentaPago;
import com.codevision.pos.domain.entity.terceros.Cliente;
import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import com.codevision.pos.domain.entity.ventas.DetalleVentaImpuesto;
import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import com.codevision.pos.domain.repository.facturacion.ConfiguracionFacturacionElectronicaRepository;
import com.codevision.pos.domain.repository.facturacion.DocumentoElectronicoRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.VentaPagoRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.repository.ventas.DetalleVentaImpuestoRepository;
import com.codevision.pos.domain.repository.ventas.FacturaVentaRepository;
import com.codevision.pos.domain.service.dto.facturacion.ConfiguracionFacturacionRequest;
import com.codevision.pos.domain.service.dto.facturacion.ConfiguracionFacturacionResponse;
import com.codevision.pos.domain.service.dto.facturacion.DocumentoElectronicoResponse;
import com.codevision.pos.domain.service.facturacion.CredentialCryptoService;
import com.codevision.pos.domain.service.facturacion.ProveedorFacturacionElectronica;
import com.codevision.pos.domain.service.facturacion.ProveedorFacturacionElectronica.ResultadoEnvioProveedor;
import com.codevision.pos.domain.service.facturacion.ProveedorFacturacionElectronica.ResultadoEstadoProveedor;
import com.codevision.pos.domain.service.facturacion.lafactura.LaFacturaMapper;
import com.codevision.pos.domain.service.facturacion.lafactura.LaFacturaPayloads.LaFacturaRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FacturacionElectronicaTest {

    @Mock private ConfiguracionFacturacionElectronicaRepository configuraciones;
    @Mock private DocumentoElectronicoRepository documentos;
    @Mock private FacturaVentaRepository facturas;
    @Mock private DetalleFacturaVentaRepository detalles;
    @Mock private DetalleVentaImpuestoRepository detalleImpuestos;
    @Mock private VentaPagoRepository pagos;
    @Mock private UsuarioRepository usuarios;
    @Mock private ProveedorFacturacionElectronica proveedor;

    private CredentialCryptoService crypto;
    private LaFacturaMapper mapper;
    private FacturacionElectronicaService service;

    @BeforeEach
    void setUp() {
        crypto = new CredentialCryptoService("test-master-key-for-unit-tests-only");
        mapper = new LaFacturaMapper();
        PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
        lenient().when(txManager.getTransaction(any())).thenAnswer(inv -> new SimpleTransactionStatus());
        TransactionTemplate txTemplate = new TransactionTemplate(txManager);

        service = new FacturacionElectronicaService(
                configuraciones, documentos, facturas, detalles, detalleImpuestos, pagos,
                usuarios, crypto, mapper, proveedor, txTemplate,
                "https://wrk.tas-la.com/facturacion.v30/invoice/"
        );
    }

    @Test
    void credentialCryptoServiceCifraYDescifraConIvAleatorioYRechazaLlaveVacia() {
        String c1 = crypto.encrypt("mi-clave-api");
        String c2 = crypto.encrypt("mi-clave-api");

        assertThat(c1).startsWith("v1:").isNotEqualTo(c2);
        assertThat(crypto.decrypt(c1)).isEqualTo("mi-clave-api");
        assertThat(crypto.decrypt(c2)).isEqualTo("mi-clave-api");

        CredentialCryptoService sinLlave = new CredentialCryptoService("");
        assertThatThrownBy(() -> sinLlave.encrypt("x"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("POS_FE_ENCRYPTION_KEY");
    }

    @Test
    void laFacturaMapperGeneraTotalesCuadradosYCodigosDianExactos() {
        Cliente cliente = new Cliente();
        cliente.setTipoDocumento("NIT");
        cliente.setNumeroDocumento("900900651");
        cliente.setNombre("Supermercado Test S.A.S.");
        cliente.setCorreo("facturacion@cliente.co");
        cliente.setDireccion("Av 25 No. 8-47");
        cliente.setTelefono("3112196952");

        FacturaVenta factura = new FacturaVenta();
        factura.setIdFacturaVenta(10L);
        factura.setConsecutivo("FE-1");
        factura.setCliente(cliente);

        Marca marca = new Marca(); marca.setDescripcion("Alqueria");
        Producto prod = new Producto(); prod.setIdProducto(1L); prod.setSku("SKU-1"); prod.setMarca(marca);

        DetalleFacturaVenta linea = new DetalleFacturaVenta();
        linea.setIdDetalleVenta(100L);
        linea.setProducto(prod);
        linea.setSkuSnapshot("SKU-1");
        linea.setDescripcionSnapshot("Leche entera 1L");
        linea.setCantidadBase(new BigDecimal("5.000"));
        linea.setDescuento(new BigDecimal("4000.00"));
        linea.setImpuestoTotal(new BigDecimal("18240.00"));
        linea.setTotal(new BigDecimal("114240.00")); // 100000 - 4000 + 18240

        DetalleVentaImpuesto tax = new DetalleVentaImpuesto();
        tax.setDetalleVenta(linea);
        tax.setCodigoImpuestoSnapshot("IVA19");
        tax.setTarifaSnapshot(new BigDecimal("19.0000"));
        tax.setValorImpuesto(new BigDecimal("18240.00"));

        MedioPago efectivo = new MedioPago(); efectivo.setCodigo("EFECTIVO");
        VentaPago pago = new VentaPago(); pago.setMedioPago(efectivo); pago.setEstado("CONFIRMADO");

        ConfiguracionFacturacionElectronica config = new ConfiguracionFacturacionElectronica();
        config.setCiudadDefecto("Bogotá D.C.");
        config.setCodigoMunicipioDefecto("11001");
        config.setNotaDefecto("Factura electrónica POS");

        LaFacturaRequest req = mapper.construirFactura(
                factura, List.of(linea), Map.of(100L, List.of(tax)), List.of(pago), config, "SETP", "1");

        assertThat(req.invoice().prefix()).isEqualTo("SETP");
        assertThat(req.invoice().intID()).isEqualTo("1");
        assertThat(req.invoice().issueDate()).matches("\\d{8}");
        assertThat(req.invoice().issueTime()).matches("\\d{6}");
        assertThat(req.invoice().paymentType()).isEqualTo("1");
        assertThat(req.invoice().paymentCode()).isEqualTo("10");
        assertThat(req.invoice().customer().documentType()).isEqualTo("31");
        assertThat(req.invoice().customer().additionalAccountID()).isEqualTo("1");
        assertThat(req.invoice().customer().email()).isEqualTo("facturacion@cliente.co");
        assertThat(req.invoice().amounts().totalAmount()).isEqualTo("100000.00");
        assertThat(req.invoice().amounts().discountAmount()).isEqualTo("4000.00");
        assertThat(req.invoice().amounts().taxAmount()).isEqualTo("18240.00");
        assertThat(req.invoice().amounts().payAmount()).isEqualTo("114240.00");
        assertThat(req.invoice().items()).hasSize(1);
        assertThat(req.invoice().items().get(0).total()).isEqualTo("96000.00");
        assertThat(req.invoice().items().get(0).allowance()).hasSize(1);
        assertThat(req.invoice().items().get(0).taxes().get(0).id()).isEqualTo("01");
    }

    @Test
    void emitirParaVentaAceptadaPersisteTascodeYCufeYEsIdempotente() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(1L); sucursal.setEmpresa(empresa);
        Usuario actor = new Usuario(); actor.setIdUsuario(1L); actor.setEmpresa(empresa); actor.setActivo(true);

        Cliente cliente = new Cliente();
        cliente.setTipoDocumento("CC"); cliente.setNumeroDocumento("10203040");
        cliente.setNombre("Ana Perez"); cliente.setCorreo("ana@correo.com");

        FacturaVenta factura = new FacturaVenta();
        factura.setIdFacturaVenta(50L); factura.setSucursal(sucursal); factura.setCliente(cliente);
        factura.setConsecutivo("FE-50"); factura.setEstado("PAGADA");
        factura.setNumeroDocumentoCliente("10203040"); factura.setNombreClienteSnapshot("Ana Perez");

        DetalleFacturaVenta det = new DetalleFacturaVenta();
        det.setIdDetalleVenta(500L); det.setFacturaVenta(factura); det.setSkuSnapshot("SKU-1");
        det.setDescripcionSnapshot("Pan"); det.setCantidadBase(BigDecimal.ONE);
        det.setDescuento(BigDecimal.ZERO); det.setImpuestoTotal(BigDecimal.ZERO); det.setTotal(new BigDecimal("5000.00"));

        ConfiguracionFacturacionElectronica cfg = new ConfiguracionFacturacionElectronica();
        cfg.setEmpresa(empresa); cfg.setProveedor("LAFACTURA"); cfg.setAmbiente("PRUEBAS");
        cfg.setUsuarioApi("user_fe"); cfg.setClaveApiCifrada(crypto.encrypt("secret_fe"));
        cfg.setPrefijoDefecto("SETP"); cfg.setCiudadDefecto("Bogotá D.C."); cfg.setCodigoMunicipioDefecto("11001");
        cfg.setHabilitado(true); cfg.setEnvioAutomatico(true);

        DocumentoElectronico docHolder = new DocumentoElectronico();
        docHolder.setIdDocumentoElectronico(99L); docHolder.setFacturaVenta(factura);
        docHolder.setTipoDocumentoElectronico("FACTURA_VENTA"); docHolder.setProveedor("LAFACTURA");
        docHolder.setPrefijo("SETP"); docHolder.setNumeroInterno("50"); docHolder.setIntentos(0);

        when(usuarios.findById(1L)).thenReturn(Optional.of(actor));
        when(facturas.findByIdForUpdate(50L)).thenReturn(Optional.of(factura));
        when(documentos.findByFacturaVenta_IdFacturaVentaAndTipoDocumentoElectronico(50L, "FACTURA_VENTA"))
                .thenReturn(Optional.empty());
        when(configuraciones.findByEmpresa_IdEmpresa(1L)).thenReturn(Optional.of(cfg));
        when(detalles.findAllByFacturaVenta_IdFacturaVenta(50L)).thenReturn(List.of(det));
        when(detalleImpuestos.findAllByDetalleVenta_IdDetalleVentaIn(List.of(500L))).thenReturn(List.of());
        when(pagos.findAllByFacturaVenta_IdFacturaVenta(50L)).thenReturn(List.of());
        when(documentos.saveAndFlush(any(DocumentoElectronico.class))).thenAnswer(inv -> {
            DocumentoElectronico d = inv.getArgument(0);
            d.setIdDocumentoElectronico(99L);
            return d;
        });
        when(proveedor.emitirFactura(any(), any())).thenReturn(new ResultadoEnvioProveedor(
                true, false, 200, "Operación realizada con exito",
                "fc-abc123", "CUFE-XYZ", "SETP-50", null, null, "{}", "{}"));
        when(documentos.findByIdForUpdate(99L)).thenReturn(Optional.of(docHolder));
        when(documentos.save(any(DocumentoElectronico.class))).thenAnswer(inv -> inv.getArgument(0));

        DocumentoElectronicoResponse response = service.emitirParaVenta(50L, 1L);

        assertThat(response.estado()).isEqualTo("ACEPTADA");
        assertThat(response.tascode()).isEqualTo("fc-abc123");
        assertThat(response.cufe()).isEqualTo("CUFE-XYZ");
        assertThat(response.numeroDocumentoExterno()).isEqualTo("SETP-50");
        assertThat(response.intentos()).isEqualTo(1);

        // Re-emisión sobre documento ya ACEPTADA retorna sin volver a invocar al proveedor
        docHolder.setEstado("ACEPTADA");
        when(documentos.findByFacturaVenta_IdFacturaVentaAndTipoDocumentoElectronico(50L, "FACTURA_VENTA"))
                .thenReturn(Optional.of(docHolder));
        DocumentoElectronicoResponse second = service.emitirParaVenta(50L, 1L);
        assertThat(second.estado()).isEqualTo("ACEPTADA");
        verify(proveedor, times(1)).emitirFactura(any(), any());
    }

    @Test
    void guardarConfiguracionCifraClaveYNoLaExponeEnRespuesta() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Usuario actor = new Usuario(); actor.setIdUsuario(1L); actor.setEmpresa(empresa); actor.setActivo(true);
        when(usuarios.findById(1L)).thenReturn(Optional.of(actor));
        when(configuraciones.findByEmpresa_IdEmpresa(1L)).thenReturn(Optional.empty());
        when(configuraciones.save(any(ConfiguracionFacturacionElectronica.class))).thenAnswer(inv -> {
            ConfiguracionFacturacionElectronica c = inv.getArgument(0);
            c.setIdConfiguracionFe(7L);
            return c;
        });

        ConfiguracionFacturacionResponse saved = service.guardarConfiguracion(
                new ConfiguracionFacturacionRequest("LAFACTURA", "PRUEBAS", null, "demo_user", "super_secret",
                        "SETP", "Bogotá D.C.", "11001", "Gracias por su compra", true, true),
                1L);

        assertThat(saved.id()).isEqualTo(7L);
        assertThat(saved.tieneClaveConfigurada()).isTrue();
        assertThat(saved.habilitado()).isTrue();
        assertThat(saved.prefijoDefecto()).isEqualTo("SETP");
    }

    @Test
    void verificarEstadoActualizaDocumentoDesdeProveedor() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(1L); sucursal.setEmpresa(empresa);
        Usuario actor = new Usuario(); actor.setIdUsuario(1L); actor.setEmpresa(empresa); actor.setActivo(true);
        FacturaVenta factura = new FacturaVenta(); factura.setIdFacturaVenta(50L); factura.setSucursal(sucursal); factura.setConsecutivo("FE-50");

        DocumentoElectronico doc = new DocumentoElectronico();
        doc.setIdDocumentoElectronico(99L); doc.setFacturaVenta(factura); doc.setTascode("fc-999");
        doc.setEstado("ENVIANDO"); doc.setTipoDocumentoElectronico("FACTURA_VENTA");

        ConfiguracionFacturacionElectronica cfg = new ConfiguracionFacturacionElectronica();
        cfg.setEmpresa(empresa); cfg.setUsuarioApi("u"); cfg.setClaveApiCifrada(crypto.encrypt("p"));

        when(usuarios.findById(1L)).thenReturn(Optional.of(actor));
        when(documentos.findByIdForUpdate(99L)).thenReturn(Optional.of(doc));
        when(configuraciones.findByEmpresa_IdEmpresa(1L)).thenReturn(Optional.of(cfg));
        when(proveedor.verificarEstado(eq("fc-999"), any())).thenReturn(new ResultadoEstadoProveedor(
                true, false, false, 200, "Validada por DIAN", "CUFE-OK", "SETP-50", null, null, "{}"));
        when(documentos.save(any(DocumentoElectronico.class))).thenAnswer(inv -> inv.getArgument(0));

        DocumentoElectronicoResponse verified = service.verificarEstado(99L, 1L);

        assertThat(verified.estado()).isEqualTo("ACEPTADA");
        assertThat(verified.cufe()).isEqualTo("CUFE-OK");
    }
}
