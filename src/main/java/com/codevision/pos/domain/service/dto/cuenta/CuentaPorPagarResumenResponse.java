package com.codevision.pos.domain.service.dto.cuenta;

import java.math.BigDecimal;

public record CuentaPorPagarResumenResponse(
        BigDecimal totalPendiente,
        BigDecimal totalVencido,
        long cuentasAbiertas,
        long cuentasVencidas,
        long proximasAVencer7Dias
) { }
