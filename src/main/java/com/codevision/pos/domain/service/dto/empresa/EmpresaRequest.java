package com.codevision.pos.domain.service.dto.empresa;

public record EmpresaRequest(
        Long idUser,
        String tipoDocumento,
        String numeroDocumento,
        String razonSocial,
        String nombreComercial,
        String correo,
        String telefono,
        String direccion
) {
}
