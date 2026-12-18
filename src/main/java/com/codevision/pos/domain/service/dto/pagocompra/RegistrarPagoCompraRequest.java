package com.codevision.pos.domain.service.dto.pagocompra;

import java.math.BigDecimal;

public record RegistrarPagoCompraRequest(Long cuentaPorPagarId, Long medioPagoId,
                                         BigDecimal valorPagado, String referencia) { }
