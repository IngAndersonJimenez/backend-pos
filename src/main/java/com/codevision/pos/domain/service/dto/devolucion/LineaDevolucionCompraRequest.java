package com.codevision.pos.domain.service.dto.devolucion;

import java.math.BigDecimal;

public record LineaDevolucionCompraRequest(Long detalleCompraId, BigDecimal cantidad,
                                           BigDecimal costoUnitario, BigDecimal valorTotal) { }
