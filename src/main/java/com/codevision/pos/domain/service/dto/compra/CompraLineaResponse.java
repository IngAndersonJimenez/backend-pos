package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;

public record CompraLineaResponse(
        Long id,
        Long productoId,
        String sku,
        String descripcion,
        boolean controlaVencimiento,
        BigDecimal cantidadPresentacion,
        BigDecimal cantidadBase,
        BigDecimal costoUnitarioBase,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal impuesto,
        BigDecimal total) {
}
