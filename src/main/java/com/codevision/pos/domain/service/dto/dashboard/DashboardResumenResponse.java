package com.codevision.pos.domain.service.dto.dashboard;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record DashboardResumenResponse(
        int diasPeriodo,
        LocalDateTime generadoEn,
        BigDecimal ventasHoy,
        long transaccionesHoy,
        BigDecimal ticketPromedioHoy,
        BigDecimal ventasPeriodo,
        long transaccionesPeriodo,
        long cajasAbiertas,
        long productosSinStock,
        long lotesPorVencer30Dias,
        BigDecimal cuentasPorPagarPendiente,
        BigDecimal cuentasPorPagarVencido,
        long cuentasPorPagarVencidas,
        List<VentaDiariaResponse> serieVentas,
        List<VentaMedioPagoResumenResponse> ventasPorMedioPago,
        List<ProductoTopVentaResponse> topProductos,
        List<ProductoReposicionResponse> productosPorReponer,
        List<VentaCategoriaResumenResponse> ventasPorCategoria,
        RentabilidadPeriodoResponse rentabilidadPeriodo
) { }
