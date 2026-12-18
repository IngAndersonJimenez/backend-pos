package com.codevision.pos.domain.service.facturacion;

import com.codevision.pos.domain.service.facturacion.lafactura.LaFacturaPayloads.LaFacturaRequest;

public interface ProveedorFacturacionElectronica {

    String codigoProveedor();

    ResultadoEnvioProveedor emitirFactura(LaFacturaRequest request, CredencialesProveedor credenciales);

    ResultadoEstadoProveedor verificarEstado(String tascode, CredencialesProveedor credenciales);

    record CredencialesProveedor(String urlApi, String usuario, String clave) { }

    record ResultadoEnvioProveedor(
            boolean aceptada,
            boolean errorConexion,
            Integer codigoRespuesta,
            String mensajeRespuesta,
            String tascode,
            String cufe,
            String numeroDocumentoExterno,
            String urlPdf,
            String urlXml,
            String payloadEnviadoJson,
            String respuestaCrudaJson) { }

    record ResultadoEstadoProveedor(
            boolean aceptada,
            boolean rechazada,
            boolean errorConexion,
            Integer codigoRespuesta,
            String mensajeRespuesta,
            String cufe,
            String numeroDocumentoExterno,
            String urlPdf,
            String urlXml,
            String respuestaCrudaJson) { }
}
