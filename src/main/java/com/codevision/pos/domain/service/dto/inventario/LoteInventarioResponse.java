package com.codevision.pos.domain.service.dto.inventario;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LoteInventarioResponse(
        Long id,
        Long productoId,
        String sku,
        String descripcion,
        Long bodegaId,
        String numeroLote,
        LocalDate fechaFabricacion,
        LocalDate fechaVencimiento,
        BigDecimal cantidadInicial,
        BigDecimal cantidadDisponible,
        BigDecimal costoUnitario,
        boolean vencido,
        boolean proximoAVencer,
        BigDecimal cantidadReservada) {

    public LoteInventarioResponse(
            Long id, Long productoId, String sku, String descripcion, Long bodegaId,
            String numeroLote, LocalDate fechaFabricacion, LocalDate fechaVencimiento,
            BigDecimal cantidadInicial, BigDecimal cantidadDisponible, BigDecimal costoUnitario,
            boolean vencido, boolean proximoAVencer) {
        this(id, productoId, sku, descripcion, bodegaId, numeroLote, fechaFabricacion, fechaVencimiento,
                cantidadInicial, cantidadDisponible, costoUnitario, vencido, proximoAVencer, BigDecimal.ZERO);
    }
}
