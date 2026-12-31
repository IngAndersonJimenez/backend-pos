package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;

public record SugeridoCompraItemResponse(
        Long productoId,
        String sku,
        String descripcion,
        Long bodegaId,
        String bodegaNombre,
        Long proveedorId,
        String proveedorNombre,
        Long presentacionId,
        String presentacionNombre,
        BigDecimal factorABase,
        BigDecimal stockDisponible,
        BigDecimal stockEnTransito,
        BigDecimal stockEfectivo,
        BigDecimal stockMinimo,
        BigDecimal stockMaximo,
        BigDecimal puntoReorden,
        BigDecimal cantidadSeguridadConfig,
        BigDecimal stockSeguridadEstadistico,
        BigDecimal stockSeguridadAplicado,
        Integer diasReposicion,
        Integer mesesObservados,
        BigDecimal demandaDiariaPromedio,
        BigDecimal demandaMensualProyectada,
        BigDecimal demandaHorizonte,
        BigDecimal diasStock,
        BigDecimal cantidadSugeridaBase,
        BigDecimal cantidadSugeridaPresentacion,
        BigDecimal costoReferenciaUnitario,
        BigDecimal costoTotalEstimado,
        BigDecimal mae,
        BigDecimal rmse,
        BigDecimal wape,
        String confianza,
        String prioridad,
        String origenCalculo
) {
}
