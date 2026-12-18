package com.codevision.pos.domain.service.dto.venta;

import java.math.BigDecimal;
import java.util.List;

public record CotizacionVentaResponse(
        BigDecimal cantidadTotal,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal impuesto,
        BigDecimal total,
        List<VentaLineaResponse> lineas) {
}
