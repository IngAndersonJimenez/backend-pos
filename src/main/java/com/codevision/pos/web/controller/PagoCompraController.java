package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.PagoCompraService;
import com.codevision.pos.domain.service.dto.pagocompra.PagoCompraResponse;
import com.codevision.pos.domain.service.dto.pagocompra.RegistrarPagoCompraRequest;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/pagos-compra")
public class PagoCompraController {
    private final PagoCompraService pagoService;
    private final AuthenticatedActor actor;

    public PagoCompraController(PagoCompraService pagoService, AuthenticatedActor actor) {
        this.pagoService = pagoService; this.actor = actor;
    }

    @PostMapping
    public ResponseEntity<PagoCompraResponse> registrar(@RequestBody RegistrarPagoCompraRequest request,
                                                        @AuthenticationPrincipal Jwt jwt) {
        PagoCompraResponse response = pagoService.registrar(request, actor.userId(jwt));
        return ResponseEntity.created(java.net.URI.create("/api/v1/pagos-compra/" + response.id())).body(response);
    }

    @GetMapping("/{id}")
    public PagoCompraResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return pagoService.consultar(id, actor.userId(jwt));
    }

    @GetMapping("/cuentas/{cuentaId}")
    public Page<PagoCompraResponse> listarPorCuenta(@PathVariable Long cuentaId, Pageable pageable,
                                                   @AuthenticationPrincipal Jwt jwt) {
        return pagoService.listarPorCuenta(cuentaId, pageable, actor.userId(jwt));
    }

    @PostMapping("/{id}/reversar")
    public PagoCompraResponse reversar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return pagoService.reversar(id, actor.userId(jwt));
    }
}
