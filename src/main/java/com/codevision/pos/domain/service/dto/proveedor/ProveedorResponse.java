package com.codevision.pos.domain.service.dto.proveedor;

public record ProveedorResponse(
        Long id,
        String tipoDocumento,
        String numeroDocumento,
        String razonSocial,
        String nombreComercial,
        String contacto,
        String correo,
        String telefono,
        String direccion,
        int plazoPagoDias,
        boolean activo) {
}
