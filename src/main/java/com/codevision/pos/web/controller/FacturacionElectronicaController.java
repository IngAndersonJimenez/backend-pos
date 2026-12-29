package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.FacturacionElectronicaService;
import com.codevision.pos.domain.service.PlanLimitsService;
import com.codevision.pos.domain.service.dto.facturacion.ConfiguracionFacturacionRequest;
import com.codevision.pos.domain.service.dto.facturacion.ConfiguracionFacturacionResponse;
import com.codevision.pos.domain.service.dto.facturacion.DocumentoElectronicoResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/facturacion-electronica")
public class FacturacionElectronicaController {
    private static final String DEMO_BLOCK_MESSAGE =
            "Por tener acceso a una demo no es posible acceder a la configuración de facturación electrónica. Estará disponible al adquirir el plan.";

    private final FacturacionElectronicaService service;
    private final AuthenticatedActor actor;
    private final PlanLimitsService planLimits;

    public FacturacionElectronicaController(FacturacionElectronicaService service,
                                            AuthenticatedActor actor,
                                            PlanLimitsService planLimits) {
        this.service = service;
        this.actor = actor;
        this.planLimits = planLimits;
    }

    @GetMapping("/configuracion")
    public ConfiguracionFacturacionResponse consultarConfiguracion(@AuthenticationPrincipal Jwt jwt) {
        var estadoPlan = planLimits.consultarEstadoFacturacionPlanOpcional(jwt, null).orElse(null);
        Long limitePlan = estadoPlan != null ? estadoPlan.limiteDocumentosFE() : null;
        boolean bloqueadoPorDemo = estadoPlan != null && estadoPlan.esPlanDemo();
        return service.consultarConfiguracion(actor.userId(jwt), limitePlan, bloqueadoPorDemo);
    }

    @PutMapping("/configuracion")
    public ConfiguracionFacturacionResponse guardarConfiguracion(
            @RequestBody ConfiguracionFacturacionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        var estadoPlan = planLimits.consultarEstadoFacturacionPlan(jwt, null);
        if (estadoPlan.esPlanDemo()) {
            throw new AccessDeniedException(DEMO_BLOCK_MESSAGE);
        }
        return service.guardarConfiguracion(request, actor.userId(jwt));
    }

    @PostMapping("/ventas/{ventaId}/emitir")
    public DocumentoElectronicoResponse emitirParaVenta(
            @PathVariable Long ventaId,
            @AuthenticationPrincipal Jwt jwt) {
        var estadoPlan = planLimits.consultarEstadoFacturacionPlan(jwt, null);
        if (estadoPlan.esPlanDemo()) {
            throw new AccessDeniedException(DEMO_BLOCK_MESSAGE);
        }
        return service.emitirParaVenta(ventaId, actor.userId(jwt), estadoPlan.limiteDocumentosFE());
    }

    @GetMapping("/ventas/{ventaId}")
    public DocumentoElectronicoResponse consultarPorVenta(
            @PathVariable Long ventaId,
            @AuthenticationPrincipal Jwt jwt) {
        return service.consultarPorVenta(ventaId, actor.userId(jwt));
    }

    @GetMapping("/documentos")
    public Page<DocumentoElectronicoResponse> listarDocumentos(
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String q,
            Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        return service.listarDocumentos(estado, q, pageable, actor.userId(jwt));
    }

    @PostMapping("/documentos/{id}/verificar")
    public DocumentoElectronicoResponse verificarEstado(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        return service.verificarEstado(id, actor.userId(jwt));
    }
}
