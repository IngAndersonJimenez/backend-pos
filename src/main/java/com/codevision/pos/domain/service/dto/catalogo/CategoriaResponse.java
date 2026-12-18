package com.codevision.pos.domain.service.dto.catalogo;

public record CategoriaResponse(Long id, Long categoriaPadreId, String descripcion, boolean activo) { }
