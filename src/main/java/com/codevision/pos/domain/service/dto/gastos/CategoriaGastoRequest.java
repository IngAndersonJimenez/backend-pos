package com.codevision.pos.domain.service.dto.gastos;

public record CategoriaGastoRequest(
        String codigo,
        String nombre,
        String descripcion,
        Boolean activo
) { }
