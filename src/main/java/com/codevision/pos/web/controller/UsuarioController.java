package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.UsuarioService;
import com.codevision.pos.domain.service.dto.organizacion.UsuarioResumenResponse;
import com.codevision.pos.domain.service.dto.organizacion.UsuarioSincronizacionResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/usuarios")
public class UsuarioController {
    private final UsuarioService service;
    private final AuthenticatedActor actor;

    public UsuarioController(UsuarioService service, AuthenticatedActor actor) {
        this.service = service;
        this.actor = actor;
    }

    @GetMapping
    public List<UsuarioResumenResponse> listar(@AuthenticationPrincipal Jwt jwt) {
        return service.listarPorEmpresa(actor.userId(jwt));
    }

    @PatchMapping("/{id}/activo")
    public UsuarioResumenResponse cambiarEstado(@PathVariable Long id,
                                                @RequestParam boolean activo,
                                                @AuthenticationPrincipal Jwt jwt) {
        return service.cambiarEstado(id, activo, actor.userId(jwt));
    }

    @PostMapping("/actual/sincronizar")
    public ResponseEntity<UsuarioSincronizacionResponse> sincronizarActual(@AuthenticationPrincipal Jwt jwt,
                                                                           @RequestParam Long idEmpresa) {
        if (jwt == null) {
            throw new AccessDeniedException("Se requiere una identidad autenticada");
        }
        UsuarioSincronizacionResponse response = service.sincronizar(idEmpresa,
                jwt.getSubject(),
                jwt.getClaimAsString("given_name"), jwt.getClaimAsString("family_name"),
                jwt.getClaimAsString("email"));
        return ResponseEntity.status(response.creado() ? HttpStatus.CREATED : HttpStatus.OK).body(response);
    }
}
