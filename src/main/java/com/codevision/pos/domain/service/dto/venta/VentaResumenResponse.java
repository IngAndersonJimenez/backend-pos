package com.codevision.pos.domain.service.dto.venta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record VentaResumenResponse(
        Long id,
        Long sucursalId,
        Long cajaSesionId,
        String consecutivo,
        String tipoDocumento,
        String estado,
        LocalDateTime fechaVenta,
        String nombreCliente,
        String documentoCliente,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal impuesto,
        BigDecimal total) {
}
