package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.DevolucionVentaService;
import com.codevision.pos.domain.service.dto.devolucion.DevolucionVentaResponse;
import com.codevision.pos.domain.service.dto.devolucion.ProcesarDevolucionVentaRequest;
import com.codevision.pos.domain.service.dto.devolucion.RegistrarDevolucionVentaRequest;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/devoluciones-venta")
public class DevolucionVentaController {
    private final DevolucionVentaService service;
    private final AuthenticatedActor actor;
    public DevolucionVentaController(DevolucionVentaService service, AuthenticatedActor actor) { this.service = service; this.actor = actor; }

    @PostMapping
    public ResponseEntity<DevolucionVentaResponse> registrarBorrador(@RequestBody RegistrarDevolucionVentaRequest request,
                                                                      @AuthenticationPrincipal Jwt jwt) {
        DevolucionVentaResponse response = service.registrarBorrador(request, actor.userId(jwt));
        return ResponseEntity.created(java.net.URI.create("/api/v1/devoluciones-venta/" + response.id())).body(response);
    }

    @PostMapping("/{id}/procesar")
    public DevolucionVentaResponse procesar(@PathVariable Long id,
                                            @RequestBody(required = false) ProcesarDevolucionVentaRequest request,
                                            @AuthenticationPrincipal Jwt jwt) {
        return service.procesar(id, request, actor.userId(jwt));
    }

    @PostMapping("/{id}/anular")
    public DevolucionVentaResponse anular(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.anular(id, actor.userId(jwt));
    }

    @GetMapping("/{id}") public DevolucionVentaResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) { return service.consultar(id, actor.userId(jwt)); }
    @GetMapping public Page<DevolucionVentaResponse> listar(Pageable pageable, @AuthenticationPrincipal Jwt jwt) { return service.listar(pageable, actor.userId(jwt)); }
}
