package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.CuentaPorPagarService;
import com.codevision.pos.domain.service.dto.cuenta.CuentaPorPagarResponse;
import com.codevision.pos.domain.service.dto.cuenta.CuentaPorPagarResumenResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cuentas-por-pagar")
public class CuentaPorPagarController {
    private final CuentaPorPagarService cuentaService;
    private final AuthenticatedActor actor;

    public CuentaPorPagarController(CuentaPorPagarService cuentaService, AuthenticatedActor actor) {
        this.cuentaService = cuentaService; this.actor = actor;
    }

    @GetMapping
    public Page<CuentaPorPagarResponse> listar(@RequestParam(required = false) Long proveedorId,
                                               @RequestParam(required = false) String estado,
                                               @RequestParam(required = false) String q,
                                               Pageable pageable,
                                               @AuthenticationPrincipal Jwt jwt) {
        return cuentaService.listar(proveedorId, estado, q, pageable, actor.userId(jwt));
    }

    @GetMapping("/resumen")
    public CuentaPorPagarResumenResponse resumen(@AuthenticationPrincipal Jwt jwt) {
        return cuentaService.resumen(actor.userId(jwt));
    }

    @GetMapping("/{id}")
    public CuentaPorPagarResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return cuentaService.consultar(id, actor.userId(jwt));
    }

    @GetMapping("/empresas/{empresaId}")
    public Page<CuentaPorPagarResponse> listarPorEmpresa(@PathVariable Long empresaId, Pageable pageable,
                                                        @AuthenticationPrincipal Jwt jwt) {
        return cuentaService.listarPorEmpresa(empresaId, pageable, actor.userId(jwt));
    }

    @GetMapping("/proveedores/{proveedorId}")
    public Page<CuentaPorPagarResponse> listarPorProveedor(@PathVariable Long proveedorId, Pageable pageable,
                                                         @AuthenticationPrincipal Jwt jwt) {
        return cuentaService.listarPorProveedor(proveedorId, pageable, actor.userId(jwt));
    }
}
