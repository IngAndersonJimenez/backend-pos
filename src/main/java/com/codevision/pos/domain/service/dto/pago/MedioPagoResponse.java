package com.codevision.pos.domain.service.dto.pago;

public record MedioPagoResponse(Long id, String codigo, String descripcion, boolean requiereReferencia, boolean activo) { }
