package com.codevision.pos.domain.service.dto.dashboard;

import java.math.BigDecimal;

public record ProductoReposicionResponse(
        Long productoId,
        String sku,
        String descripcion,
        Long bodegaId,
        String bodegaNombre,
        BigDecimal stockActual,
        BigDecimal stockMinimo,
        BigDecimal sugeridoReponer,
        BigDecimal unidadesVendidasPeriodo,
        String estado
) { }
