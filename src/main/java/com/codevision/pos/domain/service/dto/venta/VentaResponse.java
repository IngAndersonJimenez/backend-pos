package com.codevision.pos.domain.service.dto.venta;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record VentaResponse(
        Long id,
        String consecutivo,
        String estado,
        LocalDateTime fechaVenta,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal impuesto,
        BigDecimal total,
        List<VentaLineaResponse> lineas) {
}
