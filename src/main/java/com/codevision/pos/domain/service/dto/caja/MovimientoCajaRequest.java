package com.codevision.pos.domain.service.dto.caja;

import java.math.BigDecimal;

public record MovimientoCajaRequest(String tipo, String concepto, BigDecimal valor, String referencia) { }
