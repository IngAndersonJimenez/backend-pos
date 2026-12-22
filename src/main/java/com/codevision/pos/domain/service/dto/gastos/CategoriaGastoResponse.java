package com.codevision.pos.domain.service.dto.gastos;

import java.time.LocalDateTime;

public record CategoriaGastoResponse(
        Long id,
        String codigo,
        String nombre,
        String descripcion,
        Boolean activo,
        LocalDateTime creadoEn
) { }
