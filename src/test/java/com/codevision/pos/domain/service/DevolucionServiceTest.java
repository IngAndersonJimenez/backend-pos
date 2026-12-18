package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.caja.CajaSesion;
import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.compras.DetalleFacturaCompra;
import com.codevision.pos.domain.entity.compras.FacturaCompra;
import com.codevision.pos.domain.entity.devoluciones.DetalleDevolucionCompra;
import com.codevision.pos.domain.entity.devoluciones.DetalleDevolucionVenta;
import com.codevision.pos.domain.entity.devoluciones.DevolucionCompra;
import com.codevision.pos.domain.entity.devoluciones.DevolucionVenta;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.CuentaPorPagar;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import com.codevision.pos.domain.repository.compras.DetalleFacturaCompraRepository;
import com.codevision.pos.domain.repository.compras.FacturaCompraRepository;
import com.codevision.pos.domain.repository.devoluciones.DetalleDevolucionCompraRepository;
import com.codevision.pos.domain.repository.devoluciones.DetalleDevolucionVentaRepository;
import com.codevision.pos.domain.repository.devoluciones.DevolucionCompraRepository;
import com.codevision.pos.domain.repository.devoluciones.DevolucionVentaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.CuentaPorPagarRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.repository.ventas.FacturaVentaRepository;
import com.codevision.pos.domain.service.dto.devolucion.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class DevolucionServiceTest {

    @Mock private DevolucionVentaRepository devVentas;
    @Mock private DetalleDevolucionVentaRepository detDevVentas;
    @Mock private FacturaVentaRepository facturasVenta;
    @Mock private DetalleFacturaVentaRepository detallesVenta;
    @Mock private DevolucionCompraRepository devCompras;
    @Mock private DetalleDevolucionCompraRepository detDevCompras;
    @Mock private FacturaCompraRepository facturasCompra;
    @Mock private DetalleFacturaCompraRepository detallesCompra;
    @Mock private CuentaPorPagarRepository cuentasPorPagar;
    @Mock private UsuarioRepository usuarios;
    @Mock private InventarioService inventarioService;
    @Mock private CajaService cajaService;

    @Test
    void devolucionVentaReintegraSoloVendibleYRegistraSalidaDeCaja() {
        Usuario actor = actor(10L, 1L);
        FacturaVenta fv = facturaVenta(100L, 1L, "POS-0001", "PAGADA");
        DetalleFacturaVenta detVendible = detVenta(201L, fv, 11L, "SKU-1", "Leche", new BigDecimal("5.000"));
        DetalleFacturaVenta detDanado = detVenta(202L, fv, 12L, "SKU-2", "Yogurt", new BigDecimal("3.000"));

        DevolucionVenta dev = new DevolucionVenta();
        dev.setIdDevolucionVenta(50L);
        dev.setFacturaVenta(fv);
        dev.setMotivo("Empaque roto y cambio");
        dev.setValorTotal(new BigDecimal("18000.00"));
        dev.setEstado("BORRADOR");
        dev.setUsuario(actor);

        DetalleDevolucionVenta l1 = new DetalleDevolucionVenta();
        l1.setIdDetalleDevolucion(1L); l1.setDevolucionVenta(dev); l1.setDetalleVenta(detVendible);
        l1.setCantidad(new BigDecimal("2.000")); l1.setValorUnitario(new BigDecimal("5000.0000"));
        l1.setValorTotal(new BigDecimal("10000.00")); l1.setReintegrarInventario(true); l1.setEstadoProducto("VENDIBLE");

        DetalleDevolucionVenta l2 = new DetalleDevolucionVenta();
        l2.setIdDetalleDevolucion(2L); l2.setDevolucionVenta(dev); l2.setDetalleVenta(detDanado);
        l2.setCantidad(new BigDecimal("1.000")); l2.setValorUnitario(new BigDecimal("8000.0000"));
        l2.setValorTotal(new BigDecimal("8000.00")); l2.setReintegrarInventario(false); l2.setEstadoProducto("DANADO");

        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));
        when(devVentas.findByIdForUpdate(50L)).thenReturn(Optional.of(dev));
        when(detDevVentas.findAllByDevolucionVenta_IdDevolucionVenta(50L)).thenReturn(List.of(l1, l2));
        when(detDevVentas.sumarCantidadDevueltaActiva(any(), eq(50L))).thenReturn(BigDecimal.ZERO);

        DevolucionVentaService service = new DevolucionVentaService(
                devVentas, detDevVentas, facturasVenta, detallesVenta, usuarios, inventarioService, cajaService);

        DevolucionVentaResponse processed = service.procesar(
                50L, new ProcesarDevolucionVentaRequest(7L, true), 10L);

        assertThat(processed.estado()).isEqualTo("PROCESADA");
        verify(inventarioService, times(1))
                .reintegrarDevolucionVenta(eq(detVendible), eq(new BigDecimal("2.000")), eq(50L), eq(10L), any());
        verify(inventarioService, never())
                .reintegrarDevolucionVenta(eq(detDanado), any(), any(), any(), any());
        verify(cajaService).registrarMovimientoVinculado(
                eq(7L), eq("DEVOLUCION"), any(), eq(new BigDecimal("18000.00")),
                eq("DEVOLUCION_VENTA"), eq(50L), eq("POS-0001"), eq(10L));

        // Second processing attempt must be rejected
        assertThatThrownBy(() -> service.procesar(50L, new ProcesarDevolucionVentaRequest(7L, true), 10L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BORRADOR");
    }

    @Test
    void devolucionVentaRechazaSuperarCantidadVendida() {
        Usuario actor = actor(10L, 1L);
        FacturaVenta fv = facturaVenta(100L, 1L, "POS-0002", "PAGADA");
        DetalleFacturaVenta det = detVenta(201L, fv, 11L, "SKU-1", "Arroz", new BigDecimal("2.000"));

        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));
        when(facturasVenta.findById(100L)).thenReturn(Optional.of(fv));
        when(detallesVenta.findById(201L)).thenReturn(Optional.of(det));
        when(detDevVentas.sumarCantidadDevueltaActiva(201L, null)).thenReturn(new BigDecimal("1.000"));

        DevolucionVentaService service = new DevolucionVentaService(
                devVentas, detDevVentas, facturasVenta, detallesVenta, usuarios, inventarioService, cajaService);

        RegistrarDevolucionVentaRequest req = new RegistrarDevolucionVentaRequest(
                100L, "Sobrepasa",
                List.of(new LineaDevolucionVentaRequest(201L, new BigDecimal("2"), new BigDecimal("3000"),
                        new BigDecimal("6000"), true, "VENDIBLE")));

        assertThatThrownBy(() -> service.registrarBorrador(req, 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("supera la cantidad vendida");
    }

    @Test
    void devolucionCompraDescuentaStockYReduceCuentaPorPagarHastaPagada() {
        Usuario actor = actor(10L, 1L);
        FacturaCompra fc = facturaCompra(300L, 1L, "FC-88", "CONTABILIZADA");
        DetalleFacturaCompra detCompra = detCompra(401L, fc, 21L, "SKU-9", "Aceite", new BigDecimal("10.000"));

        DevolucionCompra dev = new DevolucionCompra();
        dev.setIdDevolucionCompra(80L);
        dev.setFacturaCompra(fc);
        dev.setMotivo("Producto averiado en entrega");
        dev.setValorTotal(new BigDecimal("50000.00"));
        dev.setEstado("BORRADOR");
        dev.setUsuario(actor);

        DetalleDevolucionCompra linea = new DetalleDevolucionCompra();
        linea.setIdDetalleDevolucionCompra(1L);
        linea.setDevolucionCompra(dev);
        linea.setDetalleCompra(detCompra);
        linea.setCantidad(new BigDecimal("2.000"));
        linea.setCostoUnitario(new BigDecimal("25000.0000"));
        linea.setValorTotal(new BigDecimal("50000.00"));

        CuentaPorPagar cxp = new CuentaPorPagar();
        cxp.setIdCuentaPorPagar(90L);
        cxp.setFacturaCompra(fc);
        cxp.setFechaEmision(LocalDate.now().minusDays(5));
        cxp.setFechaVencimiento(LocalDate.now().plusDays(15));
        cxp.setValorOriginal(new BigDecimal("50000.00"));
        cxp.setSaldoPendiente(new BigDecimal("50000.00"));
        cxp.setEstado("PENDIENTE");

        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));
        when(devCompras.findByIdForUpdate(80L)).thenReturn(Optional.of(dev));
        when(detDevCompras.findAllByDevolucionCompra_IdDevolucionCompra(80L)).thenReturn(List.of(linea));
        when(detDevCompras.sumarCantidadDevueltaActiva(401L, 80L)).thenReturn(BigDecimal.ZERO);
        when(cuentasPorPagar.findByFacturaCompraForUpdate(300L)).thenReturn(Optional.of(cxp));

        DevolucionCompraService service = new DevolucionCompraService(
                devCompras, detDevCompras, facturasCompra, detallesCompra, usuarios, inventarioService, cuentasPorPagar);

        DevolucionCompraResponse processed = service.procesar(
                80L, new ProcesarDevolucionCompraRequest(1L, true), 10L);

        assertThat(processed.estado()).isEqualTo("PROCESADA");
        verify(inventarioService).registrarSalidaDevolucionCompra(
                eq(detCompra), eq(1L), eq(new BigDecimal("2.000")), eq(80L), eq(10L), any());
        assertThat(cxp.getSaldoPendiente()).isEqualByComparingTo("0.00");
        assertThat(cxp.getEstado()).isEqualTo("PAGADA");
    }

    private static Usuario actor(Long id, Long empresaId) {
        Empresa e = new Empresa(); e.setIdEmpresa(empresaId); e.setActivo(true);
        Usuario u = new Usuario(); u.setIdUsuario(id); u.setEmpresa(e); u.setActivo(true);
        return u;
    }

    private static FacturaVenta facturaVenta(Long id, Long empresaId, String consecutivo, String estado) {
        Empresa e = new Empresa(); e.setIdEmpresa(empresaId);
        Sucursal s = new Sucursal(); s.setIdSucursal(1L); s.setEmpresa(e);
        Bodega b = new Bodega(); b.setIdBodega(1L); b.setSucursal(s); b.setActivo(true);
        CajaSesion cs = new CajaSesion(); cs.setIdCajaSesion(7L);
        FacturaVenta f = new FacturaVenta();
        f.setIdFacturaVenta(id); f.setSucursal(s); f.setBodega(b); f.setCajaSesion(cs);
        f.setConsecutivo(consecutivo); f.setEstado(estado);
        return f;
    }

    private static DetalleFacturaVenta detVenta(Long id, FacturaVenta fv, Long prodId, String sku, String desc, BigDecimal cant) {
        Producto p = new Producto(); p.setIdProducto(prodId); p.setSku(sku); p.setDescripcion(desc);
        DetalleFacturaVenta d = new DetalleFacturaVenta();
        d.setIdDetalleVenta(id); d.setFacturaVenta(fv); d.setProducto(p);
        d.setSkuSnapshot(sku); d.setDescripcionSnapshot(desc);
        d.setCantidad(cant); d.setFactorABase(BigDecimal.ONE); d.setCantidadBase(cant);
        return d;
    }

    private static FacturaCompra facturaCompra(Long id, Long empresaId, String numero, String estado) {
        Empresa e = new Empresa(); e.setIdEmpresa(empresaId);
        Proveedor pr = new Proveedor(); pr.setIdProveedor(2L); pr.setRazonSocial("Proveedor Prueba");
        FacturaCompra fc = new FacturaCompra();
        fc.setIdFacturaCompra(id); fc.setEmpresa(e); fc.setProveedor(pr);
        fc.setNumeroFactura(numero); fc.setEstado(estado);
        return fc;
    }

    private static DetalleFacturaCompra detCompra(Long id, FacturaCompra fc, Long prodId, String sku, String desc, BigDecimal cant) {
        Producto p = new Producto(); p.setIdProducto(prodId); p.setSku(sku); p.setDescripcion(desc);
        DetalleFacturaCompra d = new DetalleFacturaCompra();
        d.setIdDetalleCompra(id); d.setFacturaCompra(fc); d.setProducto(p);
        d.setSkuSnapshot(sku); d.setDescripcionSnapshot(desc);
        d.setCantidadPresentacion(cant); d.setFactorABase(BigDecimal.ONE); d.setCantidadBase(cant);
        return d;
    }
}
