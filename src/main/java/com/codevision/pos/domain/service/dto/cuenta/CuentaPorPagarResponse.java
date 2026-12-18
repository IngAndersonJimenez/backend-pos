package com.codevision.pos.domain.service.dto.cuenta;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CuentaPorPagarResponse(Long id, Long facturaCompraId, String numeroFactura,
                                     Long proveedorId, String proveedor, Long empresaId,
                                     LocalDate fechaEmision, LocalDate fechaVencimiento,
                                     BigDecimal valorOriginal, BigDecimal saldoPendiente, String estado) { }
