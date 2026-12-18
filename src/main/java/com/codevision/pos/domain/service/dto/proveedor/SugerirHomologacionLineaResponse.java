package com.codevision.pos.domain.service.dto.proveedor;

public record SugerirHomologacionLineaResponse(
        String numeroLinea,
        Long productoIdSugerido,
        String skuSugerido,
        String descripcionSugerida,
        Long presentacionIdSugerida,
        String metodoEmparejamiento) {
}
