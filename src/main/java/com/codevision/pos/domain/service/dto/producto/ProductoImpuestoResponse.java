package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;

public record ProductoImpuestoResponse(Long impuestoId, BigDecimal valorEspecifico,
                                       boolean incluidoEnPrecio, boolean activo) { }
