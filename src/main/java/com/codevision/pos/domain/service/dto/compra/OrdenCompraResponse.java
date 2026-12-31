package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record OrdenCompraResponse(
        Long id,
        String numeroOrden,
        Long bodegaId,
        String bodegaNombre,
        Long sucursalId,
        Long proveedorId,
        String proveedorNombre,
        String estado,
        LocalDate fechaEmision,
        LocalDate fechaEsperada,
        BigDecimal subtotal,
        BigDecimal total,
        String observacion,
        LocalDateTime fechaAprobacion,
        LocalDateTime fechaEnvio,
        LocalDateTime creadoEn,
        List<LineaResponse> lineas
) {
    public record LineaResponse(
            Long id,
            Long productoId,
            String sku,
            String descripcion,
            Long presentacionId,
            String presentacionNombre,
            BigDecimal factorABase,
            BigDecimal cantidadOrdenada,
            BigDecimal cantidadRecibida,
            BigDecimal cantidadPendiente,
            BigDecimal costoUnitarioEstimado,
            BigDecimal subtotal,
            boolean origenSugerido
    ) {
    }
}
