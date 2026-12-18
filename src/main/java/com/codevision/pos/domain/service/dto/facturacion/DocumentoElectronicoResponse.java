package com.codevision.pos.domain.service.dto.facturacion;

import java.time.LocalDateTime;

public record DocumentoElectronicoResponse(
        Long id,
        Long facturaVentaId,
        String consecutivoVenta,
        String nombreCliente,
        String documentoCliente,
        String correoDestino,
        String tipoDocumentoElectronico,
        String proveedor,
        String prefijo,
        String numeroInterno,
        String numeroDocumentoExterno,
        String tascode,
        String cufe,
        String estado,
        Integer codigoRespuesta,
        String mensajeRespuesta,
        String urlPdf,
        String urlXml,
        int intentos,
        LocalDateTime ultimoEnvioEn,
        LocalDateTime aceptadoEn,
        LocalDateTime creadoEn) {
}
