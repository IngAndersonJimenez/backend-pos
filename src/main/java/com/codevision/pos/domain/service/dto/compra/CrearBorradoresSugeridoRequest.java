package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;
import java.util.List;

public record CrearBorradoresSugeridoRequest(
        Long bodegaId,
        String observacion,
        List<Linea> lineas
) {
    public record Linea(
            Long productoId,
            Long proveedorId,
            Long presentacionId,
            BigDecimal cantidadPresentacion,
            BigDecimal costoUnitarioPresentacion
    ) {
    }
}
