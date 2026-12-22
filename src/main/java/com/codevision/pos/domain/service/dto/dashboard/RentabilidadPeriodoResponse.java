package com.codevision.pos.domain.service.dto.dashboard;

import java.math.BigDecimal;

public record RentabilidadPeriodoResponse(
        BigDecimal ventasTotales,
        BigDecimal ventasNetas,
        BigDecimal costoEstimadoVentas,
        BigDecimal utilidadBrutaEstimada,
        BigDecimal margenBrutoPorcentaje,
        BigDecimal coberturaCostoPorcentaje,
        BigDecimal comprasTotal,
        long comprasCantidad,
        BigDecimal balanceComercial,
        BigDecimal gastosPeriodo,
        long gastosCantidad,
        BigDecimal utilidadNetaOperativaEstimada
) { }
