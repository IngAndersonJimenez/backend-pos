package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.EmpresaService;
import com.codevision.pos.domain.service.dto.empresa.EmpresaRequest;
import com.codevision.pos.domain.service.dto.empresa.EmpresaResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/empresas/actual")
public class EmpresaController {
    private final EmpresaService empresaService;

    public EmpresaController(EmpresaService empresaService) {
        this.empresaService = empresaService;
    }

    @GetMapping
    public EmpresaResponse consultarEmpresaActual(@RequestParam Long idUser) {
        return empresaService.consultarEmpresaActual(idUser);
    }

    @PutMapping
    public EmpresaResponse guardarEmpresaActual(@RequestBody EmpresaRequest request) {
        return empresaService.guardarEmpresaActual(request);
    }
}
