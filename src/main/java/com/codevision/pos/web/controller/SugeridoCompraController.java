package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.PlanLimitsService;
import com.codevision.pos.domain.service.compra.SugeridoCompraService;
import com.codevision.pos.domain.service.dto.compra.CrearBorradoresSugeridoRequest;
import com.codevision.pos.domain.service.dto.compra.CrearBorradoresSugeridoResponse;
import com.codevision.pos.domain.service.dto.compra.SugeridoCompraResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/compras/sugerido")
public class SugeridoCompraController {

    private static final String MODULO = "Sugerido de compras";

    private final SugeridoCompraService service;
    private final PlanLimitsService planLimitsService;
    private final AuthenticatedActor actor;

    public SugeridoCompraController(SugeridoCompraService service,
                                    PlanLimitsService planLimitsService,
                                    AuthenticatedActor actor) {
        this.service = service;
        this.planLimitsService = planLimitsService;
        this.actor = actor;
    }

    @GetMapping
    public SugeridoCompraResponse calcular(
            @RequestParam Long bodegaId,
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false) Integer mesesHistorial,
            @RequestParam(required = false) Integer diasCobertura,
            @RequestParam(required = false) BigDecimal nivelServicioZ,
            @RequestParam(required = false, defaultValue = "true") Boolean usarZPorAbc,
            @RequestParam(required = false) String tipoSugerido,
            @RequestParam(required = false) String claseAbc,
            @RequestParam(required = false, defaultValue = "false") Boolean soloReponer,
            @RequestParam(required = false) String prioridad,
            @RequestParam(required = false) String q,
            @AuthenticationPrincipal Jwt jwt) {
        planLimitsService.validarPlanPosTotal(jwt, MODULO);
        return service.calcular(
                bodegaId,
                proveedorId,
                mesesHistorial,
                diasCobertura,
                nivelServicioZ,
                usarZPorAbc,
                tipoSugerido,
                claseAbc,
                soloReponer,
                prioridad,
                q,
                actor.userId(jwt)
        );
    }

    @PostMapping("/borradores")
    public ResponseEntity<CrearBorradoresSugeridoResponse> crearBorradores(
            @RequestBody CrearBorradoresSugeridoRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        planLimitsService.validarPlanPosTotal(jwt, MODULO);
        return ResponseEntity.status(201).body(service.crearBorradores(request, actor.userId(jwt)));
    }
}
