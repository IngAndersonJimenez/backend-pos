package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.facturacion.ConfiguracionFacturacionElectronica;
import com.codevision.pos.domain.entity.facturacion.DocumentoElectronico;
import com.codevision.pos.domain.entity.facturacion.TpConfiguracion;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.VentaPago;
import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import com.codevision.pos.domain.entity.ventas.DetalleVentaImpuesto;
import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import com.codevision.pos.domain.repository.facturacion.ConfiguracionFacturacionElectronicaRepository;
import com.codevision.pos.domain.repository.facturacion.DocumentoElectronicoRepository;
import com.codevision.pos.domain.repository.facturacion.TpConfiguracionRepository;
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
import org.springframework.beans.factory.annotation.Autowired;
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
    private static final String ORIGEN_TP_CONFIGURACION = "TP_CONFIGURACION";
    private static final String ORIGEN_CONFIGURACION_EMPRESA = "CONFIGURACION_EMPRESA";
    private static final String PARAM_DATOS_FACTURACION = "DATOS_FACTURACION";
    private static final String PARAM_FACTURAS_DISPONIBLES = "FACTURAS_DISPONIBLES";
    private static final String PARAM_PREFIX = "lafactura.invoice.prefix";
    private static final String PARAM_NOTE2 = "lafactura.invoice.note2";
    private static final String PARAM_ENVIO_AUTOMATICO = "lafactura.envio.automatico";
    private static final String PARAM_API_URL = "lafactura.api.url";
    private static final String PARAM_AMBIENTE = "lafactura.api.ambiente";
    private static final String PARAM_HABILITADO = "lafactura.habilitado";
    private static final String PARAM_CUSTOMER_CITY = "lafactura.customer.city";
    private static final String PARAM_CUSTOMER_SUBENTITY = "lafactura.customer.countrySubentity";
    private static final Set<String> AMBIENTES_VALIDOS = Set.of("PRUEBAS", "PRODUCCION");
    private static final Set<String> ESTADOS_VALIDOS = Set.of("PENDIENTE", "ENVIANDO", "ACEPTADA", "RECHAZADA", "ERROR_CONEXION");

    private final ConfiguracionFacturacionElectronicaRepository configuraciones;
    private final TpConfiguracionRepository tpConfiguraciones;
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
            String defaultProviderUrl) {
        this(configuraciones, null, documentos, facturas, detalles, detalleImpuestos, pagos,
                usuarios, cryptoService, laFacturaMapper, proveedor, txTemplate, defaultProviderUrl);
    }

    @Autowired
    public FacturacionElectronicaService(
            ConfiguracionFacturacionElectronicaRepository configuraciones,
            TpConfiguracionRepository tpConfiguraciones,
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
        this.tpConfiguraciones = tpConfiguraciones;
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
        return consultarConfiguracion(actorId, null, false);
    }

    public ConfiguracionFacturacionResponse consultarConfiguracion(Long actorId, Long limitePlan) {
        return consultarConfiguracion(actorId, limitePlan, false);
    }

    public ConfiguracionFacturacionResponse consultarConfiguracion(Long actorId, Long limitePlan, boolean bloqueadoPorDemo) {
        return txTemplate.execute(status -> {
            Usuario actor = exigirUsuarioActivo(actorId);
            Empresa empresa = actor.getEmpresa();
            Map<String, TpConfiguracion> tpParams = cargarParametrosTp();
            if (!tpParams.isEmpty()) {
                return construirRespuestaDesdeTp(empresa.getIdEmpresa(), tpParams, limitePlan, bloqueadoPorDemo);
            }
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
            Map<String, TpConfiguracion> tpParams = cargarParametrosTp();

            // Cuando el tenant usa tp_configuracion, el usuario solo puede editar preferencias comerciales
            // (nota en factura y envío automático). Los parámetros técnicos y credenciales son exclusivos de soporte/BD.
            if (!tpParams.isEmpty()) {
                String notaDefecto = opcional(request.notaDefecto(), "notaDefecto", 250);
                boolean envioAutomatico = request.envioAutomatico() == null ? true : request.envioAutomatico();
                guardarParametroTp(PARAM_NOTE2, notaDefecto);
                guardarParametroTp(PARAM_ENVIO_AUTOMATICO, String.valueOf(envioAutomatico));
                return construirRespuestaDesdeTp(empresa.getIdEmpresa(), cargarParametrosTp(), null, false);
            }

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
        return emitirParaVenta(facturaVentaId, actorId, null);
    }

    public DocumentoElectronicoResponse emitirParaVenta(Long facturaVentaId, Long actorId, Long limitePlan) {
        EnvioPreparado preparado = txTemplate.execute(status -> prepararEnvio(facturaVentaId, actorId, limitePlan));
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

    private EnvioPreparado prepararEnvio(Long facturaVentaId, Long actorId, Long limitePlan) {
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

        Map<String, TpConfiguracion> tpParams = cargarParametrosTp();
        ConfiguracionFacturacionElectronica legacyConfig = configuraciones
                .findByEmpresa_IdEmpresa(actor.getEmpresa().getIdEmpresa())
                .orElse(null);

        boolean usaTp = !tpParams.isEmpty() && tieneCredencialesTp(tpParams);
        CredencialesProveedor credenciales;
        ConfiguracionFacturacionElectronica configEfectiva;
        String prefijo;
        String proveedorCode;

        if (usaTp) {
            if (!parseBoolean(valor1(tpParams, PARAM_HABILITADO, null), true)) {
                throw new IllegalStateException("La facturación electrónica está deshabilitada en tp_configuracion");
            }
            validarCupoDisponible(limitePlan);
            credenciales = resolverCredencialesDesdeTp(tpParams);
            prefijo = valor1(tpParams, PARAM_PREFIX, "SETP").toUpperCase();
            proveedorCode = LaFacturaClient.PROVEEDOR;
            configEfectiva = construirConfigSintetica(tpParams, prefijo);
        } else {
            if (legacyConfig == null) {
                throw new IllegalStateException(
                        "La facturación electrónica está pendiente de parametrización por soporte (DATOS_FACTURACION en tp_configuracion)");
            }
            if (!Boolean.TRUE.equals(legacyConfig.getHabilitado())) {
                throw new IllegalStateException("La facturación electrónica no está habilitada para la empresa");
            }
            if (legacyConfig.getUsuarioApi() == null || legacyConfig.getUsuarioApi().isBlank()
                    || legacyConfig.getClaveApiCifrada() == null) {
                throw new IllegalStateException("Faltan credenciales de API de LaFactura.co en la configuración");
            }
            if (!tpParams.isEmpty()) {
                validarCupoDisponible(limitePlan);
            }
            String urlApi = (legacyConfig.getUrlApi() == null || legacyConfig.getUrlApi().isBlank())
                    ? defaultProviderUrl
                    : legacyConfig.getUrlApi().trim();
            String clavePlana = cryptoService.decrypt(legacyConfig.getClaveApiCifrada());
            credenciales = new CredencialesProveedor(urlApi, legacyConfig.getUsuarioApi().trim(), clavePlana);
            prefijo = legacyConfig.getPrefijoDefecto();
            proveedorCode = legacyConfig.getProveedor();
            configEfectiva = legacyConfig;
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
        DocumentoElectronico doc = existenteOpt.orElseGet(() -> {
            DocumentoElectronico nuevo = new DocumentoElectronico();
            nuevo.setFacturaVenta(factura);
            nuevo.setTipoDocumentoElectronico(TIPO_FACTURA);
            nuevo.setProveedor(proveedorCode);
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
                factura,
                lineas,
                taxesByLine,
                pagosVenta,
                configEfectiva,
                doc.getPrefijo(),
                doc.getNumeroInterno(),
                extraerValor1Map(tpParams));

        return new EnvioPreparado(
                doc.getIdDocumentoElectronico(),
                request,
                credenciales,
                null);
    }

    private DocumentoElectronicoResponse registrarResultadoEnvio(Long documentoId, ResultadoEnvioProveedor res) {
        DocumentoElectronico doc = documentos.findByIdForUpdate(documentoId)
                .orElseThrow(() -> new NoSuchElementException("No existe documento electrónico " + documentoId));
        boolean yaEraAceptada = "ACEPTADA".equals(doc.getEstado());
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
            if (!yaEraAceptada) {
                incrementarFacturasEmitidas();
            }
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
        Map<String, TpConfiguracion> tpParams = cargarParametrosTp();
        if (!tpParams.isEmpty() && tieneCredencialesTp(tpParams)) {
            return new VerificacionPreparada(doc.getTascode(), resolverCredencialesDesdeTp(tpParams));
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
        boolean yaEraAceptada = "ACEPTADA".equals(doc.getEstado());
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
            if (!yaEraAceptada) {
                incrementarFacturasEmitidas();
            }
        } else if (res.rechazada()) {
            doc.setEstado("RECHAZADA");
        } else if (res.errorConexion()) {
            doc.setEstado("ERROR_CONEXION");
        }
        doc.setActualizadoEn(ahora);
        return mapearDocumento(documentos.save(doc));
    }

    private Map<String, TpConfiguracion> cargarParametrosTp() {
        if (tpConfiguraciones == null) {
            return Map.of();
        }
        List<TpConfiguracion> activos = tpConfiguraciones.findAllByActivoTrue();
        if (activos == null || activos.isEmpty()) {
            return Map.of();
        }
        Map<String, TpConfiguracion> map = new LinkedHashMap<>();
        for (TpConfiguracion param : activos) {
            if (param.getDescripcionParametro() != null && !param.getDescripcionParametro().isBlank()) {
                map.put(param.getDescripcionParametro().trim(), param);
            }
        }
        return map;
    }

    private Map<String, String> extraerValor1Map(Map<String, TpConfiguracion> tpParams) {
        if (tpParams == null || tpParams.isEmpty()) {
            return Map.of();
        }
        Map<String, String> values = new LinkedHashMap<>();
        for (Map.Entry<String, TpConfiguracion> entry : tpParams.entrySet()) {
            String v1 = entry.getValue().getValor1();
            if (v1 != null && !v1.isBlank()) {
                values.put(entry.getKey(), v1.trim());
            }
        }
        return values;
    }

    private boolean tieneCredencialesTp(Map<String, TpConfiguracion> tpParams) {
        TpConfiguracion datos = tpParams.get(PARAM_DATOS_FACTURACION);
        return datos != null
                && datos.getValor1() != null && !datos.getValor1().isBlank()
                && datos.getValor2() != null && !datos.getValor2().isBlank();
    }

    private CredencialesProveedor resolverCredencialesDesdeTp(Map<String, TpConfiguracion> tpParams) {
        TpConfiguracion datos = tpParams.get(PARAM_DATOS_FACTURACION);
        if (datos == null || datos.getValor1() == null || datos.getValor1().isBlank()
                || datos.getValor2() == null || datos.getValor2().isBlank()) {
            throw new IllegalStateException("Faltan credenciales DATOS_FACTURACION en tp_configuracion");
        }
        String urlApi = valor1(tpParams, PARAM_API_URL, defaultProviderUrl);
        String usuarioApi = datos.getValor1().trim();
        String rawPass = datos.getValor2().trim();
        String clavePlana = rawPass.startsWith("v1:") ? cryptoService.decrypt(rawPass) : rawPass;
        return new CredencialesProveedor(urlApi, usuarioApi, clavePlana);
    }

    private ConfiguracionFacturacionElectronica construirConfigSintetica(
            Map<String, TpConfiguracion> tpParams, String prefijo) {
        ConfiguracionFacturacionElectronica cfg = new ConfiguracionFacturacionElectronica();
        cfg.setProveedor(LaFacturaClient.PROVEEDOR);
        cfg.setPrefijoDefecto(prefijo);
        cfg.setCiudadDefecto(valor1(tpParams, PARAM_CUSTOMER_CITY, "No Reporta"));
        cfg.setCodigoMunicipioDefecto(valor1(tpParams, PARAM_CUSTOMER_SUBENTITY, "11001"));
        cfg.setNotaDefecto(valor1(tpParams, PARAM_NOTE2, null));
        return cfg;
    }

    private ConfiguracionFacturacionResponse construirRespuestaDesdeTp(
            Long empresaId, Map<String, TpConfiguracion> tpParams, Long limitePlan, boolean bloqueadoPorDemo) {
        String prefijo = valor1(tpParams, PARAM_PREFIX, "SETP").toUpperCase();
        String ambiente = valor1(tpParams, PARAM_AMBIENTE,
                "SETP".equalsIgnoreCase(prefijo) ? "PRUEBAS" : "PRODUCCION").toUpperCase();
        boolean tieneCredenciales = tieneCredencialesTp(tpParams);
        boolean habilitadoFlag = parseBoolean(valor1(tpParams, PARAM_HABILITADO, null), true);
        boolean habilitado = tieneCredenciales && habilitadoFlag;
        boolean envioAutomatico = parseBoolean(valor1(tpParams, PARAM_ENVIO_AUTOMATICO, null), true);
        String ciudad = valor1(tpParams, PARAM_CUSTOMER_CITY, "No Reporta");
        String municipio = valor1(tpParams, PARAM_CUSTOMER_SUBENTITY, "11001");
        String nota = valor1(tpParams, PARAM_NOTE2, null);

        Long limite = limitePlan;
        Long emitidas = null;
        Long disponibles = null;
        TpConfiguracion cupo = tpParams.get(PARAM_FACTURAS_DISPONIBLES);
        if (cupo != null) {
            if (limite == null) {
                limite = parseLongSafe(cupo.getValor1(), null);
            }
            emitidas = parseLongSafe(cupo.getValor2(), 0L);
        } else if (limite != null) {
            emitidas = 0L;
        }
        if (limite != null && emitidas != null) {
            disponibles = Math.max(0L, limite - emitidas);
        }

        // Nunca se exponen urlApi ni usuarioApi cuando la parametrización técnica reside en tp_configuracion.
        return new ConfiguracionFacturacionResponse(
                null,
                empresaId,
                LaFacturaClient.PROVEEDOR,
                ambiente,
                null,
                null,
                tieneCredenciales,
                prefijo,
                ciudad,
                municipio,
                nota,
                habilitado,
                envioAutomatico,
                limite,
                emitidas,
                disponibles,
                ORIGEN_TP_CONFIGURACION,
                bloqueadoPorDemo);
    }

    private void guardarParametroTp(String key, String valor1) {
        if (tpConfiguraciones == null) return;
        TpConfiguracion entity = tpConfiguraciones.findByDescripcionParametro(key)
                .orElseGet(() -> {
                    TpConfiguracion nuevo = new TpConfiguracion();
                    nuevo.setDescripcionParametro(key);
                    nuevo.setActivo(Boolean.TRUE);
                    nuevo.setFechaCreacion(LocalDateTime.now());
                    return nuevo;
                });
        entity.setValor1(valor1);
        entity.setActivo(Boolean.TRUE);
        entity.setFechaModificacion(LocalDateTime.now());
        tpConfiguraciones.save(entity);
    }

    private void validarCupoDisponible(Long limitePlan) {
        if (tpConfiguraciones == null) return;
        Optional<TpConfiguracion> cupoOpt = tpConfiguraciones.findByDescripcionParametroForUpdate(PARAM_FACTURAS_DISPONIBLES);
        if (cupoOpt.isEmpty()) return;
        TpConfiguracion cupo = cupoOpt.get();
        Long limite = limitePlan != null ? limitePlan : parseLongSafe(cupo.getValor1(), null);
        Long emitidas = parseLongSafe(cupo.getValor2(), 0L);
        if (limite != null && emitidas != null && emitidas >= limite) {
            throw new IllegalStateException(
                    "Se alcanzó el límite de facturas electrónicas disponibles (" + emitidas + "/" + limite
                            + "). Actualiza tu plan o contacta a soporte para ampliar el cupo.");
        }
    }

    private void incrementarFacturasEmitidas() {
        if (tpConfiguraciones == null) return;
        tpConfiguraciones.findByDescripcionParametroForUpdate(PARAM_FACTURAS_DISPONIBLES).ifPresent(cupo -> {
            long emitidas = parseLongSafe(cupo.getValor2(), 0L);
            cupo.setValor2(String.valueOf(emitidas + 1L));
            cupo.setFechaModificacion(LocalDateTime.now());
            tpConfiguraciones.save(cupo);
        });
    }

    private String valor1(Map<String, TpConfiguracion> tpParams, String key, String fallback) {
        TpConfiguracion param = tpParams.get(key);
        if (param == null || param.getValor1() == null || param.getValor1().isBlank()) {
            return fallback;
        }
        return param.getValor1().trim();
    }

    private boolean parseBoolean(String value, boolean fallback) {
        if (value == null || value.isBlank()) return fallback;
        String norm = value.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(norm) || "1".equals(norm) || "si".equals(norm)) return true;
        if ("false".equals(norm) || "0".equals(norm) || "no".equals(norm)) return false;
        return fallback;
    }

    private Long parseLongSafe(String value, Long fallback) {
        if (value == null || value.isBlank()) return fallback;
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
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
                Boolean.TRUE.equals(c.getEnvioAutomatico()),
                null,
                null,
                null,
                ORIGEN_CONFIGURACION_EMPRESA);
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
