package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.ImpuestoService;
import com.codevision.pos.domain.service.dto.catalogo.ImpuestoRequest;
import com.codevision.pos.domain.service.dto.catalogo.ImpuestoResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/impuestos")
public class ImpuestoController {
    private final ImpuestoService service;
    public ImpuestoController(ImpuestoService service) { this.service = service; }

    @PostMapping public ResponseEntity<ImpuestoResponse> crear(@RequestBody ImpuestoRequest request) {
        ImpuestoResponse response = service.crear(request);
        return ResponseEntity.created(java.net.URI.create("/api/v1/impuestos/" + response.id())).body(response);
    }
    @PutMapping("/{id}") public ImpuestoResponse actualizar(@PathVariable Long id, @RequestBody ImpuestoRequest request) { return service.actualizar(id, request); }
    @GetMapping("/{id}") public ImpuestoResponse consultar(@PathVariable Long id) { return service.consultar(id); }
    @GetMapping public Page<ImpuestoResponse> listar(Pageable pageable) { return service.listar(pageable); }
    @PatchMapping("/{id}/activo") public ImpuestoResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) { return service.cambiarEstado(id, activo); }
}
