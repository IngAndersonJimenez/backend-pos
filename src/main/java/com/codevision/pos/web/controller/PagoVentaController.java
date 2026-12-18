package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.PagoVentaService;
import com.codevision.pos.domain.service.dto.pago.ConfirmarPagoVentaRequest;
import com.codevision.pos.domain.service.dto.pago.PagoVentaResponse;
import com.codevision.pos.domain.service.dto.pago.RegistrarPagoVentaRequest;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/pagos-venta")
public class PagoVentaController {
    private final PagoVentaService pagoVentaService;
    private final AuthenticatedActor actor;

    public PagoVentaController(PagoVentaService pagoVentaService, AuthenticatedActor actor) {
        this.pagoVentaService = pagoVentaService;
        this.actor = actor;
    }

    @PostMapping
    public ResponseEntity<PagoVentaResponse> registrar(@RequestBody RegistrarPagoVentaRequest request,
                                                       @AuthenticationPrincipal Jwt jwt) {
        PagoVentaResponse response = pagoVentaService.registrar(request, actor.userId(jwt));
        return ResponseEntity.created(java.net.URI.create("/api/v1/pagos-venta/" + response.id())).body(response);
    }

    @PostMapping("/{pagoId}/confirmar")
    public PagoVentaResponse confirmar(@PathVariable Long pagoId,
                                       @RequestBody(required = false) ConfirmarPagoVentaRequest request,
                                       @AuthenticationPrincipal Jwt jwt) {
        return pagoVentaService.confirmar(pagoId, request == null ? null : request.cajaSesionId(), actor.userId(jwt));
    }

    @PostMapping("/{pagoId}/rechazar")
    public PagoVentaResponse rechazar(@PathVariable Long pagoId, @AuthenticationPrincipal Jwt jwt) {
        return pagoVentaService.rechazar(pagoId, actor.userId(jwt));
    }

    @PostMapping("/{pagoId}/reversar")
    public PagoVentaResponse reversar(@PathVariable Long pagoId,
                                      @RequestBody(required = false) ConfirmarPagoVentaRequest request,
                                      @AuthenticationPrincipal Jwt jwt) {
        return pagoVentaService.reversar(pagoId, request == null ? null : request.cajaSesionId(), actor.userId(jwt));
    }

    @GetMapping("/{pagoId}")
    public PagoVentaResponse consultar(@PathVariable Long pagoId, @AuthenticationPrincipal Jwt jwt) {
        return pagoVentaService.consultar(pagoId, actor.userId(jwt));
    }

    @GetMapping("/ventas/{ventaId}")
    public Page<PagoVentaResponse> listarPorVenta(@PathVariable Long ventaId, Pageable pageable,
                                                  @AuthenticationPrincipal Jwt jwt) {
        return pagoVentaService.listarPorVenta(ventaId, pageable, actor.userId(jwt));
    }
}
