package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;

public record ProductoSugerenciaResponse(
        Long id,
        String sku,
        String descripcion,
        String nombreFactura,
        String codigoBarras,
        BigDecimal precioVenta) {
}
