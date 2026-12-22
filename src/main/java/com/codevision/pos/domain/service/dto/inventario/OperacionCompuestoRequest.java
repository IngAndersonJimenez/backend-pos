package com.codevision.pos.domain.service.dto.inventario;

import java.math.BigDecimal;

public record OperacionCompuestoRequest(
        Long bodegaId,
        BigDecimal cantidad,
        String observacion) {
}
