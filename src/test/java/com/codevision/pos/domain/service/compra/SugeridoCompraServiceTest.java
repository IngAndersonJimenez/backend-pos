package com.codevision.pos.domain.service.compra;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoPresentacion;
import com.codevision.pos.domain.entity.inventario.Inventario;
import com.codevision.pos.domain.entity.inventario.ProductoAbastecimiento;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.ProductoProveedor;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.compras.DetalleOrdenCompraRepository;
import com.codevision.pos.domain.repository.inventario.InventarioRepository;
import com.codevision.pos.domain.repository.inventario.ProductoAbastecimientoRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ProductoProveedorRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.service.CompraService;
import com.codevision.pos.domain.service.dto.compra.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SugeridoCompraServiceTest {

    @Mock private InventarioRepository inventarioRepository;
    @Mock private ProductoAbastecimientoRepository abastecimientoRepository;
    @Mock private ProductoProveedorRepository productoProveedorRepository;
    @Mock private ProveedorRepository proveedorRepository;
    @Mock private DetalleFacturaVentaRepository detalleVentaRepository;
    @Mock private DetalleOrdenCompraRepository detalleOrdenCompraRepository;
    @Mock private BodegaRepository bodegaRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private CompraService compraService;

    private SugeridoCompraService service;
    private Usuario actor;
    private Bodega bodega;

    @BeforeEach
    void setUp() {
        service = new SugeridoCompraService(
                inventarioRepository,
                abastecimientoRepository,
                productoProveedorRepository,
                proveedorRepository,
                detalleVentaRepository,
                detalleOrdenCompraRepository,
                bodegaRepository,
                usuarioRepository,
                compraService,
                new MediaMovilPonderadaStrategy()
        );

        Empresa empresa = new Empresa();
        empresa.setIdEmpresa(1L);

        Sucursal sucursal = new Sucursal();
        sucursal.setIdSucursal(10L);
        sucursal.setEmpresa(empresa);

        bodega = new Bodega();
        bodega.setIdBodega(100L);
        bodega.setNombre("Bodega Principal");
        bodega.setSucursal(sucursal);

        actor = new Usuario();
        actor.setIdUsuario(5L);
        actor.setEmpresa(empresa);
    }

    @Test
    void rechazaAccesoABodegaDeOtraEmpresa() {
        Empresa otra = new Empresa();
        otra.setIdEmpresa(99L);
        Sucursal sucOtra = new Sucursal();
        sucOtra.setEmpresa(otra);
        bodega.setSucursal(sucOtra);

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(bodegaRepository.findById(100L)).thenReturn(Optional.of(bodega));

        assertThatThrownBy(() -> service.calcular(100L, null, 6, 15, null, null, null, false, null, null, 5L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void calculaSugeridoRedondeadoAPresentacionYAgrupaPorProveedor() {
        Producto p1 = producto(1L, "SKU-1", "Leche Entera");
        Producto p2 = producto(2L, "SKU-2", "Arroz Premium");

        Inventario inv1 = inventario(p1, bodega, "5.000", "3000.0000");
        Inventario inv2 = inventario(p2, bodega, "200.000", "2500.0000");

        ProductoAbastecimiento pa2 = new ProductoAbastecimiento();
        pa2.setIdProducto(2L);
        pa2.setIdBodega(100L);
        pa2.setStockMinimo(new BigDecimal("10.000"));
        pa2.setStockMaximo(new BigDecimal("100.000"));
        pa2.setCantidadSeguridad(new BigDecimal("5.000"));
        pa2.setDiasReposicion(5);

        Proveedor prov = new Proveedor();
        prov.setIdProveedor(20L);
        prov.setRazonSocial("Distribuidora Central");

        ProductoPresentacion caja12 = new ProductoPresentacion();
        caja12.setIdPresentacion(300L);
        caja12.setNombre("Caja x12");
        caja12.setFactorABase(new BigDecimal("12.000000"));

        ProductoProveedor pp1 = new ProductoProveedor();
        pp1.setIdProducto(1L);
        pp1.setIdProveedor(20L);
        pp1.setPresentacion(caja12);
        pp1.setCostoReferencia(new BigDecimal("36000.0000"));
        pp1.setDiasReposicion(7);
        pp1.setProveedorPreferido(true);
        pp1.setActivo(true);

        YearMonth ultimoCerrado = YearMonth.now().minusMonths(1);
        DetalleFacturaVentaRepository.VentaMensualProductoProjection v1 =
                ventaProj(1L, ultimoCerrado.getYear(), ultimoCerrado.getMonthValue(), "90", "300000.00");

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(bodegaRepository.findById(100L)).thenReturn(Optional.of(bodega));
        when(inventarioRepository.findAllActivosNoCompuestosByBodega(100L)).thenReturn(List.of(inv1, inv2));
        when(abastecimientoRepository.findAllByIdBodega(100L)).thenReturn(List.of(pa2));
        when(productoProveedorRepository.findAllActivosConPresentacion()).thenReturn(List.of(pp1));
        when(proveedorRepository.findAll()).thenReturn(List.of(prov));
        when(detalleVentaRepository.ventasMensualesPorBodega(eq(1L), eq(100L), any(), any()))
                .thenReturn(List.of(v1));
        when(detalleOrdenCompraRepository.stockEnTransitoPorBodega(1L, 100L))
                .thenReturn(List.of());

        SugeridoCompraResponse resp = service.calcular(100L, null, 6, 15, new BigDecimal("1.645"), "INTERMEDIO", null, false, null, null, 5L);

        assertThat(resp.totalEvaluados()).isEqualTo(2);
        assertThat(resp.totalCriticos()).isEqualTo(1);
        assertThat(resp.totalSobrestock()).isEqualTo(1);

        SugeridoCompraItemResponse item1 = resp.items().get(0);
        assertThat(item1.sku()).isEqualTo("SKU-1");
        assertThat(item1.prioridad()).isEqualTo("CRITICO");
        assertThat(item1.origenCalculo()).isEqualTo("FORECAST_ESTADISTICO");
        // DDP = 90/30 = 3.0; horizonte = 22 días => 66 unidades; stock = 5 => sugerido base = 61 => ceil(61/12) = 6 cajas
        assertThat(item1.cantidadSugeridaBase()).isEqualByComparingTo("61.000");
        assertThat(item1.cantidadSugeridaPresentacion()).isEqualByComparingTo("6.000");
        assertThat(item1.costoTotalEstimado()).isEqualByComparingTo("216000.00");

        assertThat(resp.resumenPorProveedor()).hasSize(1);
        assertThat(resp.resumenPorProveedor().get(0).proveedorNombre()).isEqualTo("Distribuidora Central");
        assertThat(resp.resumenPorProveedor().get(0).costoTotalEstimado()).isEqualByComparingTo("216000.00");
    }

    @Test
    void descuentaStockEnTransitoAlCalcularSugerido() {
        Producto p1 = producto(1L, "SKU-1", "Leche Entera");
        Inventario inv1 = inventario(p1, bodega, "5.000", "3000.0000");

        YearMonth ultimoCerrado = YearMonth.now().minusMonths(1);
        DetalleFacturaVentaRepository.VentaMensualProductoProjection v1 =
                ventaProj(1L, ultimoCerrado.getYear(), ultimoCerrado.getMonthValue(), "90", "300000.00");

        DetalleOrdenCompraRepository.StockEnTransitoProjection transito =
                new DetalleOrdenCompraRepository.StockEnTransitoProjection() {
                    @Override public Long getProductoId() { return 1L; }
                    @Override public BigDecimal getCantidadBasePendiente() { return new BigDecimal("24.000"); }
                };

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(bodegaRepository.findById(100L)).thenReturn(Optional.of(bodega));
        when(inventarioRepository.findAllActivosNoCompuestosByBodega(100L)).thenReturn(List.of(inv1));
        when(abastecimientoRepository.findAllByIdBodega(100L)).thenReturn(List.of());
        when(productoProveedorRepository.findAllActivosConPresentacion()).thenReturn(List.of());
        when(proveedorRepository.findAll()).thenReturn(List.of());
        when(detalleVentaRepository.ventasMensualesPorBodega(eq(1L), eq(100L), any(), any()))
                .thenReturn(List.of(v1));
        when(detalleOrdenCompraRepository.stockEnTransitoPorBodega(1L, 100L))
                .thenReturn(List.of(transito));

        SugeridoCompraResponse resp = service.calcular(100L, null, 6, 15, new BigDecimal("1.645"), "INTERMEDIO", null, false, null, null, 5L);

        SugeridoCompraItemResponse item1 = resp.items().get(0);
        // Stock disponible = 5, en tránsito = 24 => efectivo = 29 > PR(21) => prioridad OK, sugerido 0
        assertThat(item1.stockDisponible()).isEqualByComparingTo("5.000");
        assertThat(item1.stockEnTransito()).isEqualByComparingTo("24.000");
        assertThat(item1.stockEfectivo()).isEqualByComparingTo("29.000");
        assertThat(item1.prioridad()).isEqualTo("OK");
        assertThat(item1.cantidadSugeridaBase()).isEqualByComparingTo("0.000");

        // Con 10 en tránsito: efectivo = 15 <= PR(21) => POR_AGOTAR, sugerido = 66 - 15 = 51 (en vez de 61)
        DetalleOrdenCompraRepository.StockEnTransitoProjection transito10 =
                new DetalleOrdenCompraRepository.StockEnTransitoProjection() {
                    @Override public Long getProductoId() { return 1L; }
                    @Override public BigDecimal getCantidadBasePendiente() { return new BigDecimal("10.000"); }
                };
        when(detalleOrdenCompraRepository.stockEnTransitoPorBodega(1L, 100L))
                .thenReturn(List.of(transito10));
        SugeridoCompraResponse resp10 = service.calcular(100L, null, 6, 15, new BigDecimal("1.645"), "INTERMEDIO", null, false, null, null, 5L);
        SugeridoCompraItemResponse item10 = resp10.items().get(0);
        assertThat(item10.stockEfectivo()).isEqualByComparingTo("15.000");
        assertThat(item10.prioridad()).isEqualTo("CRITICO");
        assertThat(item10.cantidadSugeridaBase()).isEqualByComparingTo("51.000");
    }

    @Test
    void clasificaProductosAbcPorValorVendidoYPermiteFiltrar() {
        Producto pA = producto(1L, "SKU-A", "Producto Estrella");
        Producto pB = producto(2L, "SKU-B", "Producto Medio");
        Producto pC = producto(3L, "SKU-C", "Producto Baja Rotacion");
        Producto pSinVenta = producto(4L, "SKU-D", "Sin Ventas");

        YearMonth ultimoCerrado = YearMonth.now().minusMonths(1);
        List<DetalleFacturaVentaRepository.VentaMensualProductoProjection> ventas = List.of(
                // Total = 1000: A=820 (82%), B=140 (acum antes 82% < 95%), C=40 (acum antes 96% >= 95%)
                ventaProj(1L, ultimoCerrado.getYear(), ultimoCerrado.getMonthValue(), "50", "820.00"),
                ventaProj(2L, ultimoCerrado.getYear(), ultimoCerrado.getMonthValue(), "20", "140.00"),
                ventaProj(3L, ultimoCerrado.getYear(), ultimoCerrado.getMonthValue(), "5", "40.00")
        );

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(bodegaRepository.findById(100L)).thenReturn(Optional.of(bodega));
        when(inventarioRepository.findAllActivosNoCompuestosByBodega(100L)).thenReturn(List.of(
                inventario(pA, bodega, "10.000", "10.0000"),
                inventario(pB, bodega, "10.000", "10.0000"),
                inventario(pC, bodega, "10.000", "10.0000"),
                inventario(pSinVenta, bodega, "10.000", "10.0000")
        ));
        when(abastecimientoRepository.findAllByIdBodega(100L)).thenReturn(List.of());
        when(productoProveedorRepository.findAllActivosConPresentacion()).thenReturn(List.of());
        when(proveedorRepository.findAll()).thenReturn(List.of());
        when(detalleVentaRepository.ventasMensualesPorBodega(eq(1L), eq(100L), any(), any())).thenReturn(ventas);
        when(detalleOrdenCompraRepository.stockEnTransitoPorBodega(1L, 100L)).thenReturn(List.of());

        SugeridoCompraResponse todos = service.calcular(100L, null, 6, 30, new BigDecimal("1.645"), "INTERMEDIO", null, false, null, null, 5L);

        assertThat(todos.totalClaseA()).isEqualTo(1);
        assertThat(todos.totalClaseB()).isEqualTo(1);
        assertThat(todos.totalClaseC()).isEqualTo(2);

        SugeridoCompraResponse soloA = service.calcular(100L, null, 6, 30, new BigDecimal("1.645"), "INTERMEDIO", "A", false, null, null, 5L);
        assertThat(soloA.items()).hasSize(1);
        assertThat(soloA.items().get(0).sku()).isEqualTo("SKU-A");
        assertThat(soloA.items().get(0).claseAbc()).isEqualTo("A");
        assertThat(soloA.items().get(0).participacionVentaPct()).isEqualByComparingTo("82.00");
        assertThat(soloA.items().get(0).valorVentaPeriodo()).isEqualByComparingTo("820.00");
    }

    @Test
    void usaMesEnCursoProrrateadoYCalculaTresEscenariosCuandoNoHayMesesCerrados() {
        Producto p1 = producto(1L, "SKU-NEW", "Producto Tienda Nueva");
        Inventario inv1 = inventario(p1, bodega, "2.000", "1000.0000");

        int dias = Math.max(1, java.time.LocalDate.now().getDayOfMonth());
        BigDecimal qtyMesActual = BigDecimal.valueOf(dias * 2L); // DDP exacto = 2.000/día

        DetalleFacturaVentaRepository.VentaMesActualProjection actualProj =
                new DetalleFacturaVentaRepository.VentaMesActualProjection() {
                    @Override public Long getProductoId() { return 1L; }
                    @Override public BigDecimal getCantidadVendida() { return qtyMesActual; }
                    @Override public BigDecimal getValorVendido() { return new BigDecimal("50000.00"); }
                };

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(bodegaRepository.findById(100L)).thenReturn(Optional.of(bodega));
        when(inventarioRepository.findAllActivosNoCompuestosByBodega(100L)).thenReturn(List.of(inv1));
        when(abastecimientoRepository.findAllByIdBodega(100L)).thenReturn(List.of());
        when(productoProveedorRepository.findAllActivosConPresentacion()).thenReturn(List.of());
        when(proveedorRepository.findAll()).thenReturn(List.of());
        when(detalleVentaRepository.ventasMensualesPorBodega(eq(1L), eq(100L), any(), any())).thenReturn(List.of());
        when(detalleVentaRepository.ventasMesActualPorBodega(eq(1L), eq(100L), any(), any())).thenReturn(List.of(actualProj));
        when(detalleOrdenCompraRepository.stockEnTransitoPorBodega(1L, 100L)).thenReturn(List.of());

        SugeridoCompraResponse resp = service.calcular(100L, null, 6, 30, new BigDecimal("1.645"), "TOTAL", null, false, null, null, 5L);

        assertThat(resp.tipoSugerido()).isEqualTo("TOTAL");
        assertThat(resp.totalClaseA()).isEqualTo(1);
        SugeridoCompraItemResponse item = resp.items().get(0);
        assertThat(item.origenCalculo()).isEqualTo("MES_EN_CURSO_PRORRATEADO");
        assertThat(item.claseAbc()).isEqualTo("A");
        assertThat(item.demandaDiariaPromedio()).isEqualByComparingTo("2.000");
        assertThat(item.sugeridoTotalPresentacion()).isGreaterThan(item.sugeridoIntermedioPresentacion());
        assertThat(item.sugeridoIntermedioPresentacion()).isGreaterThan(item.sugeridoMinimoPresentacion());
    }

    @Test
    void aplicaNivelServicioZAutomaticoPorClaseAbc() {
        Producto pA = producto(1L, "SKU-A", "Clase A");
        Producto pB = producto(2L, "SKU-B", "Clase B");
        Producto pC = producto(3L, "SKU-C", "Clase C");

        YearMonth ultimoCerrado = YearMonth.now().minusMonths(1);
        List<DetalleFacturaVentaRepository.VentaMensualProductoProjection> ventas = List.of(
                ventaProj(1L, ultimoCerrado.getYear(), ultimoCerrado.getMonthValue(), "50", "820.00"),
                ventaProj(2L, ultimoCerrado.getYear(), ultimoCerrado.getMonthValue(), "20", "140.00"),
                ventaProj(3L, ultimoCerrado.getYear(), ultimoCerrado.getMonthValue(), "5", "40.00")
        );

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(bodegaRepository.findById(100L)).thenReturn(Optional.of(bodega));
        when(inventarioRepository.findAllActivosNoCompuestosByBodega(100L)).thenReturn(List.of(
                inventario(pA, bodega, "10.000", "10.0000"),
                inventario(pB, bodega, "10.000", "10.0000"),
                inventario(pC, bodega, "10.000", "10.0000")
        ));
        when(abastecimientoRepository.findAllByIdBodega(100L)).thenReturn(List.of());
        when(productoProveedorRepository.findAllActivosConPresentacion()).thenReturn(List.of());
        when(proveedorRepository.findAll()).thenReturn(List.of());
        when(detalleVentaRepository.ventasMensualesPorBodega(eq(1L), eq(100L), any(), any())).thenReturn(ventas);
        when(detalleVentaRepository.ventasMesActualPorBodega(eq(1L), eq(100L), any(), any())).thenReturn(List.of());
        when(detalleOrdenCompraRepository.stockEnTransitoPorBodega(1L, 100L)).thenReturn(List.of());

        SugeridoCompraResponse resp = service.calcular(
                100L, null, 6, 30, new BigDecimal("1.645"), true, "INTERMEDIO", null, false, null, null, 5L);

        assertThat(resp.usarZPorAbc()).isTrue();
        var bySku = resp.items().stream().collect(java.util.stream.Collectors.toMap(SugeridoCompraItemResponse::sku, i -> i));
        assertThat(bySku.get("SKU-A").nivelServicioZAplicado()).isEqualByComparingTo("2.330");
        assertThat(bySku.get("SKU-B").nivelServicioZAplicado()).isEqualByComparingTo("1.645");
        assertThat(bySku.get("SKU-C").nivelServicioZAplicado()).isEqualByComparingTo("1.280");
    }

    @Test
    void crearBorradoresAgrupaLineasPorProveedor() {
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(bodegaRepository.findById(100L)).thenReturn(Optional.of(bodega));
        when(compraService.crearBorrador(any())).thenReturn(mock(CompraResponse.class));

        CrearBorradoresSugeridoRequest request = new CrearBorradoresSugeridoRequest(
                100L,
                "Reposición semanal",
                List.of(
                        new CrearBorradoresSugeridoRequest.Linea(1L, 20L, 300L, new BigDecimal("6"), new BigDecimal("36000")),
                        new CrearBorradoresSugeridoRequest.Linea(2L, 20L, null, new BigDecimal("10"), new BigDecimal("2500")),
                        new CrearBorradoresSugeridoRequest.Linea(3L, 21L, null, new BigDecimal("4"), new BigDecimal("5000"))
                )
        );

        CrearBorradoresSugeridoResponse resp = service.crearBorradores(request, 5L);

        assertThat(resp.totalBorradoresCreados()).isEqualTo(2);
        ArgumentCaptor<CompraRequest> captor = ArgumentCaptor.forClass(CompraRequest.class);
        verify(compraService, times(2)).crearBorrador(captor.capture());

        assertThat(captor.getAllValues().get(0).proveedorId()).isEqualTo(20L);
        assertThat(captor.getAllValues().get(0).lineas()).hasSize(2);
        assertThat(captor.getAllValues().get(1).proveedorId()).isEqualTo(21L);
        assertThat(captor.getAllValues().get(1).lineas()).hasSize(1);
    }

    private Producto producto(Long id, String sku, String desc) {
        Producto p = new Producto();
        p.setIdProducto(id);
        p.setSku(sku);
        p.setDescripcion(desc);
        p.setActivo(true);
        p.setEsCompuesto(false);
        return p;
    }

    private Inventario inventario(Producto p, Bodega b, String disp, String costo) {
        Inventario i = new Inventario();
        i.setProducto(p);
        i.setBodega(b);
        i.setUnidadesDisponibles(new BigDecimal(disp));
        i.setUnidadesReservadas(BigDecimal.ZERO);
        i.setCostoPromedio(new BigDecimal(costo));
        return i;
    }

    private DetalleFacturaVentaRepository.VentaMensualProductoProjection ventaProj(
            Long productoId, int anio, int mes, String qty, String valor) {
        return new DetalleFacturaVentaRepository.VentaMensualProductoProjection() {
            @Override public Long getProductoId() { return productoId; }
            @Override public Integer getAnio() { return anio; }
            @Override public Integer getMes() { return mes; }
            @Override public BigDecimal getCantidadVendida() { return new BigDecimal(qty); }
            @Override public BigDecimal getValorVendido() { return new BigDecimal(valor); }
        };
    }
}
