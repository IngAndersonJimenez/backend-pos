package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.caja.CajaSesionRepository;
import com.codevision.pos.domain.repository.compras.FacturaCompraRepository;
import com.codevision.pos.domain.repository.gastos.GastoRepository;
import com.codevision.pos.domain.repository.inventario.InventarioLoteRepository;
import com.codevision.pos.domain.repository.inventario.InventarioRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.CuentaPorPagarRepository;
import com.codevision.pos.domain.repository.pagos.VentaPagoRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.repository.ventas.FacturaVentaRepository;
import com.codevision.pos.domain.service.dto.dashboard.DashboardResumenResponse;
import com.codevision.pos.domain.service.dto.dashboard.ProductoReposicionResponse;
import com.codevision.pos.domain.service.dto.dashboard.ProductoTopVentaResponse;
import com.codevision.pos.domain.service.dto.dashboard.RentabilidadPeriodoResponse;
import com.codevision.pos.domain.service.dto.dashboard.VentaCategoriaResumenResponse;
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
import java.time.ZoneId;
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
    private static final BigDecimal CIEN = new BigDecimal("100");
    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final LocalTime FIN_DE_DIA = LocalTime.of(23, 59, 59);

    private final UsuarioRepository usuarios;
    private final FacturaVentaRepository facturasVenta;
    private final DetalleFacturaVentaRepository detallesVenta;
    private final VentaPagoRepository ventaPagos;
    private final CajaSesionRepository cajaSesiones;
    private final InventarioRepository inventarios;
    private final InventarioLoteRepository lotes;
    private final CuentaPorPagarRepository cuentasPorPagar;
    private final FacturaCompraRepository facturasCompra;
    private final GastoRepository gastos;

    public DashboardService(UsuarioRepository usuarios,
                            FacturaVentaRepository facturasVenta,
                            DetalleFacturaVentaRepository detallesVenta,
                            VentaPagoRepository ventaPagos,
                            CajaSesionRepository cajaSesiones,
                            InventarioRepository inventarios,
                            InventarioLoteRepository lotes,
                            CuentaPorPagarRepository cuentasPorPagar,
                            FacturaCompraRepository facturasCompra,
                            GastoRepository gastos) {
        this.usuarios = usuarios;
        this.facturasVenta = facturasVenta;
        this.detallesVenta = detallesVenta;
        this.ventaPagos = ventaPagos;
        this.cajaSesiones = cajaSesiones;
        this.inventarios = inventarios;
        this.lotes = lotes;
        this.cuentasPorPagar = cuentasPorPagar;
        this.facturasCompra = facturasCompra;
        this.gastos = gastos;
    }

    public DashboardResumenResponse resumen(Integer diasSolicitados, Long actorId) {
        Usuario actor = usuario(actorId);
        Long empresaId = actor.getEmpresa().getIdEmpresa();
        int dias = normalizarDias(diasSolicitados);

        LocalDate hoy = LocalDate.now(BOGOTA);
        LocalDate inicioPeriodo = hoy.minusDays(dias - 1L);
        LocalDateTime periodoInicio = inicioPeriodo.atStartOfDay();
        LocalDateTime hoyFinInclusivo = hoy.atTime(FIN_DE_DIA);
        LocalDateTime hoyFinExclusivo = hoy.plusDays(1).atStartOfDay();

        // Fuente única de verdad para KPIs de hoy, acumulado del periodo y gráfico diario
        List<VentaDiariaResponse> serieVentas = construirSerieVentas(empresaId, inicioPeriodo, hoy, periodoInicio, hoyFinExclusivo);
        VentaDiariaResponse filaHoy = serieVentas.getLast();
        BigDecimal ventasHoy = dinero(filaHoy.total());
        long transaccionesHoy = filaHoy.transacciones();
        BigDecimal ticketPromedioHoy = transaccionesHoy > 0
                ? ventasHoy.divide(BigDecimal.valueOf(transaccionesHoy), 2, RoundingMode.HALF_UP)
                : ZERO;

        BigDecimal ventasPeriodo = dinero(serieVentas.stream()
                .map(VentaDiariaResponse::total)
                .reduce(ZERO, BigDecimal::add));
        long transaccionesPeriodo = serieVentas.stream()
                .mapToLong(VentaDiariaResponse::transacciones)
                .sum();

        long cajasAbiertas = cajaSesiones.findAbiertasPorEmpresa(empresaId, "ABIERTA").size();
        long productosSinStock = inventarios.contarSinStockPorEmpresa(empresaId);
        long lotesPorVencer = lotes.contarPorVencerPorEmpresa(empresaId, hoy.plusDays(30));

        CuentaPorPagarRepository.ResumenProjection cxp =
                cuentasPorPagar.resumenPorEmpresa(empresaId, hoy, hoy.plusDays(7));
        BigDecimal cxpPendiente = dinero(cxp == null ? null : cxp.getTotalPendiente());
        BigDecimal cxpVencido = dinero(cxp == null ? null : cxp.getTotalVencido());
        long cxpVencidas = cxp == null || cxp.getCuentasVencidas() == null ? 0L : cxp.getCuentasVencidas();

        List<VentaMedioPagoResumenResponse> porMedio = construirMediosPago(empresaId, periodoInicio, hoyFinInclusivo);
        List<ProductoTopVentaResponse> topProductos = construirTopProductos(empresaId, periodoInicio, hoyFinInclusivo);
        List<ProductoReposicionResponse> productosPorReponer = construirProductosPorReponer(empresaId, periodoInicio, hoyFinInclusivo);
        List<VentaCategoriaResumenResponse> ventasPorCategoria = construirVentasPorCategoria(empresaId, periodoInicio, hoyFinInclusivo, ventasPeriodo);
        RentabilidadPeriodoResponse rentabilidadPeriodo = construirRentabilidadPeriodo(empresaId, inicioPeriodo, hoy, periodoInicio, hoyFinInclusivo, ventasPeriodo);

        return new DashboardResumenResponse(
                dias,
                LocalDateTime.now(BOGOTA),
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
                topProductos,
                productosPorReponer,
                ventasPorCategoria,
                rentabilidadPeriodo
        );
    }

    private List<VentaDiariaResponse> construirSerieVentas(Long empresaId, LocalDate inicio, LocalDate fin,
                                                           LocalDateTime desde, LocalDateTime hastaExclusiva) {
        Map<LocalDate, VentaDiariaResponse> porFecha = new HashMap<>();
        List<FacturaVentaRepository.VentaDiariaProjection> filas =
                facturasVenta.ventasDiariasPagadas(empresaId, desde, hastaExclusiva);
        if (filas != null) {
            for (FacturaVentaRepository.VentaDiariaProjection fila : filas) {
                if (fila == null || fila.getFecha() == null || fila.getFecha().isBlank()) continue;
                LocalDate fecha = LocalDate.parse(fila.getFecha());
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

    private List<ProductoReposicionResponse> construirProductosPorReponer(Long empresaId,
                                                                          LocalDateTime desde,
                                                                          LocalDateTime hasta) {
        List<InventarioRepository.ProductoReposicionProjection> filas =
                inventarios.topProductosPorReponer(empresaId, desde, hasta, 8);
        if (filas == null) return List.of();
        List<ProductoReposicionResponse> out = new ArrayList<>(filas.size());
        for (InventarioRepository.ProductoReposicionProjection fila : filas) {
            if (fila == null) continue;
            BigDecimal stockActual = cantidad(fila.getStockActual());
            BigDecimal stockMinimo = cantidad(fila.getStockMinimo());
            BigDecimal stockMaximo = fila.getStockMaximo() == null ? null : cantidad(fila.getStockMaximo());
            BigDecimal vendidas = cantidad(fila.getUnidadesVendidasPeriodo());
            BigDecimal stockNoNegativo = stockActual.max(ZERO_QTY);

            BigDecimal objetivo = stockMaximo != null
                    && stockMaximo.compareTo(stockMinimo) >= 0
                    && stockMaximo.compareTo(ZERO_QTY) > 0
                    ? stockMaximo
                    : stockMinimo;

            BigDecimal sugerido;
            if (objetivo.compareTo(stockNoNegativo) > 0) {
                sugerido = objetivo.subtract(stockNoNegativo).setScale(3, RoundingMode.HALF_UP);
            } else if (vendidas.compareTo(ZERO_QTY) > 0) {
                sugerido = vendidas.setScale(0, RoundingMode.CEILING).setScale(3, RoundingMode.HALF_UP);
            } else {
                sugerido = ZERO_QTY;
            }

            String estado = stockActual.compareTo(ZERO_QTY) <= 0 ? "AGOTADO" : "BAJO";
            out.add(new ProductoReposicionResponse(
                    fila.getProductoId(),
                    fila.getSku() == null ? "" : fila.getSku(),
                    fila.getDescripcion() == null ? "" : fila.getDescripcion(),
                    fila.getBodegaId(),
                    fila.getBodegaNombre() == null ? "" : fila.getBodegaNombre(),
                    stockActual,
                    stockMinimo,
                    sugerido,
                    vendidas,
                    estado
            ));
        }
        return out;
    }

    private List<VentaCategoriaResumenResponse> construirVentasPorCategoria(Long empresaId,
                                                                            LocalDateTime desde,
                                                                            LocalDateTime hasta,
                                                                            BigDecimal ventasPeriodo) {
        List<DetalleFacturaVentaRepository.VentaCategoriaProjection> filas =
                detallesVenta.ventasPorCategoria(empresaId, desde, hasta, 8);
        if (filas == null || filas.isEmpty()) return List.of();
        BigDecimal base = ventasPeriodo.compareTo(ZERO) > 0
                ? ventasPeriodo
                : filas.stream()
                .map(f -> dinero(f == null ? null : f.getTotal()))
                .reduce(ZERO, BigDecimal::add);

        List<VentaCategoriaResumenResponse> out = new ArrayList<>(filas.size());
        for (DetalleFacturaVentaRepository.VentaCategoriaProjection fila : filas) {
            if (fila == null) continue;
            BigDecimal total = dinero(fila.getTotal());
            BigDecimal porcentaje = base.compareTo(ZERO) > 0
                    ? total.multiply(CIEN).divide(base, 2, RoundingMode.HALF_UP)
                    : ZERO;
            out.add(new VentaCategoriaResumenResponse(
                    fila.getCategoriaId(),
                    fila.getCategoria() == null ? "Sin categoría" : fila.getCategoria(),
                    cantidad(fila.getUnidades()),
                    total,
                    porcentaje
            ));
        }
        return out;
    }

    private RentabilidadPeriodoResponse construirRentabilidadPeriodo(Long empresaId,
                                                                     LocalDate inicioPeriodo,
                                                                     LocalDate hoy,
                                                                     LocalDateTime desde,
                                                                     LocalDateTime hasta,
                                                                     BigDecimal ventasTotales) {
        DetalleFacturaVentaRepository.RentabilidadVentasProjection rent =
                detallesVenta.resumirRentabilidadVentas(empresaId, desde, hasta);
        BigDecimal ventasNetas = dinero(rent == null ? null : rent.getVentasNetas());
        BigDecimal costoEstimado = dinero(rent == null ? null : rent.getCostoEstimado());
        BigDecimal ventasNetasConCosto = dinero(rent == null ? null : rent.getVentasNetasConCosto());

        BigDecimal utilidadBruta = ventasNetas.subtract(costoEstimado).setScale(2, RoundingMode.HALF_UP);
        BigDecimal margenBruto = ventasNetas.compareTo(ZERO) > 0
                ? utilidadBruta.multiply(CIEN).divide(ventasNetas, 2, RoundingMode.HALF_UP)
                : ZERO;
        BigDecimal coberturaCosto = ventasNetas.compareTo(ZERO) > 0
                ? ventasNetasConCosto.multiply(CIEN).divide(ventasNetas, 2, RoundingMode.HALF_UP)
                : ZERO;

        FacturaCompraRepository.ResumenComprasProjection compras =
                facturasCompra.resumirContabilizadasEnRango(empresaId, inicioPeriodo, hoy);
        BigDecimal comprasTotal = dinero(compras == null ? null : compras.getTotal());
        long comprasCantidad = compras == null || compras.getCantidad() == null ? 0L : compras.getCantidad();
        BigDecimal balanceComercial = ventasTotales.subtract(comprasTotal).setScale(2, RoundingMode.HALF_UP);

        GastoRepository.ResumenGastosProjection resumenGastos =
                gastos.resumirRegistradosEnRango(empresaId, inicioPeriodo, hoy);
        BigDecimal gastosPeriodo = dinero(resumenGastos == null ? null : resumenGastos.getTotal());
        long gastosCantidad = resumenGastos == null || resumenGastos.getCantidad() == null ? 0L : resumenGastos.getCantidad();
        BigDecimal utilidadNetaOperativa = utilidadBruta.subtract(gastosPeriodo).setScale(2, RoundingMode.HALF_UP);

        return new RentabilidadPeriodoResponse(
                ventasTotales,
                ventasNetas,
                costoEstimado,
                utilidadBruta,
                margenBruto,
                coberturaCosto,
                comprasTotal,
                comprasCantidad,
                balanceComercial,
                gastosPeriodo,
                gastosCantidad,
                utilidadNetaOperativa
        );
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

    private BigDecimal cantidad(BigDecimal valor) {
        return valor == null ? ZERO_QTY : valor.setScale(3, RoundingMode.HALF_UP);
    }
}
