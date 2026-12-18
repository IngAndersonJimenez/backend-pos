package com.codevision.pos.domain.service.facturacion.lafactura;

import com.codevision.pos.domain.service.facturacion.ProveedorFacturacionElectronica;
import com.codevision.pos.domain.service.facturacion.lafactura.LaFacturaPayloads.LaFacturaRequest;
import com.codevision.pos.domain.service.facturacion.lafactura.LaFacturaPayloads.LaFacturaVerifyRequest;
import com.codevision.pos.domain.service.facturacion.lafactura.LaFacturaPayloads.LaFacturaVerifyStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Slf4j
@Component
public class LaFacturaClient implements ProveedorFacturacionElectronica {
    public static final String PROVEEDOR = "LAFACTURA";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public LaFacturaClient(RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public String codigoProveedor() {
        return PROVEEDOR;
    }

    @Override
    public ResultadoEnvioProveedor emitirFactura(LaFacturaRequest request, CredencialesProveedor credenciales) {
        String payloadJson = serializeSafe(request);
        try {
            String rawBody = restClient.post()
                    .uri(credenciales.urlApi())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", basicAuth(credenciales.usuario(), credenciales.clave()))
                    .body(payloadJson)
                    .retrieve()
                    .body(String.class);

            return parsearRespuestaEmision(payloadJson, rawBody);
        } catch (RestClientResponseException httpEx) {
            String errorBody = httpEx.getResponseBodyAsString();
            log.warn("LaFactura respondió HTTP {} al emitir factura: {}", httpEx.getStatusCode().value(),
                    truncate(errorBody, 300));
            return new ResultadoEnvioProveedor(
                    false,
                    httpEx.getStatusCode().is5xxServerError(),
                    httpEx.getStatusCode().value(),
                    truncate("Error HTTP " + httpEx.getStatusCode().value() + " de LaFactura", 500),
                    null, null, null, null, null,
                    payloadJson,
                    asValidJsonOrNull(errorBody));
        } catch (Exception ex) {
            log.error("Error de comunicación con LaFactura.co al emitir factura: {}", ex.getMessage());
            return new ResultadoEnvioProveedor(
                    false,
                    true,
                    null,
                    truncate("No fue posible conectar con LaFactura.co: " + ex.getMessage(), 500),
                    null, null, null, null, null,
                    payloadJson,
                    null);
        }
    }

    @Override
    public ResultadoEstadoProveedor verificarEstado(String tascode, CredencialesProveedor credenciales) {
        LaFacturaVerifyRequest request = new LaFacturaVerifyRequest(new LaFacturaVerifyStatus(tascode), "Verify");
        String payloadJson = serializeSafe(request);
        try {
            String rawBody = restClient.post()
                    .uri(credenciales.urlApi())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", basicAuth(credenciales.usuario(), credenciales.clave()))
                    .body(payloadJson)
                    .retrieve()
                    .body(String.class);

            return parsearRespuestaVerificacion(rawBody);
        } catch (RestClientResponseException httpEx) {
            String errorBody = httpEx.getResponseBodyAsString();
            return new ResultadoEstadoProveedor(
                    false,
                    httpEx.getStatusCode().is4xxClientError(),
                    httpEx.getStatusCode().is5xxServerError(),
                    httpEx.getStatusCode().value(),
                    truncate("Error HTTP " + httpEx.getStatusCode().value() + " consultando estado en LaFactura", 500),
                    null, null, null, null,
                    asValidJsonOrNull(errorBody));
        } catch (Exception ex) {
            log.error("Error de comunicación con LaFactura.co al verificar estado {}: {}", tascode, ex.getMessage());
            return new ResultadoEstadoProveedor(
                    false,
                    false,
                    true,
                    null,
                    truncate("Error de conexión verificando estado: " + ex.getMessage(), 500),
                    null, null, null, null,
                    null);
        }
    }

    private ResultadoEnvioProveedor parsearRespuestaEmision(String payloadJson, String rawBody) {
        if (rawBody == null || rawBody.isBlank()) {
            return new ResultadoEnvioProveedor(false, true, null, "Respuesta vacía de LaFactura.co",
                    null, null, null, null, null, payloadJson, null);
        }
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            JsonNode result = root.path("invoiceResult");
            JsonNode status = result.path("status");
            JsonNode document = result.path("document");

            Integer code = status.has("code") && status.get("code").isInt() ? status.get("code").asInt() : null;
            String text = textOrNull(status, "text");
            String tascode = textOrNull(document, "tascode");
            String cufe = firstNonNull(textOrNull(document, "CUFE"), textOrNull(document, "cufe"));
            String docNumber = textOrNull(document, "document");
            String urlPdf = firstNonNull(textOrNull(document, "pdf"), textOrNull(document, "urlPdf"));
            String urlXml = firstNonNull(textOrNull(document, "xml"), textOrNull(document, "urlXml"));

            boolean ok = Integer.valueOf(200).equals(code);
            return new ResultadoEnvioProveedor(
                    ok,
                    false,
                    code,
                    truncate(text != null ? text : (ok ? "Factura emitida correctamente" : "Rechazada por LaFactura.co"), 500),
                    tascode,
                    cufe,
                    docNumber,
                    urlPdf,
                    urlXml,
                    payloadJson,
                    rawBody);
        } catch (Exception ex) {
            return new ResultadoEnvioProveedor(false, false, null,
                    truncate("No se pudo interpretar la respuesta de LaFactura.co: " + ex.getMessage(), 500),
                    null, null, null, null, null, payloadJson, asValidJsonOrNull(rawBody));
        }
    }

