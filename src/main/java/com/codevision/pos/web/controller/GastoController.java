package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.GastoService;
import com.codevision.pos.domain.service.dto.gastos.AnularGastoRequest;
import com.codevision.pos.domain.service.dto.gastos.GastoRequest;
import com.codevision.pos.domain.service.dto.gastos.GastoResponse;
import com.codevision.pos.domain.service.dto.gastos.GastoResumenResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/gastos")
public class GastoController {

    private final GastoService gastoService;
    private final AuthenticatedActor actor;

    public GastoController(GastoService gastoService, AuthenticatedActor actor) {
        this.gastoService = gastoService;
        this.actor = actor;
    }

    @GetMapping
    public Page<GastoResponse> listar(@RequestParam(required = false) Long sucursalId,
                                      @RequestParam(required = false) Long categoriaId,
                                      @RequestParam(required = false) Long medioPagoId,
                                      @RequestParam(required = false) String estado,
                                      @RequestParam(required = false) String q,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                      Pageable pageable,
                                      @AuthenticationPrincipal Jwt jwt) {
        return gastoService.listar(sucursalId, categoriaId, medioPagoId, estado, q, desde, hasta, pageable, actor.userId(jwt));
    }

    @GetMapping("/resumen")
    public GastoResumenResponse resumen(@RequestParam(required = false) Long sucursalId,
                                        @RequestParam(required = false) Long categoriaId,
                                        @RequestParam(required = false) Long medioPagoId,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                        @AuthenticationPrincipal Jwt jwt) {
        return gastoService.resumen(sucursalId, categoriaId, medioPagoId, q, desde, hasta, actor.userId(jwt));
    }

    @GetMapping("/{id}")
    public GastoResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return gastoService.buscarPorId(id, actor.userId(jwt));
    }

    @PostMapping
    public ResponseEntity<GastoResponse> crear(@RequestBody GastoRequest request, @AuthenticationPrincipal Jwt jwt) {
        GastoResponse creado = gastoService.crear(request, actor.userId(jwt));
        return ResponseEntity.created(URI.create("/api/v1/gastos/" + creado.id())).body(creado);
    }

    @PutMapping("/{id}")
    public GastoResponse actualizar(@PathVariable Long id,
                                    @RequestBody GastoRequest request,
                                    @AuthenticationPrincipal Jwt jwt) {
        return gastoService.actualizar(id, request, actor.userId(jwt));
    }

    @PostMapping("/{id}/anular")
    public GastoResponse anular(@PathVariable Long id,
                                @RequestBody AnularGastoRequest request,
                                @AuthenticationPrincipal Jwt jwt) {
        return gastoService.anular(id, request, actor.userId(jwt));
    }
}
