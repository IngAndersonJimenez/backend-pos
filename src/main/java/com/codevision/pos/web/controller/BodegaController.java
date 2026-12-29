package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.BodegaService;
import com.codevision.pos.domain.service.PlanLimitsService;
import com.codevision.pos.domain.service.dto.organizacion.BodegaRequest;
import com.codevision.pos.domain.service.dto.organizacion.BodegaResponse;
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

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/bodegas")
public class BodegaController {
    private final BodegaService service;
    private final PlanLimitsService planLimits;

    public BodegaController(BodegaService service, PlanLimitsService planLimits) {
        this.service = service;
        this.planLimits = planLimits;
    }

    @PostMapping
    public ResponseEntity<BodegaResponse> crear(@RequestBody BodegaRequest request,
                                                @AuthenticationPrincipal Jwt jwt) {
        planLimits.validarCreacionBodega(jwt, request != null ? request.sucursalId() : null);
        BodegaResponse response = service.crear(request);
        return ResponseEntity.created(URI.create("/api/v1/bodegas/" + response.id())).body(response);
    }

    @GetMapping("/{id}")
    public BodegaResponse consultar(@PathVariable Long id) {
        return service.consultar(id);
    }

    @GetMapping
    public List<BodegaResponse> listarPorSucursal(@RequestParam Long sucursalId) {
        return service.listarPorSucursal(sucursalId);
    }

    @PutMapping("/{id}")
    public BodegaResponse actualizar(@PathVariable Long id, @RequestBody BodegaRequest request) {
        return service.actualizar(id, request);
    }

    @PatchMapping("/{id}/activo")
    public BodegaResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) {
        return service.cambiarEstado(id, activo);
    }
}
