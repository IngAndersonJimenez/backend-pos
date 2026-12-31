package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record OrdenCompraRequest(
        Long bodegaId,
        Long proveedorId,
        LocalDate fechaEsperada,
        String observacion,
        List<Linea> lineas
) {
    public record Linea(
            Long productoId,
            Long presentacionId,
            BigDecimal cantidadOrdenada,
            BigDecimal costoUnitarioEstimado,
            Boolean origenSugerido
    ) {
    }
}
