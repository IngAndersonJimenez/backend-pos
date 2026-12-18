package com.codevision.pos.domain.service.dto.venta;

import java.util.List;

public record CotizarVentaRequest(
        Long empresaId,
        Long sucursalId,
        Long bodegaId,
        List<VentaLineaRequest> lineas) {
}
