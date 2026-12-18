package com.codevision.pos.domain.service.dto.compra;

import java.time.LocalDate;

public record CompraLoteRequest(
        Long detalleCompraId,
        String numeroLote,
        LocalDate fechaFabricacion,
        LocalDate fechaVencimiento) {
}
