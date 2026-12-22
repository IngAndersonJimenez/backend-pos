package com.codevision.pos.domain.service.dto.dashboard;

import java.math.BigDecimal;

public record VentaCategoriaResumenResponse(
        Long categoriaId,
        String categoria,
        BigDecimal unidades,
        BigDecimal total,
        BigDecimal porcentaje
) { }
