package com.codevision.pos.web.controller;

import com.codevision.pos.domain.service.CompraService;
import com.codevision.pos.domain.service.compra.ImportadorFacturaPdfDianService;
import com.codevision.pos.domain.service.compra.ImportadorFacturaXmlService;
import com.codevision.pos.domain.service.dto.compra.*;
import com.codevision.pos.web.security.AuthenticatedActor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/compras")
public class CompraController {
    private final CompraService compraService;
    private final ImportadorFacturaXmlService importadorXmlService;
    private final ImportadorFacturaPdfDianService importadorPdfService;
    private final AuthenticatedActor actor;

    public CompraController(CompraService compraService,
                            ImportadorFacturaXmlService importadorXmlService,
                            ImportadorFacturaPdfDianService importadorPdfService,
                            AuthenticatedActor actor) {
        this.compraService = compraService;
        this.importadorXmlService = importadorXmlService;
        this.importadorPdfService = importadorPdfService;
        this.actor = actor;
    }

    @GetMapping
    public Page<CompraResumenResponse> listar(
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        return compraService.listar(sucursalId, proveedorId, estado, q, desde, hasta, pageable, actor.userId(jwt));
    }

    @PostMapping(value = "/importar-xml", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportacionFacturaXmlResponse importarXml(
            @RequestPart("archivo") MultipartFile archivo,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        if (archivo == null || archivo.isEmpty()) {
            throw new IllegalArgumentException("Debes adjuntar un archivo .xml o .zip de factura electrónica");
        }
        return importadorXmlService.analizarArchivo(archivo.getOriginalFilename(), archivo.getBytes(), actor.userId(jwt));
    }

    @PostMapping(value = "/importar-pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportacionFacturaXmlResponse importarPdf(
            @RequestPart("archivo") MultipartFile archivo,
            @AuthenticationPrincipal Jwt jwt) throws IOException {
        if (archivo == null || archivo.isEmpty()) {
            throw new IllegalArgumentException("Debes adjuntar un archivo .pdf de Representación Gráfica DIAN");
        }
        return importadorPdfService.analizarPdf(archivo.getOriginalFilename(), archivo.getBytes(), actor.userId(jwt));
    }

    @PostMapping
    public ResponseEntity<CompraResponse> crearBorrador(@RequestBody CompraRequest request, @AuthenticationPrincipal Jwt jwt) {
        CompraResponse response = compraService.crearBorrador(withActor(request, actor.userId(jwt)));
        return ResponseEntity.created(java.net.URI.create("/api/v1/compras/" + response.id())).body(response);
    }

    @PutMapping("/{id}")
    public CompraResponse actualizarBorrador(@PathVariable Long id, @RequestBody CompraRequest request, @AuthenticationPrincipal Jwt jwt) {
        return compraService.actualizarBorrador(id, withActor(request, actor.userId(jwt)));
    }

    @GetMapping("/{id}")
    public CompraResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return compraService.consultar(id, actor.userId(jwt));
    }

    @PostMapping("/{id}/contabilizar")
    public CompraResponse contabilizar(@PathVariable Long id, @RequestBody ContabilizarCompraRequest request, @AuthenticationPrincipal Jwt jwt) {
        return compraService.contabilizar(id, new ContabilizarCompraRequest(request.bodegaId(), actor.userId(jwt), request.lotes()));
    }

    @PostMapping("/{id}/anular")
    public CompraResponse anular(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return compraService.anular(id, actor.userId(jwt));
    }

    private CompraRequest withActor(CompraRequest request, Long userId) {
        return new CompraRequest(request.empresaId(), request.sucursalId(), request.proveedorId(), request.numeroFactura(),
                request.fechaEmision(), request.fechaEntrega(), request.observacion(), userId, request.lineas());
    }
}
