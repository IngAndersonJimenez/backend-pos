package com.codevision.pos.domain.service.dto.compra;

import java.util.List;

public record CrearOrdenesSugeridoResponse(
        int totalOrdenesCreadas,
        List<OrdenCompraResponse> ordenes
) {
}
