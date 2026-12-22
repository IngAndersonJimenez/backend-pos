package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.CategoriaService;
import com.codevision.pos.domain.service.dto.catalogo.CategoriaRequest;
import com.codevision.pos.domain.service.dto.catalogo.CategoriaResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/categorias")
public class CategoriaController {
    private final CategoriaService service;
    public CategoriaController(CategoriaService service) { this.service = service; }

    @PostMapping public ResponseEntity<CategoriaResponse> crear(@RequestBody CategoriaRequest request) {
        CategoriaResponse response = service.crear(request);
        return ResponseEntity.created(java.net.URI.create("/api/v1/categorias/" + response.id())).body(response);
    }
    @PutMapping("/{id}") public CategoriaResponse actualizar(@PathVariable Long id, @RequestBody CategoriaRequest request) { return service.actualizar(id, request); }
    @GetMapping("/{id}") public CategoriaResponse consultar(@PathVariable Long id) { return service.consultar(id); }
    @GetMapping
    public Page<CategoriaResponse> listar(@RequestParam(required = false) String q, Pageable pageable) {
        return service.listar(q, pageable);
    }
    @PatchMapping("/{id}/activo") public CategoriaResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) { return service.cambiarEstado(id, activo); }
}
