package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;

public record ImportacionFacturaLineaResponse(
        String numeroLinea,
        String codigoExterno,
        String codigoEstandar,
        String descripcionXml,
        BigDecimal cantidad,
        BigDecimal costoUnitario,
        BigDecimal descuento,
        BigDecimal impuesto,
        BigDecimal porcentajeImpuesto,
        BigDecimal totalLinea,
        Long productoIdSugerido,
        String skuSugerido,
        String descripcionSugerida,
        Long presentacionIdSugerida,
        String metodoEmparejamiento) {
}
