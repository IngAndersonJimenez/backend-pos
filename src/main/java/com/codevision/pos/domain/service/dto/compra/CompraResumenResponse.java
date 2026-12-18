package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record CompraResumenResponse(
        Long id,
        String numeroFactura,
        String estado,
        Long proveedorId,
        String nombreProveedor,
        String documentoProveedor,
        Long empresaId,
        Long sucursalId,
        LocalDate fechaEmision,
        LocalDateTime fechaEntrega,
        LocalDateTime fechaRegistro,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal impuesto,
        BigDecimal total) {
}
