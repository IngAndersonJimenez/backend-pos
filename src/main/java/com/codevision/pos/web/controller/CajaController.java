package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.CajaService;
import com.codevision.pos.domain.service.PlanLimitsService;
import com.codevision.pos.domain.service.dto.caja.*;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cajas")
public class CajaController {
    private final CajaService cajaService;
    private final AuthenticatedActor actor;
    private final PlanLimitsService planLimits;

    public CajaController(CajaService cajaService, AuthenticatedActor actor, PlanLimitsService planLimits) {
        this.cajaService = cajaService;
        this.actor = actor;
        this.planLimits = planLimits;
    }

    @PostMapping
    public ResponseEntity<CajaResponse> crear(@RequestBody CajaRequest request,
                                               @RequestParam Long empresaId,
                                               @AuthenticationPrincipal Jwt jwt) {
        planLimits.validarCreacionCaja(jwt, empresaId);
        CajaResponse response = cajaService.crearCaja(request, empresaId);
        return ResponseEntity.created(java.net.URI.create("/api/v1/cajas/" + response.id())).body(response);
    }

    @GetMapping
    public Page<CajaResponse> listar(Pageable pageable, @RequestParam(required = false) String q,
                                     @RequestParam Long empresaId) {
        return cajaService.listarCajas(pageable, q, empresaId);
    }

    @GetMapping("/{cajaId}")
    public CajaResponse consultar(@PathVariable Long cajaId) {
        return cajaService.consultarCaja(cajaId);
    }

    @PutMapping("/{cajaId}")
    public CajaResponse actualizar(@PathVariable Long cajaId, @RequestParam Long empresaId,
                                   @RequestBody CajaRequest request) {
        return cajaService.actualizarCaja(cajaId, empresaId, request);
    }

    @PatchMapping("/{cajaId}/activo")
    public CajaResponse cambiarEstado(@PathVariable Long cajaId, @RequestParam Long empresaId,
                                      @RequestParam boolean activo) {
        return cajaService.cambiarEstadoCaja(cajaId, empresaId, activo);
    }

    @PostMapping("/sesiones")
    public ResponseEntity<CajaSesionResponse> abrir(@RequestBody AperturaCajaRequest request,
                                                     @RequestParam(required = false) Long usuarioId,
                                                     @AuthenticationPrincipal Jwt jwt) {
        CajaSesionResponse response = cajaService.abrirSesion(request, actor.userId(jwt));
        return ResponseEntity.created(java.net.URI.create("/api/v1/cajas/sesiones/" + response.id())).body(response);
    }

    @GetMapping("/sesiones/abierta")
    public CajaSesionResponse consultarSesionAbiertaActual(@AuthenticationPrincipal Jwt jwt) {
        return cajaService.consultarSesionAbiertaActual(actor.userId(jwt));
    }

    @GetMapping("/{cajaId}/sesiones/abierta")
    public CajaSesionResponse consultarSesionAbierta(@PathVariable Long cajaId,
                                                     @RequestParam(required = false) Long usuarioId,
                                                     @AuthenticationPrincipal Jwt jwt) {
        return cajaService.consultarSesionAbiertaCaja(cajaId, actor.userId(jwt));
    }

    @PostMapping("/sesiones/{sesionId}/cierre")
    public CajaSesionResponse cerrar(@PathVariable Long sesionId, @RequestBody CierreCajaRequest request,
                                     @RequestParam(required = false) Long usuarioId,
                                     @AuthenticationPrincipal Jwt jwt) {
        return cajaService.cerrarSesion(sesionId, request, actor.userId(jwt));
    }

    @PostMapping("/sesiones/{sesionId}/movimientos")
    public ResponseEntity<MovimientoCajaResponse> movimiento(@PathVariable Long sesionId,
                                                             @RequestBody MovimientoCajaRequest request,
                                                             @RequestParam(required = false) Long usuarioId,
                                                             @AuthenticationPrincipal Jwt jwt) {
        MovimientoCajaResponse response = cajaService.registrarMovimiento(sesionId, request, actor.userId(jwt));
        return ResponseEntity.created(java.net.URI.create("/api/v1/cajas/sesiones/" + sesionId
                + "/movimientos/" + response.id())).body(response);
    }

    @GetMapping("/{cajaId}/sesiones")
    public Page<CajaSesionResponse> sesiones(@PathVariable Long cajaId, Pageable pageable,
                                             @RequestParam(required = false) Long usuarioId,
                                             @AuthenticationPrincipal Jwt jwt) {
        return cajaService.listarSesiones(cajaId, pageable, actor.userId(jwt));
    }

    @GetMapping("/sesiones/{sesionId}")
    public CajaSesionResponse consultarSesion(@PathVariable Long sesionId,
                                              @RequestParam(required = false) Long usuarioId,
                                              @AuthenticationPrincipal Jwt jwt) {
        return cajaService.consultarSesion(sesionId, actor.userId(jwt));
    }

    @GetMapping("/sesiones/{sesionId}/movimientos")
    public Page<MovimientoCajaResponse> movimientos(@PathVariable Long sesionId, Pageable pageable,
                                                    @RequestParam(required = false) Long usuarioId,
                                                    @AuthenticationPrincipal Jwt jwt) {
        return cajaService.listarMovimientos(sesionId, pageable, actor.userId(jwt));
    }

    @GetMapping("/sesiones/{sesionId}/resumen")
    public ResumenSesionCajaResponse resumenSesion(@PathVariable Long sesionId,
                                                   @AuthenticationPrincipal Jwt jwt) {
        return cajaService.resumirSesion(sesionId, actor.userId(jwt));
    }
}
