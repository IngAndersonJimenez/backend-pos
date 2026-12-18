package com.codevision.pos.domain.service.dto.dashboard;

import java.math.BigDecimal;

public record ProductoTopVentaResponse(Long productoId, String sku, String descripcion,
                                       BigDecimal cantidad, BigDecimal total) { }
