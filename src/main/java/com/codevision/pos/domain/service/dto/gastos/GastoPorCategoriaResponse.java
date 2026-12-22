package com.codevision.pos.domain.service.dto.gastos;

import java.math.BigDecimal;

public record GastoPorCategoriaResponse(
        Long categoriaId,
        String categoriaNombre,
        long cantidad,
        BigDecimal total,
        BigDecimal porcentaje
) { }
