package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.PlanLimitsService;
import com.codevision.pos.domain.service.compra.OrdenCompraService;
import com.codevision.pos.domain.service.dto.compra.*;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ordenes-compra")
public class OrdenCompraController {

    private static final String MODULO = "Órdenes de compra";

    private final OrdenCompraService service;
    private final PlanLimitsService planLimitsService;
    private final AuthenticatedActor actor;

    public OrdenCompraController(OrdenCompraService service,
                                 PlanLimitsService planLimitsService,
                                 AuthenticatedActor actor) {
        this.service = service;
        this.planLimitsService = planLimitsService;
        this.actor = actor;
    }

    @GetMapping
    public Page<OrdenCompraResumenResponse> listar(
            @RequestParam(required = false) Long bodegaId,
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String q,
            Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        planLimitsService.validarPlanPosTotal(jwt, MODULO);
        return service.listar(bodegaId, proveedorId, estado, q, pageable, actor.userId(jwt));
    }

    @GetMapping("/{id}")
    public OrdenCompraResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        planLimitsService.validarPlanPosTotal(jwt, MODULO);
        return service.consultar(id, actor.userId(jwt));
    }

    @PostMapping
    public ResponseEntity<OrdenCompraResponse> crear(@RequestBody OrdenCompraRequest request,
                                                     @AuthenticationPrincipal Jwt jwt) {
        planLimitsService.validarPlanPosTotal(jwt, MODULO);
        OrdenCompraResponse resp = service.crear(request, actor.userId(jwt));
        return ResponseEntity.status(201).body(resp);
    }

    @PostMapping("/desde-sugerido")
    public ResponseEntity<CrearOrdenesSugeridoResponse> crearDesdeSugerido(
            @RequestBody CrearBorradoresSugeridoRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        planLimitsService.validarPlanPosTotal(jwt, MODULO);
        return ResponseEntity.status(201).body(service.crearDesdeSugerido(request, actor.userId(jwt)));
    }

    @PostMapping("/{id}/aprobar")
    public OrdenCompraResponse aprobar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        planLimitsService.validarPlanPosTotal(jwt, MODULO);
        return service.aprobar(id, actor.userId(jwt));
    }

    @PostMapping("/{id}/enviar")
    public OrdenCompraResponse marcarEnviada(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        planLimitsService.validarPlanPosTotal(jwt, MODULO);
        return service.marcarEnviada(id, actor.userId(jwt));
    }

    @PostMapping("/{id}/recepciones")
    public OrdenCompraResponse registrarRecepcion(@PathVariable Long id,
                                                  @RequestBody RegistrarRecepcionOrdenRequest request,
                                                  @AuthenticationPrincipal Jwt jwt) {
        planLimitsService.validarPlanPosTotal(jwt, MODULO);
        return service.registrarRecepcion(id, request, actor.userId(jwt));
    }

    @PostMapping("/{id}/cancelar")
    public OrdenCompraResponse cancelar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        planLimitsService.validarPlanPosTotal(jwt, MODULO);
        return service.cancelar(id, actor.userId(jwt));
    }

    @PostMapping("/{id}/generar-compra")
    public ResponseEntity<CompraResponse> generarBorradorCompra(@PathVariable Long id,
                                                                @AuthenticationPrincipal Jwt jwt) {
        planLimitsService.validarPlanPosTotal(jwt, MODULO);
        return ResponseEntity.status(201).body(service.generarBorradorCompra(id, actor.userId(jwt)));
    }
}
