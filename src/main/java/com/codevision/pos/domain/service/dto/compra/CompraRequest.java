package com.codevision.pos.domain.service.dto.compra;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record CompraRequest(
        Long empresaId,
        Long sucursalId,
        Long proveedorId,
        String numeroFactura,
        LocalDate fechaEmision,
        LocalDateTime fechaEntrega,
        String observacion,
        Long usuarioId,
        List<CompraLineaRequest> lineas) {
}
