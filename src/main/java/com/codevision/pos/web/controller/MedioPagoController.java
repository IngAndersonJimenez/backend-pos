package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.MedioPagoService;
import com.codevision.pos.domain.service.dto.pago.MedioPagoRequest;
import com.codevision.pos.domain.service.dto.pago.MedioPagoResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/medios-pago")
public class MedioPagoController {
    private final MedioPagoService medioPagoService;

    public MedioPagoController(MedioPagoService medioPagoService) {
        this.medioPagoService = medioPagoService;
    }

    @PostMapping
    public ResponseEntity<MedioPagoResponse> crear(@RequestBody MedioPagoRequest request) {
        MedioPagoResponse response = medioPagoService.crear(request);
        return ResponseEntity.created(java.net.URI.create("/api/v1/medios-pago/" + response.id())).body(response);
    }

    @PutMapping("/{id}")
    public MedioPagoResponse actualizar(@PathVariable Long id, @RequestBody MedioPagoRequest request) {
        return medioPagoService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public MedioPagoResponse desactivar(@PathVariable Long id) {
        return medioPagoService.desactivar(id);
    }

    @PatchMapping("/{id}/activo")
    public MedioPagoResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) {
        return medioPagoService.cambiarEstado(id, activo);
    }

    @GetMapping("/{id}")
    public MedioPagoResponse consultar(@PathVariable Long id) {
        return medioPagoService.consultar(id);
    }

    @GetMapping
    public Page<MedioPagoResponse> listar(@RequestParam(required = false) String q,
                                          @RequestParam(required = false) Boolean activo,
                                          @RequestParam(defaultValue = "false") boolean incluirInactivos,
                                          Pageable pageable) {
        return medioPagoService.listar(q, activo, incluirInactivos, pageable);
    }
}
