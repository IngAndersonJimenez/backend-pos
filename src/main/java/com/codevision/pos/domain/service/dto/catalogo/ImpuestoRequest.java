package com.codevision.pos.domain.service.dto.catalogo;

import java.math.BigDecimal;

public record ImpuestoRequest(String codigo, String descripcion, BigDecimal porcentaje, String tipo, Boolean activo) { }
