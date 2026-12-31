package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;

public record SugeridoCompraProveedorResumenResponse(
        Long proveedorId,
        String proveedorNombre,
        int itemsPorReponer,
        int itemsCriticos,
        BigDecimal costoTotalEstimado
) {
}
