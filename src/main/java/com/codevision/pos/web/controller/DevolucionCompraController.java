package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.DevolucionCompraService;
import com.codevision.pos.domain.service.dto.devolucion.DevolucionCompraResponse;
import com.codevision.pos.domain.service.dto.devolucion.ProcesarDevolucionCompraRequest;
import com.codevision.pos.domain.service.dto.devolucion.RegistrarDevolucionCompraRequest;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/devoluciones-compra")
public class DevolucionCompraController {
    private final DevolucionCompraService service;
    private final AuthenticatedActor actor;
    public DevolucionCompraController(DevolucionCompraService service, AuthenticatedActor actor) { this.service = service; this.actor = actor; }

    @PostMapping
    public ResponseEntity<DevolucionCompraResponse> registrarBorrador(@RequestBody RegistrarDevolucionCompraRequest request,
                                                                       @AuthenticationPrincipal Jwt jwt) {
        DevolucionCompraResponse response = service.registrarBorrador(request, actor.userId(jwt));
        return ResponseEntity.created(java.net.URI.create("/api/v1/devoluciones-compra/" + response.id())).body(response);
    }

    @PostMapping("/{id}/procesar")
    public DevolucionCompraResponse procesar(@PathVariable Long id,
                                             @RequestBody ProcesarDevolucionCompraRequest request,
                                             @AuthenticationPrincipal Jwt jwt) {
        return service.procesar(id, request, actor.userId(jwt));
    }

    @PostMapping("/{id}/anular")
    public DevolucionCompraResponse anular(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.anular(id, actor.userId(jwt));
    }

    @GetMapping("/{id}") public DevolucionCompraResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) { return service.consultar(id, actor.userId(jwt)); }
    @GetMapping public Page<DevolucionCompraResponse> listar(Pageable pageable, @AuthenticationPrincipal Jwt jwt) { return service.listar(pageable, actor.userId(jwt)); }
}
