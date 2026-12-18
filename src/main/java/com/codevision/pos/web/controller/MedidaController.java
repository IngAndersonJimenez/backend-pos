package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.MedidaService;
import com.codevision.pos.domain.service.dto.catalogo.MedidaRequest;
import com.codevision.pos.domain.service.dto.catalogo.MedidaResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/medidas")
public class MedidaController {
    private final MedidaService service;
    public MedidaController(MedidaService service) { this.service = service; }

    @PostMapping public ResponseEntity<MedidaResponse> crear(@RequestBody MedidaRequest request) {
        MedidaResponse response = service.crear(request);
        return ResponseEntity.created(java.net.URI.create("/api/v1/medidas/" + response.id())).body(response);
    }
    @PutMapping("/{id}") public MedidaResponse actualizar(@PathVariable Long id, @RequestBody MedidaRequest request) { return service.actualizar(id, request); }
    @GetMapping("/{id}") public MedidaResponse consultar(@PathVariable Long id) { return service.consultar(id); }
    @GetMapping public Page<MedidaResponse> listar(Pageable pageable) { return service.listar(pageable); }
    @PatchMapping("/{id}/activo") public MedidaResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) { return service.cambiarEstado(id, activo); }
}
