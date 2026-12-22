package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;

public record ProductoImpuestoResponse(
        Long impuestoId,
        String codigo,
        String descripcion,
        BigDecimal porcentaje,
        String tipo,
        BigDecimal valorEspecifico,
        boolean incluidoEnPrecio,
        boolean activo) {

    public ProductoImpuestoResponse(Long impuestoId, BigDecimal valorEspecifico,
                                    boolean incluidoEnPrecio, boolean activo) {
        this(impuestoId, null, null, null, null, valorEspecifico, incluidoEnPrecio, activo);
    }
}
