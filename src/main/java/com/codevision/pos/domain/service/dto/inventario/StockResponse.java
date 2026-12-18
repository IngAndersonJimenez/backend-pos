package com.codevision.pos.domain.service.dto.inventario;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record StockResponse(
        Long productoId,
        Long bodegaId,
        BigDecimal disponible,
        BigDecimal costoPromedio,
        String sku,
        String descripcion,
        boolean controlaVencimiento,
        boolean permiteFraccion,
        LocalDateTime actualizadoEn) {

    public StockResponse(Long productoId, Long bodegaId, BigDecimal disponible, BigDecimal costoPromedio) {
        this(productoId, bodegaId, disponible, costoPromedio, null, null, false, false, null);
    }
}
