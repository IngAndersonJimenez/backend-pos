package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.MarcaService;
import com.codevision.pos.domain.service.dto.catalogo.MarcaRequest;
import com.codevision.pos.domain.service.dto.catalogo.MarcaResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/marcas")
public class MarcaController {
    private final MarcaService service;
    public MarcaController(MarcaService service) { this.service = service; }

    @PostMapping public ResponseEntity<MarcaResponse> crear(@RequestBody MarcaRequest request) {
        MarcaResponse response = service.crear(request);
        return ResponseEntity.created(java.net.URI.create("/api/v1/marcas/" + response.id())).body(response);
    }
    @PutMapping("/{id}") public MarcaResponse actualizar(@PathVariable Long id, @RequestBody MarcaRequest request) { return service.actualizar(id, request); }
    @GetMapping("/{id}") public MarcaResponse consultar(@PathVariable Long id) { return service.consultar(id); }
    @GetMapping public Page<MarcaResponse> listar(Pageable pageable) { return service.listar(pageable); }
    @PatchMapping("/{id}/activo") public MarcaResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) { return service.cambiarEstado(id, activo); }
}
