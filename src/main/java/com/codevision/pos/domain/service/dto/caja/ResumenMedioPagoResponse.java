package com.codevision.pos.domain.service.dto.caja;

import java.math.BigDecimal;

public record ResumenMedioPagoResponse(
        String codigo,
        String descripcion,
        long cantidadPagos,
        BigDecimal total) {
}
