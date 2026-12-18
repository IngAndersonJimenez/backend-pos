package com.codevision.pos.domain.service.dto.organizacion;

public record BodegaResponse(Long id, Long sucursalId, String codigo, String nombre, String tipo, boolean activo) { }
