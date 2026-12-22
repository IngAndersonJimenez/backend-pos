package com.codevision.pos.domain.service.dto.inventario;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record EnsambleCompuestoResponse(
        Long id,
        Long productoId,
        String sku,
        String descripcion,
        Long bodegaId,
        String tipoOperacion,
        BigDecimal cantidad,
        BigDecimal unidadesArmadasResultantes,
        String observacion,
        LocalDateTime fechaOperacion) {
}
