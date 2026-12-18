package com.codevision.pos.domain.service.dto.organizacion;

public record SucursalResponse(Long id, String codigo, String nombre, String direccion, String telefono,
                               String ciudad, boolean activo) { }
