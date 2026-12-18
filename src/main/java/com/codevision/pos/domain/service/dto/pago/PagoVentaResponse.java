package com.codevision.pos.domain.service.dto.pago;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoVentaResponse(Long id, Long ventaId, String consecutivoVenta, Long medioPagoId,
                                String codigoMedioPago, BigDecimal valor, String referencia,
                                LocalDateTime fecha, String estado) { }
