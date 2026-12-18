package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;

public record CompraLineaRequest(
        Long productoId,
        Long presentacionId,
        BigDecimal cantidad,
        BigDecimal costoUnitarioPresentacion,
        BigDecimal descuento) {
}
