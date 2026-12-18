package com.codevision.pos.domain.service.dto.organizacion;

import java.time.LocalDateTime;

public record UsuarioResumenResponse(
        Long id,
        Long empresaId,
        String nombre,
        String correo,
        String usuarioLogin,
        boolean activo,
        LocalDateTime creadoEn
) { }
