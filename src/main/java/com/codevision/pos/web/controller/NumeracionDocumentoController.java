package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.NumeracionDocumentoService;
import com.codevision.pos.domain.service.dto.organizacion.NumeracionDocumentoRequest;
import com.codevision.pos.domain.service.dto.organizacion.NumeracionDocumentoResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/numeraciones")
public class NumeracionDocumentoController {
    private final NumeracionDocumentoService service;
    private final AuthenticatedActor actor;

    public NumeracionDocumentoController(NumeracionDocumentoService service, AuthenticatedActor actor) {
        this.service = service;
        this.actor = actor;
    }

    @GetMapping
    public Page<NumeracionDocumentoResponse> listar(@RequestParam(required = false) Long sucursalId,
                                                    @RequestParam(required = false) String tipoDocumento,
                                                    @RequestParam(required = false) Boolean activo,
                                                    @RequestParam(required = false) String q,
                                                    Pageable pageable,
                                                    @AuthenticationPrincipal Jwt jwt) {
        return service.listar(sucursalId, tipoDocumento, activo, q, pageable, actor.userId(jwt));
    }

    @GetMapping("/{id}")
    public NumeracionDocumentoResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.consultar(id, actor.userId(jwt));
    }

    @PostMapping
    public ResponseEntity<NumeracionDocumentoResponse> crear(@RequestBody NumeracionDocumentoRequest request,
                                                             @AuthenticationPrincipal Jwt jwt) {
        NumeracionDocumentoResponse created = service.crear(request, actor.userId(jwt));
        return ResponseEntity.created(URI.create("/api/v1/numeraciones/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public NumeracionDocumentoResponse actualizar(@PathVariable Long id,
                                                  @RequestBody NumeracionDocumentoRequest request,
                                                  @AuthenticationPrincipal Jwt jwt) {
        return service.actualizar(id, request, actor.userId(jwt));
    }

    @PatchMapping("/{id}/activo")
    public NumeracionDocumentoResponse cambiarEstado(@PathVariable Long id,
                                                     @RequestParam boolean activo,
                                                     @AuthenticationPrincipal Jwt jwt) {
        return service.cambiarEstado(id, activo, actor.userId(jwt));
    }
}
