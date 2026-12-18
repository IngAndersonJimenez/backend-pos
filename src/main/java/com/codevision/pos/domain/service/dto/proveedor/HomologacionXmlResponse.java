package com.codevision.pos.domain.service.dto.proveedor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record HomologacionXmlResponse(
        Long idAlias,
        Long proveedorId,
        Long productoId,
        String skuProducto,
        String descripcionProducto,
        Long presentacionId,
        String codigoExterno,
        String descripcionXml,
        BigDecimal ultimoCosto,
        int vecesUsado,
        LocalDateTime actualizadoEn) {
}
