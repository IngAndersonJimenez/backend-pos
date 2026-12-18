package com.codevision.pos.domain.service.dto.inventario;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AjusteInventarioRequest(
        Long productoId,
        Long bodegaId,
        BigDecimal cantidad,
        boolean entrada,
        BigDecimal costoUnitario,
        String observacion,
        Long usuarioId,
        String numeroLote,
        LocalDate fechaFabricacion,
        LocalDate fechaVencimiento) {
}
