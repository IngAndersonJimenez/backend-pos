package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;

public record PresentacionResponse(Long id, String nombre, Long medidaId, BigDecimal factorABase,
                                   BigDecimal descuentoVolumenPct,
                                   boolean permiteCompra, boolean permiteVenta, boolean activo) { }
