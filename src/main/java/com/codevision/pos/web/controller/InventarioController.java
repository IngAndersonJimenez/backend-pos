package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.InventarioService;
import com.codevision.pos.domain.service.dto.inventario.AjusteInventarioRequest;
import com.codevision.pos.domain.service.dto.inventario.LoteInventarioResponse;
import com.codevision.pos.domain.service.dto.inventario.MovimientoResponse;
import com.codevision.pos.domain.service.dto.inventario.StockResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

@RestController
@RequestMapping("/api/v1/inventario")
public class InventarioController {
    private final InventarioService inventarioService;
    private final AuthenticatedActor actor;

    public InventarioController(InventarioService inventarioService, AuthenticatedActor actor) { this.inventarioService = inventarioService; this.actor = actor; }

    @GetMapping("/productos/{productoId}/bodegas/{bodegaId}")
    public StockResponse consultar(@PathVariable Long productoId, @PathVariable Long bodegaId, @AuthenticationPrincipal Jwt jwt) {
        return inventarioService.consultar(productoId, bodegaId, actor.userId(jwt));
    }

    @GetMapping("/bodegas/{bodegaId}")
    public Page<StockResponse> consultarBodega(@PathVariable Long bodegaId,
                                               @RequestParam(required = false) String q,
                                               @RequestParam(required = false) Boolean soloConStock,
                                               Pageable pageable,
                                               @AuthenticationPrincipal Jwt jwt) {
        return inventarioService.consultarBodega(bodegaId, q, soloConStock, pageable, actor.userId(jwt));
    }

    @GetMapping("/bodegas/{bodegaId}/lotes")
    public Page<LoteInventarioResponse> consultarLotesBodega(@PathVariable Long bodegaId,
                                                             @RequestParam(required = false) Long productoId,
                                                             @RequestParam(required = false) Integer diasVencimiento,
                                                             @RequestParam(defaultValue = "true") boolean soloDisponibles,
                                                             Pageable pageable,
                                                             @AuthenticationPrincipal Jwt jwt) {
        return inventarioService.consultarLotesBodega(bodegaId, productoId, diasVencimiento, soloDisponibles, pageable, actor.userId(jwt));
    }

    @GetMapping("/productos/{productoId}/bodegas/{bodegaId}/movimientos")
    public Page<MovimientoResponse> movimientos(@PathVariable Long productoId, @PathVariable Long bodegaId, Pageable pageable, @AuthenticationPrincipal Jwt jwt) {
        return inventarioService.consultarMovimientos(productoId, bodegaId, pageable, actor.userId(jwt));
    }

    @PostMapping("/ajustes")
    public ResponseEntity<StockResponse> ajustar(@RequestBody AjusteInventarioRequest request, @AuthenticationPrincipal Jwt jwt) {
        AjusteInventarioRequest authenticated = new AjusteInventarioRequest(request.productoId(), request.bodegaId(), request.cantidad(),
                request.entrada(), request.costoUnitario(), request.observacion(), actor.userId(jwt), request.numeroLote(),
                request.fechaFabricacion(), request.fechaVencimiento());
        return ResponseEntity.ok(inventarioService.ajustar(authenticated));
    }
}
