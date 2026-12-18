package com.codevision.pos.domain.service.dto.proveedor;

import java.util.List;

public record SugerirHomologacionesRequest(
        List<SugerirHomologacionLineaRequest> lineas) {
}
