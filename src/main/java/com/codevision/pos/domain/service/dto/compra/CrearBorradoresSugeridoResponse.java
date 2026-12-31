package com.codevision.pos.domain.service.dto.compra;

import java.util.List;

public record CrearBorradoresSugeridoResponse(
        int totalBorradoresCreados,
        List<CompraResponse> borradores
) {
}
