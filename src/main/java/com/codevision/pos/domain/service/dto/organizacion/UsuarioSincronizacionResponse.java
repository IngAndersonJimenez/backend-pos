package com.codevision.pos.domain.service.dto.organizacion;

public record UsuarioSincronizacionResponse(Long id, Long empresaId, String nombre, String correo,
                                            boolean creado) { }
