package com.codevision.pos.domain.service.dto.proveedor;

import java.math.BigDecimal;

public record AsociarProductoProveedorRequest(
        Long productoId,
        String codigoProductoProveedor,
        Long presentacionId,
        BigDecimal costoReferencia,
        Integer diasReposicion,
        boolean proveedorPreferido,
        boolean activo) {
}
