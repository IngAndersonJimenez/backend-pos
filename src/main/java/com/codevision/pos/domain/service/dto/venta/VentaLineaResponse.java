package com.codevision.pos.domain.service.dto.venta;

import java.math.BigDecimal;

public record VentaLineaResponse(
        Long id,
        Long productoId,
        String sku,
        String descripcion,
        BigDecimal cantidad,
        BigDecimal cantidadBase,
        BigDecimal precioUnitario,
        BigDecimal descuento,
        BigDecimal impuesto,
        BigDecimal total) {
}
