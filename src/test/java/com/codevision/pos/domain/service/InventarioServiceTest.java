package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoComponente;
import com.codevision.pos.domain.entity.compras.DetalleFacturaCompra;
import com.codevision.pos.domain.entity.compras.FacturaCompra;
import com.codevision.pos.domain.entity.inventario.Inventario;
import com.codevision.pos.domain.entity.inventario.InventarioLote;
import com.codevision.pos.domain.entity.inventario.TipoMovimientoInventario;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import com.codevision.pos.domain.entity.ventas.DetalleVentaComponente;
import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import com.codevision.pos.domain.repository.catalogo.ProductoComponenteRepository;
import com.codevision.pos.domain.repository.ventas.DetalleVentaComponenteRepository;
import com.codevision.pos.domain.service.dto.inventario.AjusteInventarioRequest;
import com.codevision.pos.domain.service.dto.inventario.LoteInventarioResponse;
import com.codevision.pos.domain.service.dto.inventario.StockResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.inventario.DetalleVentaLoteRepository;
import com.codevision.pos.domain.repository.inventario.InventarioLoteRepository;
import com.codevision.pos.domain.repository.inventario.InventarioRepository;
import com.codevision.pos.domain.repository.inventario.MovimientoInventarioRepository;
import com.codevision.pos.domain.repository.inventario.TipoMovimientoInventarioRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventarioServiceTest {

    @Mock private InventarioRepository inventarios;
    @Mock private InventarioLoteRepository lotes;
    @Mock private MovimientoInventarioRepository movimientos;
    @Mock private DetalleVentaLoteRepository ventasLote;
    @Mock private TipoMovimientoInventarioRepository tipos;
    @Mock private ProductoRepository productos;
    @Mock private BodegaRepository bodegas;
    @Mock private UsuarioRepository usuarios;
    @Mock private ProductoComponenteRepository componentes;
    @Mock private DetalleVentaComponenteRepository ventasComponente;

    private InventarioService service;

    @BeforeEach
    void setUp() {
        service = new InventarioService(
                inventarios, lotes, movimientos, ventasLote, tipos,
                productos, bodegas, usuarios, componentes, ventasComponente);
    }

    @Test
    void registrarEntradaCompraRecalculaCostoPromedioYReintentaSiHayCarreraDeAlta() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(2L); sucursal.setEmpresa(empresa);
        Bodega bodega = new Bodega(); bodega.setIdBodega(3L); bodega.setSucursal(sucursal); bodega.setActivo(true);

        Producto producto = new Producto();
        producto.setIdProducto(10L); producto.setSku("ARROZ-1"); producto.setActivo(true); producto.setControlaVencimiento(false);

        FacturaCompra fc = new FacturaCompra(); fc.setIdFacturaCompra(50L); fc.setNumeroFactura("FC-1");
        DetalleFacturaCompra det = new DetalleFacturaCompra();
        det.setFacturaCompra(fc); det.setProducto(producto);
        det.setCantidadBase(new BigDecimal("10.000")); det.setCostoUnitarioBase(new BigDecimal("2000.0000"));

        Inventario existente = new Inventario();
        existente.setIdInventario(1L); existente.setProducto(producto); existente.setBodega(bodega);
        existente.setUnidadesDisponibles(new BigDecimal("10.000"));
        existente.setCostoPromedio(new BigDecimal("1000.0000"));

        TipoMovimientoInventario tipoCompra = new TipoMovimientoInventario();
        tipoCompra.setCodigo("COMPRA");

        // Simula race condition: primera consulta vacía, saveAndFlush falla por UK, reconsulta obtiene el registro bloqueado
        when(inventarios.findForUpdate(10L, 3L)).thenReturn(Optional.empty(), Optional.of(existente));
        when(inventarios.saveAndFlush(any(Inventario.class))).thenThrow(new DataIntegrityViolationException("duplicate"));
        when(tipos.findByCodigoAndActivoTrue("COMPRA")).thenReturn(Optional.of(tipoCompra));

        service.registrarEntradaCompra(det, bodega, null, null);

        assertThat(existente.getUnidadesDisponibles()).isEqualByComparingTo("20.000");
        assertThat(existente.getCostoPromedio()).isEqualByComparingTo("1500.0000");
        verify(inventarios).save(existente);
        verify(movimientos).save(any());
    }

    @Test
    void registrarSalidaVentaConsumeLotesPorOrdenFefo() {
        Bodega bodega = new Bodega(); bodega.setIdBodega(3L); bodega.setCodigo("BOD1");
        Producto producto = new Producto();
        producto.setIdProducto(10L); producto.setSku("LECHE-1"); producto.setControlaVencimiento(true);

        FacturaVenta fv = new FacturaVenta(); fv.setIdFacturaVenta(90L); fv.setBodega(bodega); fv.setConsecutivo("POS-9");
        DetalleFacturaVenta det = new DetalleFacturaVenta();
        det.setFacturaVenta(fv); det.setProducto(producto); det.setCantidadBase(new BigDecimal("5.000"));

        Inventario inv = new Inventario();
        inv.setProducto(producto); inv.setBodega(bodega);
        inv.setUnidadesDisponibles(new BigDecimal("8.000"));
        inv.setCostoPromedio(new BigDecimal("3000.0000"));

        InventarioLote lotePronto = new InventarioLote();
        lotePronto.setIdLote(1L); lotePronto.setCantidadDisponible(new BigDecimal("3.000"));
        lotePronto.setFechaVencimiento(LocalDate.now().plusDays(5)); lotePronto.setCostoUnitario(new BigDecimal("2900.0000"));

        InventarioLote loteDespues = new InventarioLote();
        loteDespues.setIdLote(2L); loteDespues.setCantidadDisponible(new BigDecimal("5.000"));
        loteDespues.setFechaVencimiento(LocalDate.now().plusDays(30)); loteDespues.setCostoUnitario(new BigDecimal("3100.0000"));

        TipoMovimientoInventario tipoVenta = new TipoMovimientoInventario(); tipoVenta.setCodigo("VENTA");

        when(inventarios.findForUpdate(10L, 3L)).thenReturn(Optional.of(inv));
        when(tipos.findByCodigoAndActivoTrue("VENTA")).thenReturn(Optional.of(tipoVenta));
        when(lotes.findAvailableFefoForUpdate(eq(10L), eq(3L), any())).thenReturn(List.of(lotePronto, loteDespues));

        List<InventarioService.AsignacionLote> asignaciones = service.registrarSalidaVenta(det, null);

        assertThat(asignaciones).hasSize(2);
        assertThat(asignaciones.get(0).loteId()).isEqualTo(1L);
        assertThat(asignaciones.get(0).cantidad()).isEqualByComparingTo("3.000");
        assertThat(asignaciones.get(1).loteId()).isEqualTo(2L);
        assertThat(asignaciones.get(1).cantidad()).isEqualByComparingTo("2.000");
        assertThat(lotePronto.getCantidadDisponible()).isEqualByComparingTo("0.000");
        assertThat(loteDespues.getCantidadDisponible()).isEqualByComparingTo("3.000");
        assertThat(inv.getUnidadesDisponibles()).isEqualByComparingTo("3.000");
        verify(ventasLote, times(2)).save(any());
    }

    @Test
    void registrarSalidaVentaRechazaStockNegativo() {
        Bodega bodega = new Bodega(); bodega.setIdBodega(3L); bodega.setCodigo("BOD1");
        Producto producto = new Producto(); producto.setIdProducto(10L); producto.setSku("PAN-1");
        FacturaVenta fv = new FacturaVenta(); fv.setBodega(bodega);
        DetalleFacturaVenta det = new DetalleFacturaVenta();
        det.setFacturaVenta(fv); det.setProducto(producto); det.setCantidadBase(new BigDecimal("5.000"));

        Inventario inv = new Inventario();
        inv.setUnidadesDisponibles(new BigDecimal("2.000"));

        when(inventarios.findForUpdate(10L, 3L)).thenReturn(Optional.of(inv));

        assertThatThrownBy(() -> service.registrarSalidaVenta(det, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Stock insuficiente");
    }

    @Test
    void consultarBodegaFiltraYDevuelveDatosEnriquecidosDeProducto() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(2L); sucursal.setEmpresa(empresa);
        Bodega bodega = new Bodega(); bodega.setIdBodega(3L); bodega.setSucursal(sucursal);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(1L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        Producto producto = new Producto();
        producto.setIdProducto(10L); producto.setSku("7702177022245"); producto.setDescripcion("Leche Entera 1L");
        producto.setControlaVencimiento(true); producto.setPermiteFraccion(false);

        Inventario inv = new Inventario();
        inv.setProducto(producto); inv.setBodega(bodega);
        inv.setUnidadesDisponibles(new BigDecimal("25.000"));
        inv.setCostoPromedio(new BigDecimal("3500.0000"));

        PageRequest pageable = PageRequest.of(0, 10);
        when(bodegas.findById(3L)).thenReturn(Optional.of(bodega));
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(inventarios.buscarPorBodega(3L, "leche", true, pageable)).thenReturn(new PageImpl<>(List.of(inv)));

        Page<StockResponse> page = service.consultarBodega(3L, "  leche ", true, pageable, 1L);

        assertThat(page.getContent()).hasSize(1);
        StockResponse item = page.getContent().get(0);
        assertThat(item.sku()).isEqualTo("7702177022245");
        assertThat(item.descripcion()).isEqualTo("Leche Entera 1L");
        assertThat(item.disponible()).isEqualByComparingTo("25.000");
        assertThat(item.controlaVencimiento()).isTrue();
    }

    @Test
    void consultarLotesBodegaMarcaVencidosYProximosAVencer() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(2L); sucursal.setEmpresa(empresa);
        Bodega bodega = new Bodega(); bodega.setIdBodega(3L); bodega.setSucursal(sucursal);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(1L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        Producto producto = new Producto();
        producto.setIdProducto(10L); producto.setSku("YOG-1"); producto.setDescripcion("Yogurt");

        InventarioLote vencido = new InventarioLote();
        vencido.setIdLote(1L); vencido.setProducto(producto); vencido.setBodega(bodega);
        vencido.setNumeroLote("L-01"); vencido.setFechaVencimiento(LocalDate.now().minusDays(2));
        vencido.setCantidadInicial(new BigDecimal("10.000")); vencido.setCantidadDisponible(new BigDecimal("4.000"));
        vencido.setCostoUnitario(new BigDecimal("2000.0000"));

        InventarioLote proximo = new InventarioLote();
        proximo.setIdLote(2L); proximo.setProducto(producto); proximo.setBodega(bodega);
        proximo.setNumeroLote("L-02"); proximo.setFechaVencimiento(LocalDate.now().plusDays(10));
        proximo.setCantidadInicial(new BigDecimal("10.000")); proximo.setCantidadDisponible(new BigDecimal("10.000"));
        proximo.setCostoUnitario(new BigDecimal("2100.0000"));

        PageRequest pageable = PageRequest.of(0, 10);
        when(bodegas.findById(3L)).thenReturn(Optional.of(bodega));
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(lotes.buscarPorBodega(eq(3L), isNull(), eq(true), eq(LocalDate.now().plusDays(30)), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(vencido, proximo)));

        Page<LoteInventarioResponse> res = service.consultarLotesBodega(3L, null, 30, true, pageable, 1L);

        assertThat(res.getContent()).hasSize(2);
        assertThat(res.getContent().get(0).vencido()).isTrue();
        assertThat(res.getContent().get(0).proximoAVencer()).isFalse();
        assertThat(res.getContent().get(1).vencido()).isFalse();
        assertThat(res.getContent().get(1).proximoAVencer()).isTrue();
    }

    @Test
    void registrarSalidaVentaCompuestoDescuentaArmadoYComponentesReservados() {
        Bodega bodega = new Bodega(); bodega.setIdBodega(3L); bodega.setCodigo("BD001");
        Producto vino = new Producto(); vino.setIdProducto(1015L); vino.setSku("1015"); vino.setControlaVencimiento(false);
        Producto galletas = new Producto(); galletas.setIdProducto(1016L); galletas.setSku("1016"); galletas.setControlaVencimiento(false);
        Producto ancheta = new Producto(); ancheta.setIdProducto(1017L); ancheta.setSku("1017"); ancheta.setEsCompuesto(true);

        FacturaVenta fv = new FacturaVenta(); fv.setIdFacturaVenta(200L); fv.setBodega(bodega); fv.setConsecutivo("POS-200");
        DetalleFacturaVenta det = new DetalleFacturaVenta();
        det.setIdDetalleVenta(300L); det.setFacturaVenta(fv); det.setProducto(ancheta);
        det.setCantidadBase(new BigDecimal("1.000"));

        ProductoComponente pcVino = new ProductoComponente();
        pcVino.setProductoPadre(ancheta); pcVino.setProductoHijo(vino); pcVino.setCantidad(BigDecimal.ONE);
        ProductoComponente pcGalletas = new ProductoComponente();
        pcGalletas.setProductoPadre(ancheta); pcGalletas.setProductoHijo(galletas); pcGalletas.setCantidad(BigDecimal.ONE);

        Inventario invAncheta = new Inventario();
        invAncheta.setProducto(ancheta); invAncheta.setBodega(bodega);
        invAncheta.setUnidadesDisponibles(new BigDecimal("8.000")); invAncheta.setCostoPromedio(BigDecimal.ZERO);

        Inventario invVino = new Inventario();
        invVino.setProducto(vino); invVino.setBodega(bodega);
        invVino.setUnidadesDisponibles(new BigDecimal("0.000"));
        invVino.setUnidadesReservadas(new BigDecimal("8.000"));
        invVino.setCostoPromedio(new BigDecimal("20000.0000"));

        Inventario invGalletas = new Inventario();
        invGalletas.setProducto(galletas); invGalletas.setBodega(bodega);
        invGalletas.setUnidadesDisponibles(new BigDecimal("2.000"));
        invGalletas.setUnidadesReservadas(new BigDecimal("8.000"));
        invGalletas.setCostoPromedio(new BigDecimal("8000.0000"));

        TipoMovimientoInventario tipoVenta = new TipoMovimientoInventario(); tipoVenta.setCodigo("VENTA");
        TipoMovimientoInventario tipoVentaComp = new TipoMovimientoInventario(); tipoVentaComp.setCodigo("VENTA_COMPONENTE");

        when(componentes.findAllActivosPorPadre(1017L))
                .thenReturn(List.of(pcVino, pcGalletas));
        when(inventarios.findForUpdate(1015L, 3L)).thenReturn(Optional.of(invVino));
        when(inventarios.findForUpdate(1016L, 3L)).thenReturn(Optional.of(invGalletas));
        when(inventarios.findForUpdate(1017L, 3L)).thenReturn(Optional.of(invAncheta));
        when(tipos.findByCodigoAndActivoTrue("VENTA")).thenReturn(Optional.of(tipoVenta));
        when(tipos.findByCodigoAndActivoTrue("VENTA_COMPONENTE")).thenReturn(Optional.of(tipoVentaComp));

        service.registrarSalidaVenta(det, null);

        // Descuenta 1 unidad a 1017 (disponible), 1 unidad a 1015 (reservado) y 1 unidad a 1016 (reservado)
        assertThat(invAncheta.getUnidadesDisponibles()).isEqualByComparingTo("7.000");
        assertThat(invVino.getUnidadesReservadas()).isEqualByComparingTo("7.000");
        assertThat(invVino.getUnidadesDisponibles()).isEqualByComparingTo("0.000");
        assertThat(invGalletas.getUnidadesReservadas()).isEqualByComparingTo("7.000");
        assertThat(invGalletas.getUnidadesDisponibles()).isEqualByComparingTo("2.000");
        verify(ventasComponente, times(2)).save(any(DetalleVentaComponente.class));
        verify(movimientos, times(3)).save(any());
    }

    @Test
    void reintegrarDevolucionVentaCompuestoReintegraArmadoYReservaComponentes() {
        Bodega bodega = new Bodega(); bodega.setIdBodega(3L); bodega.setCodigo("BD001");
        Producto vino = new Producto(); vino.setIdProducto(1015L); vino.setSku("1015"); vino.setControlaVencimiento(false);
        Producto ancheta = new Producto(); ancheta.setIdProducto(1017L); ancheta.setSku("1017"); ancheta.setEsCompuesto(true);

        FacturaVenta fv = new FacturaVenta(); fv.setIdFacturaVenta(200L); fv.setBodega(bodega); fv.setConsecutivo("POS-200");
        DetalleFacturaVenta det = new DetalleFacturaVenta();
        det.setIdDetalleVenta(300L); det.setFacturaVenta(fv); det.setProducto(ancheta);
        det.setCantidadBase(new BigDecimal("2.000"));

        DetalleVentaComponente snapVino = new DetalleVentaComponente();
        snapVino.setDetalleVenta(det);
        snapVino.setProductoHijo(vino);
        snapVino.setSkuSnapshot("1015");
        snapVino.setDescripcionSnapshot("Vino de uva");
        snapVino.setCantidadPorUnidad(BigDecimal.ONE);
        snapVino.setCantidadTotal(new BigDecimal("2.000"));
        snapVino.setCostoUnitarioSnapshot(new BigDecimal("20000.0000"));

        Inventario invAncheta = new Inventario();
        invAncheta.setProducto(ancheta); invAncheta.setBodega(bodega);
        invAncheta.setUnidadesDisponibles(new BigDecimal("6.000")); invAncheta.setCostoPromedio(BigDecimal.ZERO);

        Inventario invVino = new Inventario();
        invVino.setProducto(vino); invVino.setBodega(bodega);
        invVino.setUnidadesDisponibles(new BigDecimal("0.000"));
        invVino.setUnidadesReservadas(new BigDecimal("6.000"));
        invVino.setCostoPromedio(new BigDecimal("20000.0000"));

        TipoMovimientoInventario tipoDev = new TipoMovimientoInventario(); tipoDev.setCodigo("DEVOLUCION_VENTA");
        TipoMovimientoInventario tipoReing = new TipoMovimientoInventario(); tipoReing.setCodigo("REINGRESO_COMPONENTE");

        when(ventasComponente.findAllByDetalleVentaId(300L))
                .thenReturn(List.of(snapVino));
        when(inventarios.findForUpdate(1015L, 3L)).thenReturn(Optional.of(invVino));
        when(inventarios.findForUpdate(1017L, 3L)).thenReturn(Optional.of(invAncheta));
        when(tipos.findByCodigoAndActivoTrue("DEVOLUCION_VENTA")).thenReturn(Optional.of(tipoDev));
        when(tipos.findByCodigoAndActivoTrue("REINGRESO_COMPONENTE")).thenReturn(Optional.of(tipoReing));

        service.reintegrarDevolucionVenta(det, new BigDecimal("1.000"), 500L, null, "Devolución cliente");

        // Reintegra armada (+1 a 1017 disponible y +1 a 1015 reservado, 0 cambios en libre)
        assertThat(invAncheta.getUnidadesDisponibles()).isEqualByComparingTo("7.000");
        assertThat(invVino.getUnidadesReservadas()).isEqualByComparingTo("7.000");
        assertThat(invVino.getUnidadesDisponibles()).isEqualByComparingTo("0.000");
    }

    @Test
    void ajustarRechazaProductoCompuesto() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(2L); sucursal.setEmpresa(empresa);
        Bodega bodega = new Bodega(); bodega.setIdBodega(3L); bodega.setSucursal(sucursal); bodega.setActivo(true);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(1L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        Producto ancheta = new Producto();
        ancheta.setIdProducto(1017L); ancheta.setSku("1017"); ancheta.setActivo(true); ancheta.setEsCompuesto(true);

        when(productos.findById(1017L)).thenReturn(Optional.of(ancheta));

        AjusteInventarioRequest req = new AjusteInventarioRequest(
                1017L, 3L, BigDecimal.ONE, true, BigDecimal.ZERO, "Intento manual", 1L, null, null, null);

        assertThatThrownBy(() -> service.ajustar(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("compuesto");
    }
}
