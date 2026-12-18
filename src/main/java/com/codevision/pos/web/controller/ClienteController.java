package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.ClienteService;
import com.codevision.pos.domain.service.dto.cliente.ClienteRequest;
import com.codevision.pos.domain.service.dto.cliente.ClienteResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/clientes")
public class ClienteController {
    private final ClienteService clienteService;
    private final AuthenticatedActor actor;

    public ClienteController(ClienteService clienteService, AuthenticatedActor actor) {
        this.clienteService = clienteService; this.actor = actor;
    }

    @PostMapping
    public ResponseEntity<ClienteResponse> crear(@RequestBody ClienteRequest request, @AuthenticationPrincipal Jwt jwt) {
        ClienteResponse response = clienteService.crear(request, actor.userId(jwt));
        return ResponseEntity.created(java.net.URI.create("/api/v1/clientes/" + response.id())).body(response);
    }

    @PutMapping("/{id}")
    public ClienteResponse actualizar(@PathVariable Long id, @RequestBody ClienteRequest request,
                                      @AuthenticationPrincipal Jwt jwt) {
        return clienteService.actualizar(id, request, actor.userId(jwt));
    }

    @GetMapping("/{id}")
    public ClienteResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return clienteService.consultar(id, actor.userId(jwt));
    }

    @GetMapping
    public Page<ClienteResponse> listar(@RequestParam Long empresaId,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(required = false) Boolean activo,
                                        Pageable pageable,
                                        @AuthenticationPrincipal Jwt jwt) {
        return clienteService.listar(empresaId, q, activo, pageable, actor.userId(jwt));
    }

    @PatchMapping("/{id}/activo")
    public ClienteResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo,
                                         @AuthenticationPrincipal Jwt jwt) {
        return clienteService.cambiarEstado(id, activo, actor.userId(jwt));
    }
}
