package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.AgrupacionService;
import com.codevision.pos.domain.service.dto.catalogo.AgrupacionRequest;
import com.codevision.pos.domain.service.dto.catalogo.AgrupacionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/agrupaciones")
public class AgrupacionController {
    private final AgrupacionService service;

    public AgrupacionController(AgrupacionService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AgrupacionResponse> crear(@RequestBody AgrupacionRequest request) {
        AgrupacionResponse response = service.crear(request);
        return ResponseEntity.created(java.net.URI.create("/api/v1/agrupaciones/" + response.id())).body(response);
    }

    @PutMapping("/{id}")
    public AgrupacionResponse actualizar(@PathVariable Long id, @RequestBody AgrupacionRequest request) {
        return service.actualizar(id, request);
    }

    @GetMapping("/{id}")
    public AgrupacionResponse consultar(@PathVariable Long id) {
        return service.consultar(id);
    }

    @GetMapping
    public Page<AgrupacionResponse> listar(Pageable pageable) {
        return service.listar(pageable);
    }

    @PatchMapping("/{id}/activo")
    public AgrupacionResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) {
        return service.cambiarEstado(id, activo);
    }
}
