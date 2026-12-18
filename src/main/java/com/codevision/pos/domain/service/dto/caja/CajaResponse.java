package com.codevision.pos.domain.service.dto.caja;

public record CajaResponse(Long id, Long sucursalId, String sucursalCodigo, String sucursalNombre, boolean sucursalActiva,
                           String codigo, String descripcion, boolean activa) { }
