package com.codevision.pos.domain.service.dto.inventario;

import java.math.BigDecimal;
import java.util.List;

public record DisponibilidadCompuestoResponse(
        Long productoId,
        String sku,
        String descripcion,
        Long bodegaId,
        BigDecimal unidadesArmadas,
        BigDecimal maximoAdicionalArmable,
        BigDecimal costoReferenciaUnitario,
        List<ComponenteDisponibilidadResponse> componentes) {

    public record ComponenteDisponibilidadResponse(
            Long productoHijoId,
            String sku,
            String descripcion,
            BigDecimal cantidadPorUnidad,
            BigDecimal disponibleLibre,
            BigDecimal reservado,
            BigDecimal costoPromedio,
            BigDecimal maximoArmablePorComponente) {
    }
}
