package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.FacturacionElectronicaService;
import com.codevision.pos.domain.service.dto.facturacion.ConfiguracionFacturacionRequest;
import com.codevision.pos.domain.service.dto.facturacion.ConfiguracionFacturacionResponse;
import com.codevision.pos.domain.service.dto.facturacion.DocumentoElectronicoResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/facturacion-electronica")
public class FacturacionElectronicaController {
    private final FacturacionElectronicaService service;
    private final AuthenticatedActor actor;

    public FacturacionElectronicaController(FacturacionElectronicaService service, AuthenticatedActor actor) {
        this.service = service;
        this.actor = actor;
    }

    @GetMapping("/configuracion")
    public ConfiguracionFacturacionResponse consultarConfiguracion(@AuthenticationPrincipal Jwt jwt) {
        return service.consultarConfiguracion(actor.userId(jwt));
    }

    @PutMapping("/configuracion")
    public ConfiguracionFacturacionResponse guardarConfiguracion(
            @RequestBody ConfiguracionFacturacionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return service.guardarConfiguracion(request, actor.userId(jwt));
    }

    @PostMapping("/ventas/{ventaId}/emitir")
    public DocumentoElectronicoResponse emitirParaVenta(
            @PathVariable Long ventaId,
            @AuthenticationPrincipal Jwt jwt) {
        return service.emitirParaVenta(ventaId, actor.userId(jwt));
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
