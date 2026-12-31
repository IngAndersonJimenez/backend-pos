package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SugeridoCompraResponse(
        Long bodegaId,
        String bodegaNombre,
        LocalDateTime generadoEn,
        int mesesHistorial,
        int diasCobertura,
        BigDecimal nivelServicioZ,
        boolean usarZPorAbc,
        String tipoSugerido,
        int totalEvaluados,
        int totalCriticos,
        int totalPorAgotar,
        int totalSobrestock,
        int totalOk,
        int totalClaseA,
        int totalClaseB,
        int totalClaseC,
        BigDecimal inversionMinimaTotal,
        BigDecimal inversionIntermediaTotal,
        BigDecimal inversionEscenarioTotal,
        BigDecimal inversionEstimadaTotal,
        List<SugeridoCompraProveedorResumenResponse> resumenPorProveedor,
        List<SugeridoCompraItemResponse> items
) {
}
