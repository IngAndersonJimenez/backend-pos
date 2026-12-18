package com.codevision.pos.domain.service.dto.cliente;

public record ClienteRequest(Long empresaId, String tipoDocumento, String numeroDocumento,
                             String nombre, String correo, String telefono, String direccion, Boolean activo) { }
