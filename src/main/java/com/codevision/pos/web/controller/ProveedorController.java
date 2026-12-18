package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.ProveedorService;
import com.codevision.pos.domain.service.compra.HomologacionProveedorXmlService;
import com.codevision.pos.domain.service.dto.proveedor.*;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/proveedores")
public class ProveedorController {
    private final ProveedorService proveedorService;
    private final HomologacionProveedorXmlService homologacionXmlService;
    private final AuthenticatedActor actor;

    public ProveedorController(ProveedorService proveedorService,
                               HomologacionProveedorXmlService homologacionXmlService,
                               AuthenticatedActor actor) {
        this.proveedorService = proveedorService;
        this.homologacionXmlService = homologacionXmlService;
        this.actor = actor;
    }

    @PostMapping
    public ResponseEntity<ProveedorResponse> crear(@RequestBody ProveedorRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(201).body(proveedorService.crear(request, actor.userId(jwt)));
    }

    @PutMapping("/{id}")
    public ProveedorResponse actualizar(@PathVariable Long id, @RequestBody ProveedorRequest request, @AuthenticationPrincipal Jwt jwt) {
        return proveedorService.actualizar(id, request, actor.userId(jwt));
    }

    @GetMapping("/{id}")
    public ProveedorResponse buscar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) { return proveedorService.buscar(id, actor.userId(jwt)); }

    @GetMapping
    public Page<ProveedorResponse> listar(@RequestParam(required = false) String q,
                                          @RequestParam(required = false) Boolean activo,
                                          Pageable pageable,
                                          @AuthenticationPrincipal Jwt jwt) {
        return proveedorService.listar(q, activo, pageable, actor.userId(jwt));
    }

    @PatchMapping("/{id}/activo")
    public ProveedorResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo, @AuthenticationPrincipal Jwt jwt) {
        return proveedorService.cambiarEstado(id, activo, actor.userId(jwt));
    }

    @PutMapping("/{id}/productos")
    public ResponseEntity<Void> asociarProducto(@PathVariable Long id, @RequestBody AsociarProductoProveedorRequest request, @AuthenticationPrincipal Jwt jwt) {
        proveedorService.asociarProducto(id, request, actor.userId(jwt));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/homologaciones-xml")
    public List<HomologacionXmlResponse> listarHomologacionesXml(@PathVariable Long id,
                                                                 @RequestParam(required = false) String q,
                                                                 @AuthenticationPrincipal Jwt jwt) {
        return homologacionXmlService.listarPorProveedor(id, q, actor.userId(jwt));
    }

    @PostMapping("/{id}/homologaciones-xml/lote")
    public List<HomologacionXmlResponse> aprenderHomologacionesXml(@PathVariable Long id,
                                                                   @RequestBody AprenderHomologacionesXmlRequest request,
                                                                   @AuthenticationPrincipal Jwt jwt) {
        return homologacionXmlService.aprenderLote(id, request, actor.userId(jwt));
    }

    @PostMapping("/{id}/homologaciones-xml/sugerir")
    public List<SugerirHomologacionLineaResponse> sugerirHomologacionesXml(@PathVariable Long id,
                                                                           @RequestBody SugerirHomologacionesRequest request,
                                                                           @AuthenticationPrincipal Jwt jwt) {
        return homologacionXmlService.sugerirEmparejamientos(id, request, actor.userId(jwt));
    }

    @DeleteMapping("/{id}/homologaciones-xml/{aliasId}")
    public ResponseEntity<Void> eliminarHomologacionXml(@PathVariable Long id,
                                                        @PathVariable Long aliasId,
                                                        @AuthenticationPrincipal Jwt jwt) {
        homologacionXmlService.eliminarAlias(id, aliasId, actor.userId(jwt));
        return ResponseEntity.noContent().build();
    }
}
