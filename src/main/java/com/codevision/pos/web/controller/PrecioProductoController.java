package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.PrecioProductoService;
import com.codevision.pos.domain.service.dto.producto.PrecioProductoRequest;
import com.codevision.pos.domain.service.dto.producto.PrecioProductoResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/productos/{productoId}/precios")
public class PrecioProductoController {
    private final PrecioProductoService service;
    private final AuthenticatedActor actor;

    public PrecioProductoController(PrecioProductoService service, AuthenticatedActor actor) { this.service = service; this.actor = actor; }

    @PostMapping
    public ResponseEntity<PrecioProductoResponse> registrar(@PathVariable Long productoId,
                                                              @RequestBody PrecioProductoRequest request,
                                                              @AuthenticationPrincipal Jwt jwt) {
        PrecioProductoResponse response = service.registrar(productoId, request, actor.userId(jwt));
        return ResponseEntity.created(java.net.URI.create("/api/v1/productos/" + productoId + "/precios"))
                .body(response);
    }

    @GetMapping("/vigente")
    public ResponseEntity<PrecioProductoResponse> vigente(
            @PathVariable Long productoId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fecha) {
        return service.precioVigente(productoId, fecha == null ? LocalDateTime.now() : fecha)
                .map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping
    public List<PrecioProductoResponse> historial(@PathVariable Long productoId) { return service.historial(productoId); }
}
