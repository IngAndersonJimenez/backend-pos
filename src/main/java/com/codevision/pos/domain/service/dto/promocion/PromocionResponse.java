package com.codevision.pos.domain.service.dto.promocion;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PromocionResponse(
        Long id,
        Long empresaId,
        String nombre,
        String descripcion,
        String tipo,
        BigDecimal valor,
        LocalDateTime fechaInicio,
        LocalDateTime fechaFin,
        String estado,
        boolean vigente,
        List<Long> productoIds,
        List<ProductoResumen> productos
) {
    public record ProductoResumen(Long id, String sku, String descripcion) { }
}
