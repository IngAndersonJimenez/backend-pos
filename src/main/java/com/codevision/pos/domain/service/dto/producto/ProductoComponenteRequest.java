package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;

public record ProductoComponenteRequest(Long productoHijoId, BigDecimal cantidad) {
}
