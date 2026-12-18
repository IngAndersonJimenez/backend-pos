package com.codevision.pos.domain.service.dto.dashboard;

import java.math.BigDecimal;

public record VentaMedioPagoResumenResponse(String codigo, String descripcion, long cantidad, BigDecimal total) { }
