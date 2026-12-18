package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;

public record CodigoBarrasResponse(Long id, String codigoBarras, String tipoCodigo,
                                    BigDecimal factorConversion, boolean principal, boolean activo) { }
