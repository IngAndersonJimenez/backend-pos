package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.caja.CajaSesionRepository;
import com.codevision.pos.domain.repository.inventario.InventarioLoteRepository;
import com.codevision.pos.domain.repository.inventario.InventarioRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.CuentaPorPagarRepository;
import com.codevision.pos.domain.repository.pagos.VentaPagoRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.repository.ventas.FacturaVentaRepository;
import com.codevision.pos.domain.service.dto.dashboard.DashboardResumenResponse;
import com.codevision.pos.domain.service.dto.dashboard.ProductoTopVentaResponse;
import com.codevision.pos.domain.service.dto.dashboard.VentaDiariaResponse;
import com.codevision.pos.domain.service.dto.dashboard.VentaMedioPagoResumenResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Service
@Transactional(readOnly = true)
public class DashboardService {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal ZERO_QTY = new BigDecimal("0.000");

    private final UsuarioRepository usuarios;
    private final FacturaVentaRepository facturasVenta;
    private final DetalleFacturaVentaRepository detallesVenta;
    private final VentaPagoRepository ventaPagos;
    private final CajaSesionRepository cajaSesiones;
    private final InventarioRepository inventarios;
    private final InventarioLoteRepository lotes;
    private final CuentaPorPagarRepository cuentasPorPagar;

    public DashboardService(UsuarioRepository usuarios,
                            FacturaVentaRepository facturasVenta,
                            DetalleFacturaVentaRepository detallesVenta,
                            VentaPagoRepository ventaPagos,
                            CajaSesionRepository cajaSesiones,
                            InventarioRepository inventarios,
                            InventarioLoteRepository lotes,
                            CuentaPorPagarRepository cuentasPorPagar) {
        this.usuarios = usuarios;
        this.facturasVenta = facturasVenta;
        this.detallesVenta = detallesVenta;
        this.ventaPagos = ventaPagos;
        this.cajaSesiones = cajaSesiones;
        this.inventarios = inventarios;
        this.lotes = lotes;
        this.cuentasPorPagar = cuentasPorPagar;
    }

    public DashboardResumenResponse resumen(Integer diasSolicitados, Long actorId) {
        Usuario actor = usuario(actorId);
        Long empresaId = actor.getEmpresa().getIdEmpresa();
        int dias = normalizarDias(diasSolicitados);

        LocalDate hoy = LocalDate.now();
        LocalDate inicioPeriodo = hoy.minusDays(dias - 1L);
        LocalDateTime hoyInicio = hoy.atStartOfDay();
        LocalDateTime hoyFin = hoy.atTime(LocalTime.MAX);
        LocalDateTime periodoInicio = inicioPeriodo.atStartOfDay();

        FacturaVentaRepository.ResumenVentasProjection resumenHoy =
                facturasVenta.resumirPagadasEnRango(empresaId, hoyInicio, hoyFin);
        BigDecimal ventasHoy = dinero(resumenHoy == null ? null : resumenHoy.getTotal());
        long transaccionesHoy = resumenHoy == null || resumenHoy.getTransacciones() == null ? 0L : resumenHoy.getTransacciones();
        BigDecimal ticketPromedioHoy = transaccionesHoy > 0
                ? ventasHoy.divide(BigDecimal.valueOf(transaccionesHoy), 2, RoundingMode.HALF_UP)
                : ZERO;

        FacturaVentaRepository.ResumenVentasProjection resumenPeriodo =
                facturasVenta.resumirPagadasEnRango(empresaId, periodoInicio, hoyFin);
        BigDecimal ventasPeriodo = dinero(resumenPeriodo == null ? null : resumenPeriodo.getTotal());
        long transaccionesPeriodo = resumenPeriodo == null || resumenPeriodo.getTransacciones() == null
                ? 0L : resumenPeriodo.getTransacciones();

        long cajasAbiertas = cajaSesiones.findAbiertasPorEmpresa(empresaId, "ABIERTA").size();
        long productosSinStock = inventarios.contarSinStockPorEmpresa(empresaId);
        long lotesPorVencer = lotes.contarPorVencerPorEmpresa(empresaId, hoy.plusDays(30));

        CuentaPorPagarRepository.ResumenProjection cxp =
                cuentasPorPagar.resumenPorEmpresa(empresaId, hoy, hoy.plusDays(7));
        BigDecimal cxpPendiente = dinero(cxp == null ? null : cxp.getTotalPendiente());
        BigDecimal cxpVencido = dinero(cxp == null ? null : cxp.getTotalVencido());
        long cxpVencidas = cxp == null || cxp.getCuentasVencidas() == null ? 0L : cxp.getCuentasVencidas();

        List<VentaDiariaResponse> serieVentas = construirSerieVentas(empresaId, inicioPeriodo, hoy, periodoInicio, hoyFin);
        List<VentaMedioPagoResumenResponse> porMedio = construirMediosPago(empresaId, periodoInicio, hoyFin);
        List<ProductoTopVentaResponse> topProductos = construirTopProductos(empresaId, periodoInicio, hoyFin);

        return new DashboardResumenResponse(
                dias,
                LocalDateTime.now(),
                ventasHoy,
                transaccionesHoy,
                ticketPromedioHoy,
                ventasPeriodo,
                transaccionesPeriodo,
                cajasAbiertas,
                productosSinStock,
                lotesPorVencer,
                cxpPendiente,
                cxpVencido,
                cxpVencidas,
                serieVentas,
                porMedio,
                topProductos
        );
    }

