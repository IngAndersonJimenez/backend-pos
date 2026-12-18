package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;

public record CodigoBarrasRequest(String codigoBarras, String tipoCodigo, BigDecimal factorConversion,
                                  boolean principal, boolean activo) { }
