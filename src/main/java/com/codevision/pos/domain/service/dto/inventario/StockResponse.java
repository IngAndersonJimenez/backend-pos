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
        LocalDateTime actualizadoEn,
        BigDecimal reservado,
        boolean esCompuesto) {

    public StockResponse(Long productoId, Long bodegaId, BigDecimal disponible, BigDecimal costoPromedio) {
        this(productoId, bodegaId, disponible, costoPromedio, null, null, false, false, null, BigDecimal.ZERO, false);
    }

    public StockResponse(Long productoId, Long bodegaId, BigDecimal disponible, BigDecimal costoPromedio,
                         String sku, String descripcion, boolean controlaVencimiento, boolean permiteFraccion,
                         LocalDateTime actualizadoEn) {
        this(productoId, bodegaId, disponible, costoPromedio, sku, descripcion, controlaVencimiento,
                permiteFraccion, actualizadoEn, BigDecimal.ZERO, false);
    }
}
