package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.facturacion.ConfiguracionFacturacionElectronica;
import com.codevision.pos.domain.entity.facturacion.DocumentoElectronico;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.VentaPago;
import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import com.codevision.pos.domain.entity.ventas.DetalleVentaImpuesto;
import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import com.codevision.pos.domain.repository.facturacion.ConfiguracionFacturacionElectronicaRepository;
import com.codevision.pos.domain.repository.facturacion.DocumentoElectronicoRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.VentaPagoRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.repository.ventas.DetalleVentaImpuestoRepository;
import com.codevision.pos.domain.repository.ventas.FacturaVentaRepository;
import com.codevision.pos.domain.service.dto.facturacion.ConfiguracionFacturacionRequest;
import com.codevision.pos.domain.service.dto.facturacion.ConfiguracionFacturacionResponse;
import com.codevision.pos.domain.service.dto.facturacion.DocumentoElectronicoResponse;
import com.codevision.pos.domain.service.facturacion.CredentialCryptoService;
import com.codevision.pos.domain.service.facturacion.ProveedorFacturacionElectronica;
import com.codevision.pos.domain.service.facturacion.ProveedorFacturacionElectronica.CredencialesProveedor;
import com.codevision.pos.domain.service.facturacion.ProveedorFacturacionElectronica.ResultadoEnvioProveedor;
import com.codevision.pos.domain.service.facturacion.ProveedorFacturacionElectronica.ResultadoEstadoProveedor;
import com.codevision.pos.domain.service.facturacion.lafactura.LaFacturaClient;
import com.codevision.pos.domain.service.facturacion.lafactura.LaFacturaMapper;
import com.codevision.pos.domain.service.facturacion.lafactura.LaFacturaPayloads.LaFacturaRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FacturacionElectronicaService {
    private static final String TIPO_FACTURA = "FACTURA_VENTA";
    private static final Set<String> AMBIENTES_VALIDOS = Set.of("PRUEBAS", "PRODUCCION");
    private static final Set<String> ESTADOS_VALIDOS = Set.of("PENDIENTE", "ENVIANDO", "ACEPTADA", "RECHAZADA", "ERROR_CONEXION");

    private final ConfiguracionFacturacionElectronicaRepository configuraciones;
    private final DocumentoElectronicoRepository documentos;
    private final FacturaVentaRepository facturas;
    private final DetalleFacturaVentaRepository detalles;
    private final DetalleVentaImpuestoRepository detalleImpuestos;
    private final VentaPagoRepository pagos;
    private final UsuarioRepository usuarios;
    private final CredentialCryptoService cryptoService;
    private final LaFacturaMapper laFacturaMapper;
    private final ProveedorFacturacionElectronica proveedor;
    private final TransactionTemplate txTemplate;
    private final String defaultProviderUrl;

    public FacturacionElectronicaService(
            ConfiguracionFacturacionElectronicaRepository configuraciones,
            DocumentoElectronicoRepository documentos,
            FacturaVentaRepository facturas,
            DetalleFacturaVentaRepository detalles,
            DetalleVentaImpuestoRepository detalleImpuestos,
            VentaPagoRepository pagos,
            UsuarioRepository usuarios,
            CredentialCryptoService cryptoService,
            LaFacturaMapper laFacturaMapper,
            ProveedorFacturacionElectronica proveedor,
            TransactionTemplate txTemplate,
            @Value("${electronic.billing.url:https://wrk.tas-la.com/facturacion.v30/invoice/}") String defaultProviderUrl) {
        this.configuraciones = configuraciones;
        this.documentos = documentos;
        this.facturas = facturas;
        this.detalles = detalles;
        this.detalleImpuestos = detalleImpuestos;
        this.pagos = pagos;
        this.usuarios = usuarios;
        this.cryptoService = cryptoService;
        this.laFacturaMapper = laFacturaMapper;
        this.proveedor = proveedor;
        this.txTemplate = txTemplate;
        this.defaultProviderUrl = defaultProviderUrl;
    }

    public ConfiguracionFacturacionResponse consultarConfiguracion(Long actorId) {
        return txTemplate.execute(status -> {
            Usuario actor = exigirUsuarioActivo(actorId);
            Empresa empresa = actor.getEmpresa();
            return configuraciones.findByEmpresa_IdEmpresa(empresa.getIdEmpresa())
                    .map(this::mapearConfig)
                    .orElseGet(() -> new ConfiguracionFacturacionResponse(
                            null,
                            empresa.getIdEmpresa(),
                            LaFacturaClient.PROVEEDOR,
                            "PRUEBAS",
                            defaultProviderUrl,
                            null,
                            false,
                            "SETP",
                            "Bogotá D.C.",
                            "11001",
                            null,
                            false,
                            true));
        });
    }

    public ConfiguracionFacturacionResponse guardarConfiguracion(ConfiguracionFacturacionRequest request, Long actorId) {
        if (request == null) {
            throw new IllegalArgumentException("La configuración de facturación electrónica es obligatoria");
        }
        return txTemplate.execute(status -> {
            Usuario actor = exigirUsuarioActivo(actorId);
            Empresa empresa = actor.getEmpresa();

            String proveedorCode = limpiar(request.proveedor(), LaFacturaClient.PROVEEDOR, 40).toUpperCase();
            String ambiente = limpiar(request.ambiente(), "PRUEBAS", 20).toUpperCase();
            if (!AMBIENTES_VALIDOS.contains(ambiente)) {
                throw new IllegalArgumentException("Ambiente inválido. Usa PRUEBAS o PRODUCCION");
            }
            String prefijo = limpiar(request.prefijoDefecto(), "SETP", 20).toUpperCase();
            String ciudad = limpiar(request.ciudadDefecto(), "Bogotá D.C.", 100);
            String codigoMunicipio = limpiar(request.codigoMunicipioDefecto(), "11001", 10);
            String urlApi = opcional(request.urlApi(), "urlApi", 255);
            String usuarioApi = opcional(request.usuarioApi(), "usuarioApi", 150);
            String notaDefecto = opcional(request.notaDefecto(), "notaDefecto", 250);

            LocalDateTime ahora = LocalDateTime.now();
            ConfiguracionFacturacionElectronica config = configuraciones.findByEmpresa_IdEmpresa(empresa.getIdEmpresa())
                    .orElseGet(() -> {
                        ConfiguracionFacturacionElectronica nueva = new ConfiguracionFacturacionElectronica();
                        nueva.setEmpresa(empresa);
                        nueva.setCreadoEn(ahora);
                        return nueva;
                    });

            config.setProveedor(proveedorCode);
            config.setAmbiente(ambiente);
            config.setUrlApi(urlApi);
            config.setUsuarioApi(usuarioApi);
            if (request.claveApi() != null && !request.claveApi().isBlank()) {
                config.setClaveApiCifrada(cryptoService.encrypt(request.claveApi().trim()));
            }
            config.setPrefijoDefecto(prefijo);
            config.setCiudadDefecto(ciudad);
            config.setCodigoMunicipioDefecto(codigoMunicipio);
            config.setNotaDefecto(notaDefecto);
            boolean habilitado = Boolean.TRUE.equals(request.habilitado());
            if (habilitado && (config.getUsuarioApi() == null || config.getClaveApiCifrada() == null)) {
                throw new IllegalArgumentException("Para habilitar la facturación electrónica debes configurar usuario y clave de API");
            }
            config.setHabilitado(habilitado);
            config.setEnvioAutomatico(request.envioAutomatico() == null ? true : request.envioAutomatico());
            config.setActualizadoEn(ahora);

            return mapearConfig(configuraciones.save(config));
        });
    }

    /**
     * Emite (o reintenta) una factura electrónica para una venta PAGADA.
     * Separa estrictamente las transacciones de BD de la llamada HTTP externa al proveedor.
     */
    public DocumentoElectronicoResponse emitirParaVenta(Long facturaVentaId, Long actorId) {
        EnvioPreparado preparado = txTemplate.execute(status -> prepararEnvio(facturaVentaId, actorId));
        if (preparado.yaAceptado() != null) {
            return preparado.yaAceptado();
        }

        // Llamada HTTP externa ejecutada FUERA de cualquier transacción de BD abierta.
        ResultadoEnvioProveedor resultado = proveedor.emitirFactura(preparado.request(), preparado.credenciales());

        return txTemplate.execute(status -> registrarResultadoEnvio(preparado.documentoId(), resultado));
    }

    /**
     * Consulta en el proveedor (mode = Verify) el estado actual de un documento electrónico con tascode.
     */
    public DocumentoElectronicoResponse verificarEstado(Long documentoId, Long actorId) {
        VerificacionPreparada preparada = txTemplate.execute(status -> prepararVerificacion(documentoId, actorId));

        // Llamada HTTP externa FUERA de transacción de BD.
        ResultadoEstadoProveedor resultado = proveedor.verificarEstado(preparada.tascode(), preparada.credenciales());

        return txTemplate.execute(status -> registrarResultadoVerificacion(documentoId, resultado));
    }

    public DocumentoElectronicoResponse consultarPorVenta(Long facturaVentaId, Long actorId) {
        return txTemplate.execute(status -> {
            Usuario actor = exigirUsuarioActivo(actorId);
            FacturaVenta factura = facturas.findById(facturaVentaId)
                    .orElseThrow(() -> new NoSuchElementException("No existe venta " + facturaVentaId));
            validarPertenenciaEmpresa(actor, factura);
            DocumentoElectronico doc = documentos
                    .findByFacturaVenta_IdFacturaVentaAndTipoDocumentoElectronico(facturaVentaId, TIPO_FACTURA)
                    .orElseThrow(() -> new NoSuchElementException("La venta no tiene documento electrónico registrado"));
            return mapearDocumento(doc);
        });
    }

    public Page<DocumentoElectronicoResponse> listarDocumentos(String estado, String q, Pageable pageable, Long actorId) {
        String estadoNorm = (estado == null || estado.isBlank()) ? null : estado.trim().toUpperCase();
        if (estadoNorm != null && !ESTADOS_VALIDOS.contains(estadoNorm)) {
            throw new IllegalArgumentException("Estado de documento electrónico inválido: " + estadoNorm);
        }
        String queryNorm = (q == null || q.isBlank()) ? null : q.trim();
        return txTemplate.execute(status -> {
            Usuario actor = exigirUsuarioActivo(actorId);
            return documentos.buscarPorEmpresa(actor.getEmpresa().getIdEmpresa(), estadoNorm, queryNorm, pageable)
                    .map(this::mapearDocumento);
        });
    }

    private EnvioPreparado prepararEnvio(Long facturaVentaId, Long actorId) {
        Usuario actor = exigirUsuarioActivo(actorId);
        FacturaVenta factura = facturas.findByIdForUpdate(facturaVentaId)
                .orElseThrow(() -> new NoSuchElementException("No existe venta " + facturaVentaId));
        validarPertenenciaEmpresa(actor, factura);

        if (!"PAGADA".equals(factura.getEstado())) {
            throw new IllegalStateException("Solo se puede emitir factura electrónica para ventas en estado PAGADA");
        }

        Optional<DocumentoElectronico> existenteOpt = documentos
                .findByFacturaVenta_IdFacturaVentaAndTipoDocumentoElectronico(facturaVentaId, TIPO_FACTURA);
        if (existenteOpt.isPresent() && "ACEPTADA".equals(existenteOpt.get().getEstado())) {
            return new EnvioPreparado(null, null, null, mapearDocumento(existenteOpt.get()));
        }

        ConfiguracionFacturacionElectronica config = configuraciones
                .findByEmpresa_IdEmpresa(actor.getEmpresa().getIdEmpresa())
                .orElseThrow(() -> new IllegalStateException(
                        "La empresa no tiene parametrizada la facturación electrónica"));
        if (!Boolean.TRUE.equals(config.getHabilitado())) {
            throw new IllegalStateException("La facturación electrónica no está habilitada para la empresa");
        }
        if (config.getUsuarioApi() == null || config.getUsuarioApi().isBlank() || config.getClaveApiCifrada() == null) {
            throw new IllegalStateException("Faltan credenciales de API de LaFactura.co en la configuración");
        }

        String correoDestino = factura.getCliente() != null ? factura.getCliente().getCorreo() : null;
        String docCliente = factura.getCliente() != null && factura.getCliente().getNumeroDocumento() != null
                ? factura.getCliente().getNumeroDocumento()
                : factura.getNumeroDocumentoCliente();
        if (docCliente == null || docCliente.isBlank()) {
            throw new IllegalArgumentException("La factura electrónica requiere el número de documento del cliente");
        }
        if (correoDestino == null || correoDestino.isBlank() || !correoDestino.contains("@")) {
            throw new IllegalArgumentException("La factura electrónica requiere un correo electrónico válido del cliente");
        }

        List<DetalleFacturaVenta> lineas = detalles.findAllByFacturaVenta_IdFacturaVenta(facturaVentaId);
        if (lineas.isEmpty()) {
            throw new IllegalStateException("La venta no tiene líneas de detalle para emitir");
        }
        List<Long> lineaIds = lineas.stream().map(DetalleFacturaVenta::getIdDetalleVenta).toList();
        Map<Long, List<DetalleVentaImpuesto>> taxesByLine = detalleImpuestos
                .findAllByDetalleVenta_IdDetalleVentaIn(lineaIds)
                .stream()
                .collect(Collectors.groupingBy(t -> t.getDetalleVenta().getIdDetalleVenta()));
        List<VentaPago> pagosVenta = pagos.findAllByFacturaVenta_IdFacturaVenta(facturaVentaId);

        LocalDateTime ahora = LocalDateTime.now();
        String prefijo = config.getPrefijoDefecto();
        DocumentoElectronico doc = existenteOpt.orElseGet(() -> {
            DocumentoElectronico nuevo = new DocumentoElectronico();
            nuevo.setFacturaVenta(factura);
            nuevo.setTipoDocumentoElectronico(TIPO_FACTURA);
            nuevo.setProveedor(config.getProveedor());
            nuevo.setPrefijo(prefijo);
            nuevo.setNumeroInterno(extraerNumeroInterno(factura));
            nuevo.setIntentos(0);
            nuevo.setCreadoEn(ahora);
            return nuevo;
        });

        doc.setPrefijo(prefijo);
        doc.setCorreoDestino(correoDestino.trim());
        doc.setEstado("ENVIANDO");
        doc.setActualizadoEn(ahora);
        doc = documentos.saveAndFlush(doc);

        LaFacturaRequest request = laFacturaMapper.construirFactura(
                factura, lineas, taxesByLine, pagosVenta, config, doc.getPrefijo(), doc.getNumeroInterno());

        String urlApi = (config.getUrlApi() == null || config.getUrlApi().isBlank())
                ? defaultProviderUrl
                : config.getUrlApi().trim();
        String clavePlana = cryptoService.decrypt(config.getClaveApiCifrada());

        return new EnvioPreparado(
                doc.getIdDocumentoElectronico(),
                request,
                new CredencialesProveedor(urlApi, config.getUsuarioApi().trim(), clavePlana),
                null);
    }

    private DocumentoElectronicoResponse registrarResultadoEnvio(Long documentoId, ResultadoEnvioProveedor res) {
        DocumentoElectronico doc = documentos.findByIdForUpdate(documentoId)
                .orElseThrow(() -> new NoSuchElementException("No existe documento electrónico " + documentoId));
        LocalDateTime ahora = LocalDateTime.now();
        doc.setIntentos((doc.getIntentos() == null ? 0 : doc.getIntentos()) + 1);
        doc.setUltimoEnvioEn(ahora);
        doc.setCodigoRespuesta(res.codigoRespuesta());
        doc.setMensajeRespuesta(res.mensajeRespuesta());
        doc.setPayloadEnviado(res.payloadEnviadoJson());
        doc.setRespuestaProveedor(res.respuestaCrudaJson());
        if (res.tascode() != null) doc.setTascode(res.tascode());
        if (res.cufe() != null) doc.setCufe(res.cufe());
        if (res.numeroDocumentoExterno() != null) doc.setNumeroDocumentoExterno(res.numeroDocumentoExterno());
        if (res.urlPdf() != null) doc.setUrlPdf(res.urlPdf());
        if (res.urlXml() != null) doc.setUrlXml(res.urlXml());

        if (res.aceptada()) {
            doc.setEstado("ACEPTADA");
            doc.setAceptadoEn(ahora);
        } else if (res.errorConexion()) {
            doc.setEstado("ERROR_CONEXION");
        } else {
            doc.setEstado("RECHAZADA");
        }
        doc.setActualizadoEn(ahora);
        return mapearDocumento(documentos.save(doc));
    }

    private VerificacionPreparada prepararVerificacion(Long documentoId, Long actorId) {
        Usuario actor = exigirUsuarioActivo(actorId);
        DocumentoElectronico doc = documentos.findByIdForUpdate(documentoId)
                .orElseThrow(() -> new NoSuchElementException("No existe documento electrónico " + documentoId));
        validarPertenenciaEmpresa(actor, doc.getFacturaVenta());
        if (doc.getTascode() == null || doc.getTascode().isBlank()) {
            throw new IllegalStateException("El documento aún no tiene tascode asignado por el proveedor para verificar estado");
        }
        ConfiguracionFacturacionElectronica config = configuraciones
                .findByEmpresa_IdEmpresa(actor.getEmpresa().getIdEmpresa())
                .orElseThrow(() -> new IllegalStateException("La empresa no tiene configuración de facturación electrónica"));
        String urlApi = (config.getUrlApi() == null || config.getUrlApi().isBlank())
                ? defaultProviderUrl
                : config.getUrlApi().trim();
        String clavePlana = cryptoService.decrypt(config.getClaveApiCifrada());
        return new VerificacionPreparada(doc.getTascode(), new CredencialesProveedor(urlApi, config.getUsuarioApi().trim(), clavePlana));
    }

    private DocumentoElectronicoResponse registrarResultadoVerificacion(Long documentoId, ResultadoEstadoProveedor res) {
        DocumentoElectronico doc = documentos.findByIdForUpdate(documentoId)
                .orElseThrow(() -> new NoSuchElementException("No existe documento electrónico " + documentoId));
        LocalDateTime ahora = LocalDateTime.now();
        doc.setCodigoRespuesta(res.codigoRespuesta());
        doc.setMensajeRespuesta(res.mensajeRespuesta());
        if (res.respuestaCrudaJson() != null) doc.setRespuestaProveedor(res.respuestaCrudaJson());
        if (res.cufe() != null) doc.setCufe(res.cufe());
        if (res.numeroDocumentoExterno() != null) doc.setNumeroDocumentoExterno(res.numeroDocumentoExterno());
        if (res.urlPdf() != null) doc.setUrlPdf(res.urlPdf());
        if (res.urlXml() != null) doc.setUrlXml(res.urlXml());
        if (res.aceptada()) {
            doc.setEstado("ACEPTADA");
            if (doc.getAceptadoEn() == null) doc.setAceptadoEn(ahora);
        } else if (res.rechazada()) {
            doc.setEstado("RECHAZADA");
        } else if (res.errorConexion()) {
            doc.setEstado("ERROR_CONEXION");
        }
        doc.setActualizadoEn(ahora);
        return mapearDocumento(documentos.save(doc));
    }

    private String extraerNumeroInterno(FacturaVenta factura) {
        String consecutivo = factura.getConsecutivo();
        if (consecutivo != null) {
            int dash = consecutivo.lastIndexOf('-');
            if (dash >= 0 && dash + 1 < consecutivo.length()) {
                String tail = consecutivo.substring(dash + 1).trim();
                if (!tail.isEmpty() && tail.length() <= 60) {
                    return tail;
                }
            }
            String trimmed = consecutivo.trim();
            if (!trimmed.isEmpty()) {
                return trimmed.length() <= 60 ? trimmed : trimmed.substring(0, 60);
            }
        }
        return String.valueOf(factura.getIdFacturaVenta());
    }

    private Usuario exigirUsuarioActivo(Long actorId) {
        if (actorId == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario usuario = usuarios.findById(actorId)
                .orElseThrow(() -> new NoSuchElementException("No existe usuario " + actorId));
        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new AccessDeniedException("El usuario está inactivo");
        }
        return usuario;
    }

    private void validarPertenenciaEmpresa(Usuario actor, FacturaVenta factura) {
        if (!Objects.equals(actor.getEmpresa().getIdEmpresa(), factura.getSucursal().getEmpresa().getIdEmpresa())) {
            throw new AccessDeniedException("El usuario no puede operar facturación electrónica de otra empresa");
        }
    }

    private String limpiar(String value, String fallback, int max) {
        String v = value == null || value.isBlank() ? fallback : value.trim();
        if (v.length() > max) throw new IllegalArgumentException("Valor supera " + max + " caracteres");
        return v;
    }

    private String opcional(String value, String campo, int max) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim();
        if (trimmed.length() > max) throw new IllegalArgumentException(campo + " supera " + max + " caracteres");
        return trimmed;
    }

    private ConfiguracionFacturacionResponse mapearConfig(ConfiguracionFacturacionElectronica c) {
        return new ConfiguracionFacturacionResponse(
                c.getIdConfiguracionFe(),
                c.getEmpresa().getIdEmpresa(),
                c.getProveedor(),
                c.getAmbiente(),
                c.getUrlApi() != null ? c.getUrlApi() : defaultProviderUrl,
                c.getUsuarioApi(),
                c.getClaveApiCifrada() != null && !c.getClaveApiCifrada().isBlank(),
                c.getPrefijoDefecto(),
                c.getCiudadDefecto(),
                c.getCodigoMunicipioDefecto(),
                c.getNotaDefecto(),
                Boolean.TRUE.equals(c.getHabilitado()),
                Boolean.TRUE.equals(c.getEnvioAutomatico()));
    }

    private DocumentoElectronicoResponse mapearDocumento(DocumentoElectronico d) {
        FacturaVenta f = d.getFacturaVenta();
        return new DocumentoElectronicoResponse(
                d.getIdDocumentoElectronico(),
                f.getIdFacturaVenta(),
                f.getConsecutivo(),
                f.getNombreClienteSnapshot(),
                f.getNumeroDocumentoCliente(),
                d.getCorreoDestino(),
                d.getTipoDocumentoElectronico(),
                d.getProveedor(),
                d.getPrefijo(),
                d.getNumeroInterno(),
                d.getNumeroDocumentoExterno(),
                d.getTascode(),
                d.getCufe(),
                d.getEstado(),
                d.getCodigoRespuesta(),
                d.getMensajeRespuesta(),
                d.getUrlPdf(),
                d.getUrlXml(),
                d.getIntentos() == null ? 0 : d.getIntentos(),
                d.getUltimoEnvioEn(),
                d.getAceptadoEn(),
                d.getCreadoEn());
    }

    private record EnvioPreparado(
            Long documentoId,
            LaFacturaRequest request,
            CredencialesProveedor credenciales,
            DocumentoElectronicoResponse yaAceptado) { }

    private record VerificacionPreparada(String tascode, CredencialesProveedor credenciales) { }
}