    private List<VentaDiariaResponse> construirSerieVentas(Long empresaId, LocalDate inicio, LocalDate fin,
                                                           LocalDateTime desde, LocalDateTime hasta) {
        Map<LocalDate, VentaDiariaResponse> porFecha = new HashMap<>();
        List<FacturaVentaRepository.VentaDiariaProjection> filas =
                facturasVenta.ventasDiariasPagadas(empresaId, desde, hasta);
        if (filas != null) {
            for (FacturaVentaRepository.VentaDiariaProjection fila : filas) {
                if (fila == null || fila.getFecha() == null) continue;
                LocalDate fecha = fila.getFecha().toLocalDate();
                long tx = fila.getTransacciones() == null ? 0L : fila.getTransacciones();
                porFecha.put(fecha, new VentaDiariaResponse(fecha, dinero(fila.getTotal()), tx));
            }
        }
        List<VentaDiariaResponse> serie = new ArrayList<>();
        for (LocalDate cursor = inicio; !cursor.isAfter(fin); cursor = cursor.plusDays(1)) {
            serie.add(porFecha.getOrDefault(cursor, new VentaDiariaResponse(cursor, ZERO, 0L)));
        }
        return serie;
    }

    private List<VentaMedioPagoResumenResponse> construirMediosPago(Long empresaId, LocalDateTime desde, LocalDateTime hasta) {
        List<Object[]> filas = ventaPagos.resumirConfirmadosPorEmpresaYRango(empresaId, desde, hasta);
        if (filas == null) return List.of();
        List<VentaMedioPagoResumenResponse> out = new ArrayList<>(filas.size());
        for (Object[] fila : filas) {
            String codigo = String.valueOf(fila[0]);
            String descripcion = String.valueOf(fila[1]);
            long cantidad = fila[2] instanceof Number n ? n.longValue() : 0L;
            BigDecimal total = fila[3] instanceof BigDecimal b ? dinero(b) : ZERO;
            out.add(new VentaMedioPagoResumenResponse(codigo, descripcion, cantidad, total));
        }
        return out;
    }

    private List<ProductoTopVentaResponse> construirTopProductos(Long empresaId, LocalDateTime desde, LocalDateTime hasta) {
        List<Object[]> filas = detallesVenta.topProductosVendidos(empresaId, desde, hasta, PageRequest.of(0, 5));
        if (filas == null) return List.of();
        List<ProductoTopVentaResponse> out = new ArrayList<>(filas.size());
        for (Object[] fila : filas) {
            Long productoId = fila[0] instanceof Number n ? n.longValue() : null;
            String sku = fila[1] == null ? "" : String.valueOf(fila[1]);
            String descripcion = fila[2] == null ? "" : String.valueOf(fila[2]);
            BigDecimal cantidad = fila[3] instanceof BigDecimal b ? b.setScale(3, RoundingMode.HALF_UP) : ZERO_QTY;
            BigDecimal total = fila[4] instanceof BigDecimal b ? dinero(b) : ZERO;
            out.add(new ProductoTopVentaResponse(productoId, sku, descripcion, cantidad, total));
        }
        return out;
    }

    private int normalizarDias(Integer dias) {
        if (dias == null) return 7;
        if (dias <= 7) return 7;
        if (dias <= 14) return 14;
        return 30;
    }

    private Usuario usuario(Long id) {
        if (id == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario u = usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id));
        if (!Boolean.TRUE.equals(u.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return u;
    }

    private BigDecimal dinero(BigDecimal valor) {
        return valor == null ? ZERO : valor.setScale(2, RoundingMode.HALF_UP);
    }
}
