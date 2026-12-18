package com.codevision.pos.domain.service.dto.proveedor;

public record SugerirHomologacionLineaRequest(
        String numeroLinea,
        String codigoExterno,
        String codigoEstandar,
        String descripcionXml) {
}
