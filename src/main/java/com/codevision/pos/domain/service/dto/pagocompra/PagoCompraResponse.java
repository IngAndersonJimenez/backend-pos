package com.codevision.pos.domain.service.dto.pagocompra;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoCompraResponse(Long id, Long cuentaPorPagarId, Long facturaCompraId,
                                 String numeroFactura, Long medioPagoId, String codigoMedioPago,
                                 BigDecimal valorPagado, LocalDateTime fechaPago, String referencia,
                                 String estado, Long usuarioId) { }
