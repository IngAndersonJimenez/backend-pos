package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.caja.Caja;
import com.codevision.pos.domain.entity.caja.CajaMovimiento;
import com.codevision.pos.domain.entity.caja.CajaSesion;
import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoPrecioHistorial;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.MedioPago;
import com.codevision.pos.domain.entity.pagos.VentaPago;
import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import com.codevision.pos.domain.repository.caja.CajaMovimientoRepository;
import com.codevision.pos.domain.repository.caja.CajaSesionRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoImpuestoRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoPrecioHistorialRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoPresentacionRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.EmpresaRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.MedioPagoRepository;
import com.codevision.pos.domain.repository.pagos.VentaPagoRepository;
import com.codevision.pos.domain.repository.terceros.ClienteRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.repository.ventas.DetalleVentaImpuestoRepository;
import com.codevision.pos.domain.repository.ventas.FacturaVentaRepository;
import com.codevision.pos.domain.service.dto.venta.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VentaServiceTest {

    @Mock private FacturaVentaRepository facturas;
    @Mock private DetalleFacturaVentaRepository detalles;
    @Mock private DetalleVentaImpuestoRepository detalleImpuestos;
    @Mock private VentaPagoRepository pagos;
    @Mock private MedioPagoRepository mediosPago;
    @Mock private CajaSesionRepository sesionesCaja;
    @Mock private CajaMovimientoRepository movimientosCaja;
    @Mock private EmpresaRepository empresas;
    @Mock private SucursalRepository sucursales;
    @Mock private BodegaRepository bodegas;
    @Mock private ClienteRepository clientes;
    @Mock private UsuarioRepository usuarios;
    @Mock private ProductoRepository productos;
    @Mock private ProductoPresentacionRepository presentaciones;
    @Mock private ProductoPrecioHistorialRepository precios;
    @Mock private ProductoImpuestoRepository productoImpuestos;
    @Mock private CalculadorImpuestos calculadorImpuestos;
    @Mock private InventarioService inventarioService;
    @Mock private NumeracionDocumentoService numeracionService;

    private VentaService ventaService;

    @BeforeEach
    void setUp() {
        ventaService = new VentaService(
                facturas, detalles, detalleImpuestos, pagos, mediosPago, sesionesCaja, movimientosCaja,
                empresas, sucursales, bodegas, clientes, usuarios, productos, presentaciones, precios,
                productoImpuestos, calculadorImpuestos, inventarioService, numeracionService
        );
    }

    @Test
    void cotizarVentaCalculaTotalesSinPersistirNiDescontarStock() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L); empresa.setActivo(true);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(10L); sucursal.setEmpresa(empresa); sucursal.setActivo(true);
        Bodega bodega = new Bodega(); bodega.setIdBodega(20L); bodega.setSucursal(sucursal); bodega.setActivo(true);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(30L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        Producto producto = new Producto();
        producto.setIdProducto(100L); producto.setSku("SKU-001"); producto.setDescripcion("Aceite 1L");
        producto.setActivo(true); producto.setPermiteFraccion(false);

        ProductoPrecioHistorial precio = new ProductoPrecioHistorial();
        precio.setPrecioVenta(new BigDecimal("10000.0000"));

        when(empresas.findById(1L)).thenReturn(Optional.of(empresa));
        when(sucursales.findById(10L)).thenReturn(Optional.of(sucursal));
        when(bodegas.findById(20L)).thenReturn(Optional.of(bodega));
        when(usuarios.findById(30L)).thenReturn(Optional.of(usuario));
        when(productos.findById(100L)).thenReturn(Optional.of(producto));
        when(precios.findVigentes(eq(100L), any())).thenReturn(List.of(precio));
        when(productoImpuestos.findAllByIdProductoAndActivoTrue(100L)).thenReturn(List.of());
        when(calculadorImpuestos.calcular(any(), any(), any()))
                .thenReturn(new CalculadorImpuestos.Resultado(List.of(), new BigDecimal("3800.00"), new BigDecimal("3800.00")));

        CotizacionVentaResponse cotizacion = ventaService.cotizarVenta(
                new CotizarVentaRequest(1L, 10L, 20L,
                        List.of(new VentaLineaRequest(100L, null, new BigDecimal("2"), BigDecimal.ZERO))),
                30L
        );

        assertThat(cotizacion.subtotal()).isEqualByComparingTo("20000.00");
        assertThat(cotizacion.impuesto()).isEqualByComparingTo("3800.00");
        assertThat(cotizacion.total()).isEqualByComparingTo("23800.00");
        verify(facturas, never()).save(any());
        verify(inventarioService, never()).registrarSalidaVenta(any(), any());
    }

    @Test
    void registrarVentaBorradorAsignaSucursalYNoDescuentaInventario() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L); empresa.setActivo(true);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(10L); sucursal.setEmpresa(empresa); sucursal.setActivo(true);
        Bodega bodega = new Bodega(); bodega.setIdBodega(20L); bodega.setSucursal(sucursal); bodega.setActivo(true);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(30L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        Producto producto = new Producto();
        producto.setIdProducto(100L); producto.setSku("SKU-001"); producto.setDescripcion("Arroz 1kg");
        producto.setActivo(true); producto.setPermiteFraccion(false);

        ProductoPrecioHistorial precio = new ProductoPrecioHistorial();
        precio.setPrecioVenta(new BigDecimal("4500.0000"));

        when(empresas.findById(1L)).thenReturn(Optional.of(empresa));
        when(sucursales.findById(10L)).thenReturn(Optional.of(sucursal));
        when(bodegas.findById(20L)).thenReturn(Optional.of(bodega));
        when(usuarios.findById(30L)).thenReturn(Optional.of(usuario));
        when(facturas.existsBySucursal_IdSucursalAndConsecutivo(10L, "POS-0001")).thenReturn(false);
        when(productos.findById(100L)).thenReturn(Optional.of(producto));
        when(precios.findVigentes(eq(100L), any())).thenReturn(List.of(precio));
        when(productoImpuestos.findAllByIdProductoAndActivoTrue(100L)).thenReturn(List.of());
        when(calculadorImpuestos.calcular(any(), any(), any()))
                .thenReturn(new CalculadorImpuestos.Resultado(List.of(), BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2)));

        RegistrarVentaRequest request = new RegistrarVentaRequest(
                1L, 10L, 20L, null, "POS-0001", "POS", null, null, 30L, null,
                List.of(new VentaLineaRequest(100L, null, new BigDecimal("2"), BigDecimal.ZERO)),
                List.of()
        );

        VentaResponse response = ventaService.registrarVenta(request);

        ArgumentCaptor<FacturaVenta> captor = ArgumentCaptor.forClass(FacturaVenta.class);
        verify(facturas).save(captor.capture());
        FacturaVenta guardada = captor.getValue();

        assertThat(guardada.getSucursal()).isSameAs(sucursal);
        assertThat(guardada.getBodega()).isSameAs(bodega);
        assertThat(response.estado()).isEqualTo("BORRADOR");
        assertThat(response.total()).isEqualByComparingTo("9000.00");
        verify(inventarioService, never()).registrarSalidaVenta(any(), any());
    }

    @Test
    void registrarVentaGeneraConsecutivoAutomaticoCuandoVieneVacio() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L); empresa.setActivo(true);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(10L); sucursal.setEmpresa(empresa); sucursal.setActivo(true);
        Bodega bodega = new Bodega(); bodega.setIdBodega(20L); bodega.setSucursal(sucursal); bodega.setActivo(true);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(30L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        Producto producto = new Producto();
        producto.setIdProducto(100L); producto.setSku("SKU-001"); producto.setDescripcion("Leche");
        producto.setActivo(true); producto.setPermiteFraccion(false);
        ProductoPrecioHistorial precio = new ProductoPrecioHistorial();
        precio.setPrecioVenta(new BigDecimal("3500.0000"));

        when(empresas.findById(1L)).thenReturn(Optional.of(empresa));
        when(sucursales.findById(10L)).thenReturn(Optional.of(sucursal));
        when(bodegas.findById(20L)).thenReturn(Optional.of(bodega));
        when(usuarios.findById(30L)).thenReturn(Optional.of(usuario));
        when(numeracionService.siguienteConsecutivo(sucursal, "POS")).thenReturn("SUC1-1");
        when(facturas.existsBySucursal_IdSucursalAndConsecutivo(10L, "SUC1-1")).thenReturn(false);
        when(productos.findById(100L)).thenReturn(Optional.of(producto));
        when(precios.findVigentes(eq(100L), any())).thenReturn(List.of(precio));
        when(productoImpuestos.findAllByIdProductoAndActivoTrue(100L)).thenReturn(List.of());
        when(calculadorImpuestos.calcular(any(), any(), any()))
                .thenReturn(new CalculadorImpuestos.Resultado(List.of(), BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2)));

        RegistrarVentaRequest request = new RegistrarVentaRequest(
                1L, 10L, 20L, null, null, "POS", null, null, 30L, null,
                List.of(new VentaLineaRequest(100L, null, BigDecimal.ONE, BigDecimal.ZERO)),
                List.of(), "idem-key-1"
        );

        VentaResponse response = ventaService.registrarVenta(request);

        assertThat(response.consecutivo()).isEqualTo("SUC1-1");
        verify(numeracionService).siguienteConsecutivo(sucursal, "POS");
    }

    @Test
    void registrarVentaIdempotenteRetornaVentaExistenteSinDuplicar() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(10L); sucursal.setEmpresa(empresa);
        FacturaVenta existente = new FacturaVenta();
        existente.setIdFacturaVenta(55L);
        existente.setSucursal(sucursal);
        existente.setConsecutivo("SUC1-55");
        existente.setEstado("PAGADA");
        existente.setFechaVenta(LocalDateTime.now());
        existente.setSubtotal(new BigDecimal("10000.00"));
        existente.setDescuentoTotal(BigDecimal.ZERO.setScale(2));
        existente.setImpuestoTotal(BigDecimal.ZERO.setScale(2));
        existente.setTotal(new BigDecimal("10000.00"));

        when(facturas.findByIdempotencyKey("idem-dup")).thenReturn(Optional.of(existente));
        when(detalles.findAllByFacturaVenta_IdFacturaVenta(55L)).thenReturn(List.of());

        RegistrarVentaRequest request = new RegistrarVentaRequest(
                1L, 10L, 20L, null, null, "POS", null, null, 30L, 77L,
                List.of(new VentaLineaRequest(100L, null, BigDecimal.ONE, BigDecimal.ZERO)),
                List.of(), "idem-dup"
        );

        VentaResponse response = ventaService.registrarVenta(request);

        assertThat(response.id()).isEqualTo(55L);
        assertThat(response.consecutivo()).isEqualTo("SUC1-55");
        verify(facturas, never()).save(any());
        verify(inventarioService, never()).registrarSalidaVenta(any(), any());
    }

    @Test
    void registrarVentaPagadaDescuentaInventarioOrdenadoPorProductoYVinculaCajaSesion() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L); empresa.setActivo(true);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(10L); sucursal.setEmpresa(empresa); sucursal.setActivo(true);
        Bodega bodega = new Bodega(); bodega.setIdBodega(20L); bodega.setSucursal(sucursal); bodega.setActivo(true);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(30L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        Producto prod200 = new Producto();
        prod200.setIdProducto(200L); prod200.setSku("SKU-200"); prod200.setDescripcion("Cafe");
        prod200.setActivo(true); prod200.setPermiteFraccion(false);

        Producto prod100 = new Producto();
        prod100.setIdProducto(100L); prod100.setSku("SKU-100"); prod100.setDescripcion("Azucar");
        prod100.setActivo(true); prod100.setPermiteFraccion(false);

        ProductoPrecioHistorial precio = new ProductoPrecioHistorial();
        precio.setPrecioVenta(new BigDecimal("5000.0000"));

        MedioPago efectivo = new MedioPago();
        efectivo.setIdMedioPago(1L); efectivo.setCodigo("EFECTIVO"); efectivo.setActivo(true); efectivo.setRequiereReferencia(false);

        Caja caja = new Caja(); caja.setIdCaja(5L); caja.setSucursal(sucursal);
        CajaSesion sesion = new CajaSesion(); sesion.setIdCajaSesion(77L); sesion.setCaja(caja); sesion.setEstado("ABIERTA");

        when(empresas.findById(1L)).thenReturn(Optional.of(empresa));
        when(sucursales.findById(10L)).thenReturn(Optional.of(sucursal));
        when(bodegas.findById(20L)).thenReturn(Optional.of(bodega));
        when(usuarios.findById(30L)).thenReturn(Optional.of(usuario));
        when(facturas.existsBySucursal_IdSucursalAndConsecutivo(10L, "POS-0002")).thenReturn(false);
        when(productos.findById(200L)).thenReturn(Optional.of(prod200));
        when(productos.findById(100L)).thenReturn(Optional.of(prod100));
        when(precios.findVigentes(anyLong(), any())).thenReturn(List.of(precio));
        when(productoImpuestos.findAllByIdProductoAndActivoTrue(anyLong())).thenReturn(List.of());
        when(calculadorImpuestos.calcular(any(), any(), any()))
                .thenReturn(new CalculadorImpuestos.Resultado(List.of(), BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2)));
        when(mediosPago.findById(1L)).thenReturn(Optional.of(efectivo));
        when(sesionesCaja.findByIdForUpdate(77L)).thenReturn(Optional.of(sesion));

        RegistrarVentaRequest request = new RegistrarVentaRequest(
                1L, 10L, 20L, null, "POS-0002", "POS", null, null, 30L, 77L,
                List.of(
                        new VentaLineaRequest(200L, null, BigDecimal.ONE, BigDecimal.ZERO),
                        new VentaLineaRequest(100L, null, BigDecimal.ONE, BigDecimal.ZERO)),
                List.of(new VentaPagoRequest(1L, new BigDecimal("10000.00"), null))
        );

        VentaResponse response = ventaService.registrarVenta(request);

        assertThat(response.estado()).isEqualTo("PAGADA");
        ArgumentCaptor<FacturaVenta> facturaCaptor = ArgumentCaptor.forClass(FacturaVenta.class);
        verify(facturas).save(facturaCaptor.capture());
        assertThat(facturaCaptor.getValue().getCajaSesion()).isSameAs(sesion);

        ArgumentCaptor<DetalleFacturaVenta> detCaptor = ArgumentCaptor.forClass(DetalleFacturaVenta.class);
        verify(inventarioService, times(2)).registrarSalidaVenta(detCaptor.capture(), eq(30L));
        List<Long> ordenProductoIds = detCaptor.getAllValues().stream()
                .map(d -> d.getProducto().getIdProducto()).toList();
        assertThat(ordenProductoIds).containsExactly(100L, 200L);
    }

    @Test
    void anularVentaPagadaReintegraInventarioReversaPagosYRegistraSalidaEnCaja() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(10L); sucursal.setEmpresa(empresa);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(30L); usuario.setEmpresa(empresa); usuario.setActivo(true);
        CajaSesion sesion = new CajaSesion(); sesion.setIdCajaSesion(77L); sesion.setEstado("ABIERTA");

        FacturaVenta factura = new FacturaVenta();
        factura.setIdFacturaVenta(90L);
        factura.setSucursal(sucursal);
        factura.setCajaSesion(sesion);
        factura.setConsecutivo("SUC1-90");
        factura.setEstado("PAGADA");
        factura.setFechaVenta(LocalDateTime.now());
        factura.setSubtotal(new BigDecimal("12000.00"));
        factura.setDescuentoTotal(BigDecimal.ZERO.setScale(2));
        factura.setImpuestoTotal(BigDecimal.ZERO.setScale(2));
        factura.setTotal(new BigDecimal("12000.00"));

        Producto prod = new Producto(); prod.setIdProducto(100L); prod.setSku("SKU-100"); prod.setDescripcion("Pan");
        DetalleFacturaVenta det = new DetalleFacturaVenta();
        det.setIdDetalleVenta(1L); det.setFacturaVenta(factura); det.setProducto(prod);
        det.setSkuSnapshot("SKU-100"); det.setDescripcionSnapshot("Pan");
        det.setCantidad(BigDecimal.ONE); det.setCantidadBase(BigDecimal.ONE);
        det.setPrecioUnitario(new BigDecimal("12000.0000")); det.setDescuento(BigDecimal.ZERO.setScale(2));
        det.setImpuestoTotal(BigDecimal.ZERO.setScale(2)); det.setTotal(new BigDecimal("12000.00"));

        MedioPago efectivo = new MedioPago(); efectivo.setIdMedioPago(1L); efectivo.setCodigo("EFECTIVO");
        VentaPago pago = new VentaPago();
        pago.setIdVentaPago(1L); pago.setFacturaVenta(factura); pago.setMedioPago(efectivo);
        pago.setValor(new BigDecimal("12000.00")); pago.setEstado("CONFIRMADO");

        when(facturas.findByIdForUpdate(90L)).thenReturn(Optional.of(factura));
        when(usuarios.findById(30L)).thenReturn(Optional.of(usuario));
        when(detalles.findAllByFacturaVenta_IdFacturaVenta(90L)).thenReturn(List.of(det));
        when(pagos.findAllByFacturaVenta_IdFacturaVenta(90L)).thenReturn(List.of(pago));
        when(sesionesCaja.findByIdForUpdate(77L)).thenReturn(Optional.of(sesion));

        VentaResponse response = ventaService.anularVenta(90L, "Error de digitación", 30L);

        assertThat(response.estado()).isEqualTo("ANULADA");
        assertThat(pago.getEstado()).isEqualTo("REVERSADO");
        verify(inventarioService).reintegrarSalidaVenta(det, 30L, "Error de digitación");
        ArgumentCaptor<CajaMovimiento> movCaptor = ArgumentCaptor.forClass(CajaMovimiento.class);
        verify(movimientosCaja).save(movCaptor.capture());
        assertThat(movCaptor.getValue().getTipo()).isEqualTo("DEVOLUCION");
        assertThat(movCaptor.getValue().getNaturaleza()).isEqualTo("SALIDA");
        assertThat(movCaptor.getValue().getValor()).isEqualByComparingTo("12000.00");
    }

    @Test
    void registrarVentaRechazaConsecutivoDuplicadoEnSucursal() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L); empresa.setActivo(true);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(10L); sucursal.setEmpresa(empresa); sucursal.setActivo(true);
        Bodega bodega = new Bodega(); bodega.setIdBodega(20L); bodega.setSucursal(sucursal); bodega.setActivo(true);

        when(empresas.findById(1L)).thenReturn(Optional.of(empresa));
        when(sucursales.findById(10L)).thenReturn(Optional.of(sucursal));
        when(bodegas.findById(20L)).thenReturn(Optional.of(bodega));
        when(facturas.existsBySucursal_IdSucursalAndConsecutivo(10L, "POS-0001")).thenReturn(true);

        RegistrarVentaRequest request = new RegistrarVentaRequest(
                1L, 10L, 20L, null, "POS-0001", "POS", null, null, null, null,
                List.of(new VentaLineaRequest(100L, null, BigDecimal.ONE, BigDecimal.ZERO)),
                List.of()
        );

        assertThatThrownBy(() -> ventaService.registrarVenta(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("consecutivo ya existe");

        verify(facturas, never()).save(any());
    }
}
