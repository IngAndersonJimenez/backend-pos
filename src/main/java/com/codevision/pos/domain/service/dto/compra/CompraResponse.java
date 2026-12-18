package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CompraResponse(
        Long id,
        String numeroFactura,
        String estado,
        Long proveedorId,
        Long empresaId,
        Long sucursalId,
        LocalDate fechaEmision,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal impuesto,
        BigDecimal total,
        List<CompraLineaResponse> lineas) {
}
