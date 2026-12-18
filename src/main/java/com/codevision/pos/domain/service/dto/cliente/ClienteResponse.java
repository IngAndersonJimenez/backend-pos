package com.codevision.pos.domain.service.dto.cliente;

public record ClienteResponse(Long id, Long empresaId, String tipoDocumento, String numeroDocumento,
                              String nombre, String correo, String telefono, String direccion, boolean activo) { }
