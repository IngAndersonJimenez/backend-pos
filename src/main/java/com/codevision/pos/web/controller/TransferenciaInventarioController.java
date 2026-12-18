package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.TransferenciaInventarioService;
import com.codevision.pos.domain.service.dto.inventario.RegistrarTransferenciaRequest;
import com.codevision.pos.domain.service.dto.inventario.TransferenciaResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/transferencias-inventario")
public class TransferenciaInventarioController {
    private final TransferenciaInventarioService service;
    private final AuthenticatedActor actor;
    public TransferenciaInventarioController(TransferenciaInventarioService service, AuthenticatedActor actor) { this.service = service; this.actor = actor; }

    @PostMapping
    public ResponseEntity<TransferenciaResponse> registrarBorrador(@RequestBody RegistrarTransferenciaRequest request,
                                                                    @AuthenticationPrincipal Jwt jwt) {
        TransferenciaResponse response = service.registrarBorrador(request, actor.userId(jwt));
        return ResponseEntity.created(java.net.URI.create("/api/v1/transferencias-inventario/" + response.id())).body(response);
    }

    @PostMapping("/{id}/despachar")
    public TransferenciaResponse despachar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.despachar(id, actor.userId(jwt));
    }

    @PostMapping("/{id}/recibir")
    public TransferenciaResponse recibir(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.recibir(id, actor.userId(jwt));
    }

    @PostMapping("/{id}/cancelar")
    public TransferenciaResponse cancelar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.cancelar(id, actor.userId(jwt));
    }

    @GetMapping("/{id}") public TransferenciaResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) { return service.consultar(id, actor.userId(jwt)); }
    @GetMapping public Page<TransferenciaResponse> listar(Pageable pageable, @AuthenticationPrincipal Jwt jwt) { return service.listar(pageable, actor.userId(jwt)); }
}
