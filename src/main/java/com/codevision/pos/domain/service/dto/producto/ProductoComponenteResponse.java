package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;

public record ProductoComponenteResponse(
        Long productoHijoId,
        String sku,
        String descripcion,
        BigDecimal cantidad) {
}
