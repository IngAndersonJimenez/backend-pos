package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record OrdenCompraResumenResponse(
        Long id,
        String numeroOrden,
        Long bodegaId,
        String bodegaNombre,
        Long sucursalId,
        Long proveedorId,
        String proveedorNombre,
        String estado,
        LocalDate fechaEmision,
        LocalDate fechaEsperada,
        BigDecimal subtotal,
        BigDecimal total,
        LocalDateTime creadoEn
) {
}
