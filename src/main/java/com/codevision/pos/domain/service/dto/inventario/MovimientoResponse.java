package com.codevision.pos.domain.service.dto.inventario;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MovimientoResponse(
        Long id,
        Long productoId,
        Long bodegaId,
        String tipo,
        BigDecimal cantidad,
        BigDecimal cantidadFirmada,
        BigDecimal stockAnterior,
        BigDecimal stockPosterior,
        String documentoTipo,
        Long documentoId,
        LocalDateTime fecha,
        String observacion,
        String numeroLote) {
}
