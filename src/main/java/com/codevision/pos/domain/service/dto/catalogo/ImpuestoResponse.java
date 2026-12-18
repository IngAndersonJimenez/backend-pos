package com.codevision.pos.domain.service.dto.catalogo;

import java.math.BigDecimal;

public record ImpuestoResponse(Long id, String codigo, String descripcion, BigDecimal porcentaje, String tipo, boolean activo) { }
