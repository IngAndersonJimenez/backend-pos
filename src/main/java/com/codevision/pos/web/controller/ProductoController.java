package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.ProductoCompuestoService;
import com.codevision.pos.domain.service.ProductoService;
import com.codevision.pos.domain.service.dto.producto.CrearProductoCompuestoRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoResponse;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.codevision.pos.domain.service.dto.producto.ProductoSugerenciaResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

@RestController
@RequestMapping("/api/v1/productos")
public class ProductoController {
    private final ProductoService productoService;
    private final ProductoCompuestoService productoCompuestoService;
    private final AuthenticatedActor actor;

    public ProductoController(ProductoService productoService,
                              ProductoCompuestoService productoCompuestoService,
                              AuthenticatedActor actor) {
        this.productoService = productoService;
        this.productoCompuestoService = productoCompuestoService;
        this.actor = actor;
    }

    @PostMapping
    public ResponseEntity<ProductoResponse> crear(@RequestBody ProductoRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(201).body(productoService.crear(request, actor.userId(jwt)));
    }

    @PostMapping("/compuestos")
    public ResponseEntity<ProductoResponse> crearCompuesto(@RequestBody CrearProductoCompuestoRequest request,
                                                           @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(201).body(productoCompuestoService.crearCompuesto(request, actor.userId(jwt)));
    }

    @PutMapping("/{id}")
    public ProductoResponse actualizar(@PathVariable Long id, @RequestBody ProductoRequest request, @AuthenticationPrincipal Jwt jwt) {
        return productoService.actualizar(id, request, actor.userId(jwt));
    }

    @GetMapping("/{id}")
    public ProductoResponse buscar(@PathVariable Long id) { return productoService.buscarPorId(id); }

    @GetMapping("/sku/{sku}")
    public ProductoResponse buscarPorSku(@PathVariable String sku) { return productoService.buscarPorSku(sku); }

    @GetMapping("/codigo-barras/{codigo}")
    public ProductoResponse buscarPorCodigo(@PathVariable String codigo) { return productoService.buscarPorCodigoBarras(codigo); }

    @GetMapping("/sugerencias")
    public Page<ProductoSugerenciaResponse> sugerencias(@RequestParam String q) {
        return productoService.sugerencias(q);
    }

    @GetMapping
    public Page<ProductoResponse> listar(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) Boolean activo,
                                         @RequestParam(required = false) Long categoriaId,
                                         @RequestParam(required = false) Long marcaId,
                                         Pageable pageable) {
        return productoService.listar(q, activo, categoriaId, marcaId, pageable);
    }

    @PatchMapping("/{id}/activo")
    public ResponseEntity<Void> cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) {
        productoService.cambiarEstado(id, activo);
        return ResponseEntity.noContent().build();
    }
}
