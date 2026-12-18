package com.codevision.pos.domain.service.dto.compra;

import java.util.List;

public record ContabilizarCompraRequest(
        Long bodegaId,
        Long usuarioId,
        List<CompraLoteRequest> lotes) {
}
