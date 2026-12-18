package com.codevision.pos.domain.service.dto.pago;

import java.math.BigDecimal;

public record RegistrarPagoVentaRequest(Long ventaId, Long medioPagoId, BigDecimal valor, String referencia) { }
