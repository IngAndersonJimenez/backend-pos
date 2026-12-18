package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.ProductoPresentacionService;
import com.codevision.pos.domain.service.dto.producto.PresentacionRequest;
import com.codevision.pos.domain.service.dto.producto.PresentacionResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/productos/{productoId}/presentaciones")
public class ProductoPresentacionController {
    private final ProductoPresentacionService service;
    public ProductoPresentacionController(ProductoPresentacionService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<PresentacionResponse> crear(@PathVariable Long productoId, @RequestBody PresentacionRequest request) {
        PresentacionResponse response = service.crear(productoId, request);
        return ResponseEntity.created(java.net.URI.create("/api/v1/productos/" + productoId + "/presentaciones/" + response.id())).body(response);
    }

    @PutMapping
    public ResponseEntity<Void> sincronizar(@PathVariable Long productoId, @RequestBody List<PresentacionRequest> requests) {
        service.sincronizar(productoId, requests);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{presentacionId}")
    public PresentacionResponse actualizar(@PathVariable Long productoId, @PathVariable Long presentacionId,
                                           @RequestBody PresentacionRequest request) {
        return service.actualizar(productoId, presentacionId, request);
    }

    @GetMapping public List<PresentacionResponse> listar(@PathVariable Long productoId) { return service.listarPorProducto(productoId); }
    @GetMapping("/{presentacionId}") public PresentacionResponse consultar(@PathVariable Long productoId, @PathVariable Long presentacionId) { return service.consultar(productoId, presentacionId); }
    @PatchMapping("/{presentacionId}/activo") public PresentacionResponse cambiarEstado(@PathVariable Long productoId, @PathVariable Long presentacionId, @RequestParam boolean activo) { return service.cambiarEstado(productoId, presentacionId, activo); }
}
