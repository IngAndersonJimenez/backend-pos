package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.PromocionService;
import com.codevision.pos.domain.service.dto.promocion.PromocionRequest;
import com.codevision.pos.domain.service.dto.promocion.PromocionResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/promociones")
public class PromocionController {
    private final PromocionService service;
    private final AuthenticatedActor actor;

    public PromocionController(PromocionService service, AuthenticatedActor actor) {
        this.service = service;
        this.actor = actor;
    }

    @PostMapping
    public ResponseEntity<PromocionResponse> registrarBorrador(@RequestBody PromocionRequest request,
                                                                @AuthenticationPrincipal Jwt jwt) {
        PromocionResponse response = service.registrarBorrador(request, actor.userId(jwt));
        return ResponseEntity.created(URI.create("/api/v1/promociones/" + response.id())).body(response);
    }

    @PutMapping("/{id}")
    public PromocionResponse actualizar(@PathVariable Long id,
                                        @RequestBody PromocionRequest request,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.actualizar(id, request, actor.userId(jwt));
    }

    @PostMapping("/{id}/activar")
    public PromocionResponse activar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.activar(id, actor.userId(jwt));
    }

    @PostMapping("/{id}/finalizar")
    public PromocionResponse finalizar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.finalizar(id, actor.userId(jwt));
    }

    @PostMapping("/{id}/cancelar")
    public PromocionResponse cancelar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.cancelar(id, actor.userId(jwt));
    }

    @GetMapping("/{id}")
    public PromocionResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.consultar(id, actor.userId(jwt));
    }

    @GetMapping
    public Page<PromocionResponse> listar(@RequestParam(required = false) Long empresaId,
                                          @RequestParam(required = false) String estado,
                                          @RequestParam(required = false) String q,
                                          Pageable pageable,
                                          @AuthenticationPrincipal Jwt jwt) {
        return service.listarPorEmpresa(empresaId, estado, q, pageable, actor.userId(jwt));
    }
}
