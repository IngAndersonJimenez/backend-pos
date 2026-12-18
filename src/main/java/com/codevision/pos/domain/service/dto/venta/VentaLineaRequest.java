package com.codevision.pos.domain.service.dto.venta;

import java.math.BigDecimal;

public record VentaLineaRequest(Long productoId, Long presentacionId, BigDecimal cantidad, BigDecimal descuento) {
}
