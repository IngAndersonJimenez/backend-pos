package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.InventarioService;
import com.codevision.pos.domain.service.ProductoCompuestoService;
import com.codevision.pos.domain.service.dto.inventario.AjusteInventarioRequest;
import com.codevision.pos.domain.service.dto.inventario.DisponibilidadCompuestoResponse;
import com.codevision.pos.domain.service.dto.inventario.EnsambleCompuestoResponse;
import com.codevision.pos.domain.service.dto.inventario.LoteInventarioResponse;
import com.codevision.pos.domain.service.dto.inventario.MovimientoResponse;
import com.codevision.pos.domain.service.dto.inventario.OperacionCompuestoRequest;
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
    private final ProductoCompuestoService productoCompuestoService;
    private final AuthenticatedActor actor;

    public InventarioController(InventarioService inventarioService,
                                ProductoCompuestoService productoCompuestoService,
                                AuthenticatedActor actor) {
        this.inventarioService = inventarioService;
        this.productoCompuestoService = productoCompuestoService;
        this.actor = actor;
    }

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

    @GetMapping("/compuestos/{productoId}/bodegas/{bodegaId}/disponibilidad")
    public DisponibilidadCompuestoResponse disponibilidadCompuesto(@PathVariable Long productoId,
                                                                   @PathVariable Long bodegaId,
                                                                   @AuthenticationPrincipal Jwt jwt) {
        return productoCompuestoService.consultarDisponibilidad(productoId, bodegaId, actor.userId(jwt));
    }

    @PostMapping("/compuestos/{productoId}/armar")
    public ResponseEntity<EnsambleCompuestoResponse> armarCompuesto(@PathVariable Long productoId,
                                                                    @RequestBody OperacionCompuestoRequest request,
                                                                    @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(productoCompuestoService.armar(productoId, request, actor.userId(jwt)));
    }

    @PostMapping("/compuestos/{productoId}/descomponer")
    public ResponseEntity<EnsambleCompuestoResponse> descomponerCompuesto(@PathVariable Long productoId,
                                                                          @RequestBody OperacionCompuestoRequest request,
                                                                          @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(productoCompuestoService.descomponer(productoId, request, actor.userId(jwt)));
    }

    @GetMapping("/compuestos/{productoId}/bodegas/{bodegaId}/ensambles")
    public Page<EnsambleCompuestoResponse> historialEnsambles(@PathVariable Long productoId,
                                                              @PathVariable Long bodegaId,
                                                              Pageable pageable,
                                                              @AuthenticationPrincipal Jwt jwt) {
        return productoCompuestoService.historialEnsambles(productoId, bodegaId, pageable, actor.userId(jwt));
    }
}
