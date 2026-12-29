package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.PlanLimitsService;
import com.codevision.pos.domain.service.SucursalService;
import com.codevision.pos.domain.service.dto.organizacion.SucursalDisponibleResponse;
import com.codevision.pos.domain.service.dto.organizacion.SucursalRequest;
import com.codevision.pos.domain.service.dto.organizacion.SucursalResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sucursales")
public class SucursalController {
    private final SucursalService service;
    private final PlanLimitsService planLimits;

    public SucursalController(SucursalService service, PlanLimitsService planLimits) {
        this.service = service;
        this.planLimits = planLimits;
    }

    @GetMapping("/disponibles")
    public Page<SucursalDisponibleResponse> listarDisponibles(Pageable pageable,
                                                               @RequestParam(required = false) String q,
                                                               @RequestParam Long empresaId) {
        return service.listarDisponibles(pageable, q, empresaId);
    }

    @PostMapping
    public ResponseEntity<SucursalResponse> crear(@RequestBody SucursalRequest request,
                                                   @RequestParam Long empresaId,
                                                   @AuthenticationPrincipal Jwt jwt) {
        planLimits.validarCreacionSucursal(jwt, empresaId);
        SucursalResponse response = service.crear(request, empresaId);
        return ResponseEntity.created(java.net.URI.create("/api/v1/sucursales/" + response.id())).body(response);
    }

    @GetMapping
    public Page<SucursalResponse> listar(Pageable pageable, @RequestParam(required = false) String q,
                                         @RequestParam Long empresaId) {
        return service.listar(pageable, q, empresaId);
    }

    @GetMapping("/{id}")
    public SucursalResponse consultar(@PathVariable Long id) {
        return service.consultar(id);
    }

    @GetMapping("/{id}/empresa/{empresaId}")
    public SucursalResponse consultarPorEmpresa(@PathVariable Long id, @PathVariable Long empresaId) {
        return service.consultar(id, empresaId);
    }

    @PutMapping("/{id}")
    public SucursalResponse actualizar(@PathVariable Long id, @RequestParam Long empresaId,
                                       @RequestBody SucursalRequest request) {
        return service.actualizar(id, empresaId, request);
    }

    @PatchMapping("/{id}/activo")
    public SucursalResponse cambiarEstado(@PathVariable Long id, @RequestParam Long empresaId,
                                          @RequestParam boolean activo) {
        return service.cambiarEstado(id, empresaId, activo);
    }
}
