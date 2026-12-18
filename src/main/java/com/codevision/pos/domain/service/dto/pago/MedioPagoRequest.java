package com.codevision.pos.domain.service.dto.pago;

public record MedioPagoRequest(String codigo, String descripcion, Boolean requiereReferencia, Boolean activo) { }
