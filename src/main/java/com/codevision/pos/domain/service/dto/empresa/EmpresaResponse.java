package com.codevision.pos.domain.service.dto.empresa;

import java.time.LocalDateTime;

public record EmpresaResponse(
        Long id,
        String tipoDocumento,
        String numeroDocumento,
        String razonSocial,
        String nombreComercial,
        String correo,
        String telefono,
        String direccion,
        boolean activo,
        LocalDateTime creadoEn,
        LocalDateTime actualizadoEn
) {
}
