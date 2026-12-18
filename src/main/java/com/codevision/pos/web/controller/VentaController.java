package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.VentaService;
import com.codevision.pos.domain.service.dto.venta.*;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/ventas")
public class VentaController {
    private final VentaService ventaService;
    private final AuthenticatedActor actor;

    public VentaController(VentaService ventaService, AuthenticatedActor actor) {
        this.ventaService = ventaService;
        this.actor = actor;
    }

    @PostMapping("/cotizar")
    public CotizacionVentaResponse cotizar(@RequestBody CotizarVentaRequest request,
                                           @AuthenticationPrincipal Jwt jwt) {
        return ventaService.cotizarVenta(request, actor.userId(jwt));
    }

    @PostMapping("/checkout")
    public ResponseEntity<VentaResponse> registrar(
            @RequestBody RegistrarVentaRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @AuthenticationPrincipal Jwt jwt) {
        String idempotencyKey = (idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank())
                ? idempotencyKeyHeader
                : request.idempotencyKey();
        RegistrarVentaRequest authenticated = new RegistrarVentaRequest(
                request.empresaId(), request.sucursalId(), request.bodegaId(),
                request.clienteId(), request.consecutivo(), request.tipoDocumento(), request.numeroDocumentoCliente(),
                request.nombreClienteSnapshot(), actor.userId(jwt), request.cajaSesionId(),
                request.lineas(), request.pagos(), idempotencyKey);
        VentaResponse response = ventaService.registrarVenta(authenticated);
        return ResponseEntity.created(java.net.URI.create("/api/v1/ventas/" + response.id())).body(response);
    }

    @GetMapping
    public Page<VentaResumenResponse> listar(
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta,
            Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        return ventaService.listar(sucursalId, estado, q, desde, hasta, pageable, actor.userId(jwt));
    }

    @GetMapping("/{id}")
    public VentaResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return ventaService.consultar(id, actor.userId(jwt));
    }

    @PostMapping("/{id}/anular")
    public VentaResponse anular(@PathVariable Long id,
                                @RequestBody(required = false) AnularVentaRequest request,
                                @AuthenticationPrincipal Jwt jwt) {
        String motivo = request == null ? null : request.motivo();
        return ventaService.anularVenta(id, motivo, actor.userId(jwt));
    }
}
