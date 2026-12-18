package com.codevision.pos.domain.service.dto.venta;

import java.math.BigDecimal;

public record VentaPagoRequest(Long medioPagoId, BigDecimal valor, String referencia) {
}
