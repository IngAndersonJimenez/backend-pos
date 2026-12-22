package com.codevision.pos.domain.service.dto.gastos;

import java.math.BigDecimal;
import java.util.List;

public record GastoResumenResponse(
        BigDecimal totalRegistrado,
        long cantidadRegistrada,
        BigDecimal promedioPorGasto,
        List<GastoPorCategoriaResponse> porCategoria
) { }