    private ResultadoEstadoProveedor parsearRespuestaVerificacion(String rawBody) {
        if (rawBody == null || rawBody.isBlank()) {
            return new ResultadoEstadoProveedor(false, false, true, null, "Respuesta vacía de LaFactura.co",
                    null, null, null, null, null);
        }
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            JsonNode result = root.path("invoiceResult");
            JsonNode status = result.path("status");
            JsonNode document = result.path("document");

            Integer code = status.has("code") && status.get("code").isInt() ? status.get("code").asInt() : null;
            String text = textOrNull(status, "text");
            String cufe = firstNonNull(textOrNull(document, "CUFE"), textOrNull(document, "cufe"));
            String docNumber = textOrNull(document, "document");
            String urlPdf = firstNonNull(textOrNull(document, "pdf"), textOrNull(document, "urlPdf"));
            String urlXml = firstNonNull(textOrNull(document, "xml"), textOrNull(document, "urlXml"));

            boolean accepted = Integer.valueOf(200).equals(code);
            boolean rejected = code != null && code != 200;
            return new ResultadoEstadoProveedor(
                    accepted,
                    rejected,
                    false,
                    code,
                    truncate(text != null ? text : "Estado consultado en LaFactura.co", 500),
                    cufe,
                    docNumber,
                    urlPdf,
                    urlXml,
                    rawBody);
        } catch (Exception ex) {
            return new ResultadoEstadoProveedor(false, false, false, null,
                    truncate("No se pudo interpretar respuesta de verificación: " + ex.getMessage(), 500),
                    null, null, null, null, asValidJsonOrNull(rawBody));
        }
    }

    private String basicAuth(String user, String password) {
        String pair = (user == null ? "" : user) + ":" + (password == null ? "" : password);
        return "Basic " + Base64.getEncoder().encodeToString(pair.getBytes(StandardCharsets.UTF_8));
    }

    private String serializeSafe(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("No fue posible serializar el payload para LaFactura.co", ex);
        }
    }

    private String asValidJsonOrNull(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            objectMapper.readTree(raw);
            return raw;
        } catch (Exception ignored) {
            return null;
        }
    }

    private String textOrNull(JsonNode node, String field) {
        if (node == null || !node.has(field) || node.get(field).isNull()) return null;
        String value = node.get(field).asString();
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String firstNonNull(String a, String b) {
        return a != null ? a : b;
    }

    private String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }
}
