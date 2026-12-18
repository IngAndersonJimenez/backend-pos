package com.codevision.pos.domain.service.dto.proveedor;

import java.math.BigDecimal;

public record HomologacionXmlItemRequest(
        Long productoId,
        Long presentacionId,
        String codigoExterno,
        String descripcionXml,
        BigDecimal ultimoCosto) {
}
