package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.CategoriaGastoService;
import com.codevision.pos.domain.service.dto.gastos.CategoriaGastoRequest;
import com.codevision.pos.domain.service.dto.gastos.CategoriaGastoResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/categorias-gasto")
public class CategoriaGastoController {

    private final CategoriaGastoService service;

    public CategoriaGastoController(CategoriaGastoService service) {
        this.service = service;
    }

    @GetMapping
    public List<CategoriaGastoResponse> listar(@RequestParam(required = false) Boolean soloActivas) {
        return service.listar(soloActivas);
    }

    @PostMapping
    public ResponseEntity<CategoriaGastoResponse> crear(@RequestBody CategoriaGastoRequest request) {
        CategoriaGastoResponse creada = service.crear(request);
        return ResponseEntity.created(URI.create("/api/v1/categorias-gasto/" + creada.id())).body(creada);
    }

    @PutMapping("/{id}")
    public CategoriaGastoResponse actualizar(@PathVariable Long id, @RequestBody CategoriaGastoRequest request) {
        return service.actualizar(id, request);
    }
}
