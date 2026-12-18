package com.codevision.pos.domain.service.dto.inventario;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record TransferenciaResponse(
        Long id,
        Long bodegaOrigenId,
        String bodegaOrigenCodigo,
        String bodegaOrigenNombre,
        Long bodegaDestinoId,
        String bodegaDestinoCodigo,
        String bodegaDestinoNombre,
        LocalDateTime fechaSolicitud,
        LocalDateTime fechaConfirmacion,
        String estado,
        Long usuarioId,
        String observacion,
        List<LineaResponse> lineas
) {
    public record LineaResponse(
            Long id,
            Long productoId,
            String sku,
            String descripcion,
            boolean controlaVencimiento,
            BigDecimal cantidadSolicitada,
            BigDecimal cantidadEnviada,
            BigDecimal cantidadRecibida
    ) { }
}
