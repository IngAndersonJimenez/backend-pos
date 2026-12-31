package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;
import java.util.List;

public record RegistrarRecepcionOrdenRequest(
        List<LineaRecepcion> lineas
) {
    public record LineaRecepcion(
            Long detalleOrdenCompraId,
            BigDecimal cantidadRecibidaAhora
    ) {
    }
}
