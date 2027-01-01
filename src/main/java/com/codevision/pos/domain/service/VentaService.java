package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.caja.CajaMovimiento;
import com.codevision.pos.domain.entity.caja.CajaSesion;
import com.codevision.pos.domain.entity.catalogo.*;
import com.codevision.pos.domain.entity.organizacion.*;
import com.codevision.pos.domain.entity.pagos.MedioPago;
import com.codevision.pos.domain.entity.pagos.VentaPago;
import com.codevision.pos.domain.entity.terceros.Cliente;
import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import com.codevision.pos.domain.entity.ventas.DetalleVentaImpuesto;
import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import com.codevision.pos.domain.repository.caja.CajaMovimientoRepository;
import com.codevision.pos.domain.repository.caja.CajaSesionRepository;
import com.codevision.pos.domain.repository.catalogo.*;
import com.codevision.pos.domain.repository.organizacion.*;
import com.codevision.pos.domain.repository.pagos.MedioPagoRepository;
import com.codevision.pos.domain.repository.pagos.VentaPagoRepository;
import com.codevision.pos.domain.repository.promociones.PromocionRepository;
import com.codevision.pos.domain.repository.terceros.ClienteRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.repository.ventas.DetalleVentaImpuestoRepository;
import com.codevision.pos.domain.repository.ventas.FacturaVentaRepository;
import com.codevision.pos.domain.service.dto.venta.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@Transactional
public class VentaService {
    private static final BigDecimal ZERO_MONEY = new BigDecimal("0.00");
    private static final Set<String> ESTADOS_FILTRO = Set.of("BORRADOR", "PAGADA", "ANULADA", "DEVOLUCION_PARCIAL", "DEVUELTA");

    private final FacturaVentaRepository facturas;
    private final DetalleFacturaVentaRepository detalles;
    private final DetalleVentaImpuestoRepository detalleImpuestos;
    private final VentaPagoRepository pagos;
    private final MedioPagoRepository mediosPago;
    private final CajaSesionRepository sesionesCaja;
    private final CajaMovimientoRepository movimientosCaja;
    private final EmpresaRepository empresas;
    private final SucursalRepository sucursales;
    private final BodegaRepository bodegas;
    private final ClienteRepository clientes;
    private final UsuarioRepository usuarios;
    private final ProductoRepository productos;
    private final ProductoPresentacionRepository presentaciones;
    private final ProductoPrecioHistorialRepository precios;
    private final ProductoImpuestoRepository productoImpuestos;
    private final CalculadorImpuestos calculadorImpuestos;
    private final InventarioService inventarioService;
    private final NumeracionDocumentoService numeracionService;
    private final PromocionRepository promociones;
    private final EvaluadorPromociones evaluadorPromociones;

    public VentaService(FacturaVentaRepository facturas, DetalleFacturaVentaRepository detalles,
                        DetalleVentaImpuestoRepository detalleImpuestos, VentaPagoRepository pagos,
                        MedioPagoRepository mediosPago, CajaSesionRepository sesionesCaja,
                        CajaMovimientoRepository movimientosCaja, EmpresaRepository empresas,
                        SucursalRepository sucursales, BodegaRepository bodegas, ClienteRepository clientes,
                        UsuarioRepository usuarios, ProductoRepository productos,
                        ProductoPresentacionRepository presentaciones, ProductoPrecioHistorialRepository precios,
                        ProductoImpuestoRepository productoImpuestos, CalculadorImpuestos calculadorImpuestos,
                        InventarioService inventarioService, NumeracionDocumentoService numeracionService) {
        this(facturas, detalles, detalleImpuestos, pagos, mediosPago, sesionesCaja, movimientosCaja,
                empresas, sucursales, bodegas, clientes, usuarios, productos, presentaciones, precios,
                productoImpuestos, calculadorImpuestos, inventarioService, numeracionService, null, null);
    }

    @Autowired
    public VentaService(FacturaVentaRepository facturas, DetalleFacturaVentaRepository detalles,
                        DetalleVentaImpuestoRepository detalleImpuestos, VentaPagoRepository pagos,
                        MedioPagoRepository mediosPago, CajaSesionRepository sesionesCaja,
                        CajaMovimientoRepository movimientosCaja, EmpresaRepository empresas,
                        SucursalRepository sucursales, BodegaRepository bodegas, ClienteRepository clientes,
                        UsuarioRepository usuarios, ProductoRepository productos,
                        ProductoPresentacionRepository presentaciones, ProductoPrecioHistorialRepository precios,
                        ProductoImpuestoRepository productoImpuestos, CalculadorImpuestos calculadorImpuestos,
                        InventarioService inventarioService, NumeracionDocumentoService numeracionService,
                        PromocionRepository promociones, EvaluadorPromociones evaluadorPromociones) {
        this.facturas = facturas; this.detalles = detalles; this.detalleImpuestos = detalleImpuestos; this.pagos = pagos;
        this.mediosPago = mediosPago; this.sesionesCaja = sesionesCaja; this.movimientosCaja = movimientosCaja;
        this.empresas = empresas; this.sucursales = sucursales; this.bodegas = bodegas; this.clientes = clientes;
        this.usuarios = usuarios; this.productos = productos; this.presentaciones = presentaciones; this.precios = precios;
        this.productoImpuestos = productoImpuestos; this.calculadorImpuestos = calculadorImpuestos;
        this.inventarioService = inventarioService; this.numeracionService = numeracionService;
        this.promociones = promociones; this.evaluadorPromociones = evaluadorPromociones;
    }

    @Transactional(readOnly = true)
    public CotizacionVentaResponse cotizarVenta(CotizarVentaRequest request, Long usuarioId) {
        if (request == null || request.empresaId() == null || request.sucursalId() == null || request.bodegaId() == null)
            throw new IllegalArgumentException("Empresa, sucursal y bodega son obligatorias para cotizar");
        if (request.lineas() == null || request.lineas().isEmpty())
            throw new IllegalArgumentException("La cotización debe tener al menos una línea");

        Empresa empresa = empresas.findById(request.empresaId())
                .orElseThrow(() -> new NoSuchElementException("No existe empresa " + request.empresaId()));
        Sucursal sucursal = sucursales.findById(request.sucursalId())
                .orElseThrow(() -> new NoSuchElementException("No existe sucursal " + request.sucursalId()));
        Bodega bodega = bodegas.findById(request.bodegaId())
                .orElseThrow(() -> new NoSuchElementException("No existe bodega " + request.bodegaId()));
        validarOrganizacionActiva(empresa, sucursal, bodega);
        validarUsuarioDeEmpresa(usuarioId, empresa.getIdEmpresa(), true);

        LocalDateTime ahora = LocalDateTime.now();
        BigDecimal qtyTotal = BigDecimal.ZERO;
        BigDecimal subtotalTotal = ZERO_MONEY;
        BigDecimal descuentoTotal = ZERO_MONEY;
        BigDecimal impuestosTotal = ZERO_MONEY;
        BigDecimal total = ZERO_MONEY;
        List<VentaLineaResponse> responseLineas = new ArrayList<>();

        for (VentaLineaRequest requestLinea : request.lineas()) {
            LineaCalculada calc = calcularLinea(empresa.getIdEmpresa(), requestLinea, ahora);
            qtyTotal = qtyTotal.add(calc.cantidadBase());
            subtotalTotal = subtotalTotal.add(calc.bruto());
            descuentoTotal = descuentoTotal.add(calc.descuento());
            impuestosTotal = impuestosTotal.add(calc.taxes().valorTotal());
            total = total.add(calc.totalLinea());
            responseLineas.add(new VentaLineaResponse(
                    null,
                    calc.producto().getIdProducto(),
                    calc.producto().getSku(),
                    calc.producto().getDescripcion(),
                    calc.cantidad(),
                    calc.cantidadBase(),
                    calc.precioUnitario(),
                    calc.descuento(),
                    calc.taxes().valorTotal(),
                    calc.totalLinea()));
        }

        return new CotizacionVentaResponse(
                qtyTotal.setScale(3, RoundingMode.HALF_UP),
                subtotalTotal.setScale(2, RoundingMode.HALF_UP),
                descuentoTotal.setScale(2, RoundingMode.HALF_UP),
                impuestosTotal.setScale(2, RoundingMode.HALF_UP),
                total.setScale(2, RoundingMode.HALF_UP),
                responseLineas);
    }

    public VentaResponse registrarVenta(RegistrarVentaRequest request) {
        validar(request);
        String idempotencyKey = normalizarIdempotencyKey(request.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<FacturaVenta> existente = facturas.findByIdempotencyKey(idempotencyKey);
            if (existente.isPresent()) {
                FacturaVenta prev = existente.get();
                if (!Objects.equals(prev.getSucursal().getEmpresa().getIdEmpresa(), request.empresaId())) {
                    throw new AccessDeniedException("La llave de idempotencia pertenece a otra empresa");
                }
                return mapearRespuestaCompleta(prev);
            }
        }

        Empresa empresa = empresas.findById(request.empresaId())
                .orElseThrow(() -> new NoSuchElementException("No existe empresa " + request.empresaId()));
        Sucursal sucursal = sucursales.findById(request.sucursalId())
                .orElseThrow(() -> new NoSuchElementException("No existe sucursal " + request.sucursalId()));
        Bodega bodega = bodegas.findById(request.bodegaId())
                .orElseThrow(() -> new NoSuchElementException("No existe bodega " + request.bodegaId()));
        validarOrganizacionActiva(empresa, sucursal, bodega);

        String tipoDocumento = (request.tipoDocumento() == null || request.tipoDocumento().isBlank())
                ? "POS"
                : request.tipoDocumento().trim().toUpperCase();
        String consecutivo = (request.consecutivo() == null || request.consecutivo().isBlank())
                ? numeracionService.siguienteConsecutivo(sucursal, tipoDocumento)
                : request.consecutivo().trim();
        if (consecutivo.isEmpty() || consecutivo.length() > 80)
            throw new IllegalArgumentException("Consecutivo requerido (máximo 80 caracteres)");
        if (facturas.existsBySucursal_IdSucursalAndConsecutivo(sucursal.getIdSucursal(), consecutivo))
            throw new IllegalArgumentException("El consecutivo ya existe para la sucursal");

        Cliente cliente = request.clienteId() == null ? null
                : clientes.findById(request.clienteId()).orElseThrow(() -> new NoSuchElementException("No existe cliente " + request.clienteId()));
        if (cliente != null && (!Boolean.TRUE.equals(cliente.getActivo()) || !Objects.equals(cliente.getEmpresa().getIdEmpresa(), empresa.getIdEmpresa())))
            throw new IllegalArgumentException("El cliente debe estar activo y pertenecer a la empresa");

        String docCliente = cliente == null ? request.numeroDocumentoCliente() : cliente.getNumeroDocumento();
        String nombreCliente = cliente == null ? request.nombreClienteSnapshot() : cliente.getNombre();
        if ("FACTURA_ELECTRONICA".equals(tipoDocumento)) {
            if (docCliente == null || docCliente.isBlank()) {
                throw new IllegalArgumentException("La factura electrónica requiere el número de documento del cliente");
            }
            if (nombreCliente == null || nombreCliente.isBlank()) {
                throw new IllegalArgumentException("La factura electrónica requiere el nombre o razón social del cliente");
            }
            if (cliente != null && (cliente.getCorreo() == null || cliente.getCorreo().isBlank() || !cliente.getCorreo().contains("@"))) {
                throw new IllegalArgumentException("La factura electrónica requiere un correo electrónico válido del cliente");
            }
        }

        Usuario usuario = validarUsuarioDeEmpresa(request.usuarioId(), empresa.getIdEmpresa(), false);

        LocalDateTime ahora = LocalDateTime.now();
        FacturaVenta factura = new FacturaVenta();
        factura.setSucursal(sucursal);
        factura.setBodega(bodega);
        factura.setCliente(cliente);
        factura.setConsecutivo(consecutivo);
        factura.setIdempotencyKey(idempotencyKey);
        factura.setTipoDocumento(tipoDocumento);
        factura.setNumeroDocumentoCliente(docCliente);
        factura.setNombreClienteSnapshot(nombreCliente);
        factura.setFechaVenta(ahora);
        factura.setEstado("BORRADOR");
        factura.setUsuario(usuario);
        factura.setCantidadTotal(BigDecimal.ZERO.setScale(3));
        factura.setSubtotal(ZERO_MONEY);
        factura.setDescuentoTotal(ZERO_MONEY);
        factura.setImpuestoTotal(ZERO_MONEY);
        factura.setTotal(ZERO_MONEY);
        facturas.save(factura);

        BigDecimal qtyTotal = BigDecimal.ZERO;
        BigDecimal subtotalTotal = ZERO_MONEY;
        BigDecimal descuentoTotal = ZERO_MONEY;
        BigDecimal impuestosTotal = ZERO_MONEY;
        BigDecimal total = ZERO_MONEY;
        List<VentaLineaResponse> responseLineas = new ArrayList<>();
        List<DetalleFacturaVenta> lineasPersistidas = new ArrayList<>();

        for (VentaLineaRequest requestLinea : request.lineas()) {
            LineaCalculada calc = calcularLinea(empresa.getIdEmpresa(), requestLinea, ahora);

            DetalleFacturaVenta linea = new DetalleFacturaVenta();
            linea.setFacturaVenta(factura);
            linea.setProducto(calc.producto());
            linea.setPresentacion(calc.presentacion());
            linea.setSkuSnapshot(calc.producto().getSku());
            linea.setDescripcionSnapshot(calc.producto().getDescripcion());
            linea.setCantidad(calc.cantidad());
            linea.setFactorABase(calc.factor());
            linea.setCantidadBase(calc.cantidadBase());
            linea.setPrecioUnitario(calc.precioUnitario());
            linea.setDescuento(calc.descuento());
            linea.setSubtotal(calc.bruto());
            linea.setImpuestoTotal(calc.taxes().valorTotal());
            linea.setTotal(calc.totalLinea());
            detalles.save(linea);

            for (CalculadorImpuestos.ImpuestoCalculado tax : calc.taxes().impuestos()) {
                DetalleVentaImpuesto snapshot = new DetalleVentaImpuesto();
                snapshot.setDetalleVenta(linea);
                snapshot.setImpuesto(tax.impuesto());
                snapshot.setCodigoImpuestoSnapshot(tax.impuesto().getCodigo());
                snapshot.setTarifaSnapshot(tax.tasa());
                snapshot.setBaseGravable(tax.base());
                snapshot.setValorImpuesto(tax.valor());
                detalleImpuestos.save(snapshot);
            }

            lineasPersistidas.add(linea);
            qtyTotal = qtyTotal.add(calc.cantidadBase());
            subtotalTotal = subtotalTotal.add(calc.bruto());
            descuentoTotal = descuentoTotal.add(calc.descuento());
            impuestosTotal = impuestosTotal.add(calc.taxes().valorTotal());
            total = total.add(linea.getTotal());
            responseLineas.add(new VentaLineaResponse(
                    linea.getIdDetalleVenta(),
                    calc.producto().getIdProducto(),
                    linea.getSkuSnapshot(),
                    linea.getDescripcionSnapshot(),
                    calc.cantidad(),
                    calc.cantidadBase(),
                    calc.precioUnitario(),
                    calc.descuento(),
                    calc.taxes().valorTotal(),
                    linea.getTotal()));
        }

        factura.setCantidadTotal(qtyTotal.setScale(3, RoundingMode.HALF_UP));
        factura.setSubtotal(subtotalTotal.setScale(2, RoundingMode.HALF_UP));
        factura.setDescuentoTotal(descuentoTotal.setScale(2, RoundingMode.HALF_UP));
        factura.setImpuestoTotal(impuestosTotal.setScale(2, RoundingMode.HALF_UP));
        factura.setTotal(total.setScale(2, RoundingMode.HALF_UP));
        if (factura.getTotal().signum() <= 0) throw new IllegalArgumentException("El total de la venta debe ser mayor que cero");

        // Si no se incluyen pagos, la venta queda en BORRADOR sin descontar inventario
        // hasta que PagoVentaService confirme el total y la pase a PAGADA.
        if (request.pagos() != null && !request.pagos().isEmpty()) {
            List<PagoPreparado> pagosPreparados = prepararPagos(request.pagos(), factura.getTotal());
            BigDecimal efectivo = BigDecimal.ZERO;
            for (PagoPreparado pago : pagosPreparados) {
                VentaPago entidad = new VentaPago();
                entidad.setFacturaVenta(factura);
                entidad.setMedioPago(pago.medio());
                entidad.setValor(pago.request().valor().setScale(2, RoundingMode.HALF_UP));
                entidad.setReferencia(pago.request().referencia());
                entidad.setFechaPago(LocalDateTime.now());
                entidad.setEstado("CONFIRMADO");
                pagos.save(entidad);
                if ("EFECTIVO".equalsIgnoreCase(pago.medio().getCodigo())) efectivo = efectivo.add(entidad.getValor());
            }
            if (efectivo.signum() > 0) {
                if (request.cajaSesionId() == null)
                    throw new IllegalArgumentException("Se requiere una sesión de caja abierta para pagos en efectivo");
                CajaSesion sesion = sesionesCaja.findByIdForUpdate(request.cajaSesionId())
                        .orElseThrow(() -> new NoSuchElementException("No existe sesión de caja " + request.cajaSesionId()));
                if (!"ABIERTA".equals(sesion.getEstado()) || !Objects.equals(sesion.getCaja().getSucursal().getIdSucursal(), sucursal.getIdSucursal()))
                    throw new IllegalArgumentException("La sesión debe estar abierta y pertenecer a la sucursal de la venta");
                if (CajaService.esPendienteCierreDiaAnterior(sesion))
                    throw new IllegalStateException("La sesión de caja #" + sesion.getIdCajaSesion()
                            + " corresponde al " + sesion.getFechaApertura().toLocalDate()
                            + " y requiere cierre diario antes de registrar nuevas ventas.");
                factura.setCajaSesion(sesion);
                CajaMovimiento movimiento = new CajaMovimiento();
                movimiento.setCajaSesion(sesion);
                movimiento.setTipo("VENTA_EFECTIVO");
                movimiento.setConcepto("Venta " + factura.getConsecutivo());
                movimiento.setValor(efectivo.setScale(2, RoundingMode.HALF_UP));
                movimiento.setNaturaleza("ENTRADA");
                movimiento.setDocumentoTipo("VENTA");
                movimiento.setDocumentoId(factura.getIdFacturaVenta());
                movimiento.setUsuario(usuario);
                movimiento.setFechaMovimiento(LocalDateTime.now());
                movimientosCaja.save(movimiento);
            } else if (request.cajaSesionId() != null) {
                CajaSesion sesion = sesionesCaja.findById(request.cajaSesionId())
                        .orElseThrow(() -> new NoSuchElementException("No existe sesión de caja " + request.cajaSesionId()));
                if (!"ABIERTA".equals(sesion.getEstado()) || !Objects.equals(sesion.getCaja().getSucursal().getIdSucursal(), sucursal.getIdSucursal()))
                    throw new IllegalArgumentException("La sesión debe estar abierta y pertenecer a la sucursal de la venta");
                if (CajaService.esPendienteCierreDiaAnterior(sesion))
                    throw new IllegalStateException("La sesión de caja #" + sesion.getIdCajaSesion()
                            + " corresponde al " + sesion.getFechaApertura().toLocalDate()
                            + " y requiere cierre diario antes de registrar nuevas ventas.");
                factura.setCajaSesion(sesion);
            }
            // Bloquear y descontar inventario en orden determinista por productoId para prevenir deadlocks
            lineasPersistidas.sort(Comparator.comparing(d -> d.getProducto().getIdProducto()));
            for (DetalleFacturaVenta linea : lineasPersistidas) {
                inventarioService.registrarSalidaVenta(linea, request.usuarioId());
            }
            factura.setEstado("PAGADA");
        }
        return new VentaResponse(factura.getIdFacturaVenta(), factura.getConsecutivo(), factura.getEstado(), factura.getFechaVenta(),
                factura.getSubtotal(), factura.getDescuentoTotal(), factura.getImpuestoTotal(), factura.getTotal(), responseLineas);
    }

    public VentaResponse anularVenta(Long id, String motivo, Long usuarioId) {
        FacturaVenta factura = facturas.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("No existe venta " + id));
        Usuario actor = exigirUsuarioActivo(usuarioId);
        if (!Objects.equals(actor.getEmpresa().getIdEmpresa(), factura.getSucursal().getEmpresa().getIdEmpresa())) {
            throw new AccessDeniedException("El usuario no puede anular ventas de otra empresa");
        }
        if ("ANULADA".equals(factura.getEstado())) {
            throw new IllegalStateException("La venta ya se encuentra anulada");
        }
        if ("DEVUELTA".equals(factura.getEstado()) || "DEVOLUCION_PARCIAL".equals(factura.getEstado())) {
            throw new IllegalStateException("No se puede anular una venta que ya tiene devoluciones procesadas");
        }
        if (motivo != null && motivo.trim().length() > 220) {
            throw new IllegalArgumentException("El motivo de anulación supera 220 caracteres");
        }

        if ("PAGADA".equals(factura.getEstado())) {
            List<DetalleFacturaVenta> lineas = new ArrayList<>(detalles.findAllByFacturaVenta_IdFacturaVenta(id));
            lineas.sort(Comparator.comparing(d -> d.getProducto().getIdProducto()));
            for (DetalleFacturaVenta linea : lineas) {
                inventarioService.reintegrarSalidaVenta(linea, usuarioId, motivo);
            }

            List<VentaPago> pagosVenta = pagos.findAllByFacturaVenta_IdFacturaVenta(id);
            BigDecimal efectivoReversado = BigDecimal.ZERO;
            for (VentaPago pago : pagosVenta) {
                if ("CONFIRMADO".equals(pago.getEstado()) || "REGISTRADO".equals(pago.getEstado())) {
                    if ("CONFIRMADO".equals(pago.getEstado())
                            && "EFECTIVO".equalsIgnoreCase(pago.getMedioPago().getCodigo())) {
                        efectivoReversado = efectivoReversado.add(pago.getValor());
                    }
                    pago.setEstado("REVERSADO");
                    pagos.save(pago);
                }
            }

            if (efectivoReversado.signum() > 0 && factura.getCajaSesion() != null) {
                CajaSesion sesion = sesionesCaja.findByIdForUpdate(factura.getCajaSesion().getIdCajaSesion())
                        .orElseThrow(() -> new NoSuchElementException("No existe sesión de caja asociada a la venta"));
                if (!"ABIERTA".equals(sesion.getEstado())) {
                    throw new IllegalStateException("No se puede anular una venta en efectivo cuya sesión de caja ya está cerrada");
                }
                CajaMovimiento reversa = new CajaMovimiento();
                reversa.setCajaSesion(sesion);
                reversa.setTipo("DEVOLUCION");
                reversa.setConcepto(construirConceptoAnulacion(factura.getConsecutivo(), motivo));
                reversa.setValor(efectivoReversado.setScale(2, RoundingMode.HALF_UP));
                reversa.setNaturaleza("SALIDA");
                reversa.setDocumentoTipo("ANULACION_VENTA");
                reversa.setDocumentoId(factura.getIdFacturaVenta());
                reversa.setUsuario(actor);
                reversa.setFechaMovimiento(LocalDateTime.now());
                movimientosCaja.save(reversa);
            }
        }

        factura.setEstado("ANULADA");
        facturas.save(factura);
        return mapearRespuestaCompleta(factura);
    }

    @Transactional(readOnly = true)
    public Page<VentaResumenResponse> listar(Long sucursalId, String estado, String q,
                                             LocalDateTime desde, LocalDateTime hasta,
                                             Pageable pageable, Long usuarioId) {
        Usuario actor = exigirUsuarioActivo(usuarioId);
        Long empresaId = actor.getEmpresa().getIdEmpresa();
        if (sucursalId != null) {
            Sucursal sucursal = sucursales.findById(sucursalId)
                    .orElseThrow(() -> new NoSuchElementException("No existe sucursal " + sucursalId));
            if (!Objects.equals(sucursal.getEmpresa().getIdEmpresa(), empresaId)) {
                throw new AccessDeniedException("La sucursal no pertenece a la empresa del usuario");
            }
        }
        String estadoNorm = (estado == null || estado.isBlank()) ? null : estado.trim().toUpperCase();
        if (estadoNorm != null && !ESTADOS_FILTRO.contains(estadoNorm)) {
            throw new IllegalArgumentException("Estado de venta inválido: " + estadoNorm);
        }
        if (desde != null && hasta != null && hasta.isBefore(desde)) {
            throw new IllegalArgumentException("La fecha final no puede ser anterior a la fecha inicial");
        }
        String queryNorm = (q == null || q.isBlank()) ? null : q.trim();
        return facturas.buscarPorEmpresa(empresaId, sucursalId, estadoNorm, queryNorm, desde, hasta, pageable)
                .map(f -> new VentaResumenResponse(
                        f.getIdFacturaVenta(),
                        f.getSucursal().getIdSucursal(),
                        f.getCajaSesion() == null ? null : f.getCajaSesion().getIdCajaSesion(),
                        f.getConsecutivo(),
                        f.getTipoDocumento(),
                        f.getEstado(),
                        f.getFechaVenta(),
                        f.getNombreClienteSnapshot(),
                        f.getNumeroDocumentoCliente(),
                        f.getSubtotal(),
                        f.getDescuentoTotal(),
                        f.getImpuestoTotal(),
                        f.getTotal()));
    }

    @Transactional(readOnly = true)
    public VentaResponse consultar(Long id, Long usuarioId) {
        FacturaVenta factura = facturas.findById(id).orElseThrow(() -> new NoSuchElementException("No existe venta " + id));
        Usuario usuario = exigirUsuarioActivo(usuarioId);
        if (!Objects.equals(usuario.getEmpresa().getIdEmpresa(), factura.getBodega().getSucursal().getEmpresa().getIdEmpresa()))
            throw new AccessDeniedException("El usuario no puede consultar ventas de otra empresa");
        return mapearRespuestaCompleta(factura);
    }

    private LineaCalculada calcularLinea(Long empresaId, VentaLineaRequest requestLinea, LocalDateTime fechaReferencia) {
        if (requestLinea == null || requestLinea.productoId() == null || requestLinea.cantidad() == null || requestLinea.cantidad().signum() <= 0)
            throw new IllegalArgumentException("Cada línea requiere producto y cantidad positiva");
        Producto producto = productos.findById(requestLinea.productoId())
                .orElseThrow(() -> new NoSuchElementException("No existe producto " + requestLinea.productoId()));
        if (!Boolean.TRUE.equals(producto.getActivo()))
            throw new IllegalArgumentException("Producto inactivo: " + producto.getSku());

        ProductoPresentacion presentacion = null;
        BigDecimal factor = BigDecimal.ONE;
        if (requestLinea.presentacionId() != null) {
            presentacion = presentaciones.findByIdPresentacionAndProducto_IdProducto(requestLinea.presentacionId(), producto.getIdProducto())
                    .orElseThrow(() -> new IllegalArgumentException("La presentación no pertenece al producto"));
            if (!Boolean.TRUE.equals(presentacion.getActivo()) || !Boolean.TRUE.equals(presentacion.getPermiteVenta()))
                throw new IllegalArgumentException("La presentación no está habilitada para venta");
            factor = presentacion.getFactorABase();
        }

        BigDecimal cantidad = requestLinea.cantidad().setScale(3, RoundingMode.HALF_UP);
        BigDecimal cantidadBase = cantidad.multiply(factor).setScale(3, RoundingMode.HALF_UP);
        if (cantidad.signum() <= 0 || cantidadBase.signum() <= 0)
            throw new IllegalArgumentException("La cantidad debe ser al menos 0.001");
        if (!Boolean.TRUE.equals(producto.getPermiteFraccion()) && cantidadBase.stripTrailingZeros().scale() > 0)
            throw new IllegalArgumentException("El producto no permite fracciones: " + producto.getSku());

        ProductoPrecioHistorial precio = precios.findVigentes(producto.getIdProducto(), fechaReferencia).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("El producto no tiene precio vigente: " + producto.getSku()));
        BigDecimal bruto = cantidadBase.multiply(precio.getPrecioVenta()).setScale(2, RoundingMode.HALF_UP);
        if (presentacion != null && presentacion.getDescuentoVolumenPct() != null
                && presentacion.getDescuentoVolumenPct().signum() > 0) {
            BigDecimal factorDescuento = BigDecimal.ONE.subtract(
                    presentacion.getDescuentoVolumenPct().divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
            bruto = bruto.multiply(factorDescuento).setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal descuentoManual = dinero(requestLinea.descuento());
        if (descuentoManual.signum() < 0) throw new IllegalArgumentException("El descuento no puede ser negativo");
        if (descuentoManual.compareTo(bruto) > 0) throw new IllegalArgumentException("El descuento supera el valor de la línea");

        BigDecimal descuentoPromocion = ZERO_MONEY;
        if (promociones != null && evaluadorPromociones != null && empresaId != null) {
            var vigentes = promociones.findVigentesParaProducto(empresaId, producto.getIdProducto(), fechaReferencia);
            descuentoPromocion = evaluadorPromociones
                    .evaluarMejor(vigentes, cantidadBase, precio.getPrecioVenta(), bruto)
                    .descuento();
        }
        BigDecimal descuento = descuentoManual.add(descuentoPromocion).min(bruto).setScale(2, RoundingMode.HALF_UP);

        BigDecimal baseGravable = bruto.subtract(descuento);
        CalculadorImpuestos.Resultado taxes = calculadorImpuestos.calcular(
                baseGravable, cantidadBase, productoImpuestos.findAllByIdProductoAndActivoTrue(producto.getIdProducto()));
        BigDecimal totalLinea = baseGravable.add(taxes.valorIncremental()).setScale(2, RoundingMode.HALF_UP);

        return new LineaCalculada(producto, presentacion, cantidad, factor, cantidadBase, precio.getPrecioVenta(), bruto, descuento, taxes, totalLinea);
    }

    private List<PagoPreparado> prepararPagos(List<VentaPagoRequest> solicitudes, BigDecimal total) {
        if (solicitudes == null || solicitudes.isEmpty()) throw new IllegalArgumentException("La venta requiere al menos un medio de pago");
        List<PagoPreparado> pagosPreparados = new ArrayList<>();
        BigDecimal suma = BigDecimal.ZERO;
        for (VentaPagoRequest request : solicitudes) {
            if (request == null || request.medioPagoId() == null || request.valor() == null || request.valor().signum() <= 0)
                throw new IllegalArgumentException("Cada pago requiere medio y valor positivo");
            MedioPago medio = mediosPago.findById(request.medioPagoId())
                    .orElseThrow(() -> new NoSuchElementException("No existe medio de pago " + request.medioPagoId()));
            if (!Boolean.TRUE.equals(medio.getActivo())) throw new IllegalArgumentException("Medio de pago inactivo: " + medio.getCodigo());
            if (Boolean.TRUE.equals(medio.getRequiereReferencia()) && (request.referencia() == null || request.referencia().isBlank()))
                throw new IllegalArgumentException("El medio " + medio.getCodigo() + " requiere referencia");
            if (request.referencia() != null && request.referencia().length() > 120)
                throw new IllegalArgumentException("La referencia supera 120 caracteres");
            BigDecimal valor = request.valor().setScale(2, RoundingMode.HALF_UP);
            if (valor.signum() <= 0) throw new IllegalArgumentException("El pago debe ser mayor que un centavo");
            suma = suma.add(valor);
            pagosPreparados.add(new PagoPreparado(request, medio));
        }
        if (suma.compareTo(total) != 0) throw new IllegalArgumentException("Los pagos deben sumar exactamente el total de la venta");
        return pagosPreparados;
    }

    private void validar(RegistrarVentaRequest r) {
        if (r == null || r.empresaId() == null || r.sucursalId() == null || r.bodegaId() == null)
            throw new IllegalArgumentException("Empresa, sucursal y bodega son obligatorias");
        if (r.consecutivo() != null && r.consecutivo().trim().length() > 80)
            throw new IllegalArgumentException("El consecutivo supera 80 caracteres");
        if (r.lineas() == null || r.lineas().isEmpty()) throw new IllegalArgumentException("La venta debe tener al menos una línea");
        if (r.tipoDocumento() != null && r.tipoDocumento().length() > 30) throw new IllegalArgumentException("El tipo de documento supera 30 caracteres");
        if (r.numeroDocumentoCliente() != null && r.numeroDocumentoCliente().length() > 30) throw new IllegalArgumentException("El documento de cliente supera 30 caracteres");
        if (r.nombreClienteSnapshot() != null && r.nombreClienteSnapshot().length() > 180) throw new IllegalArgumentException("El nombre del cliente supera 180 caracteres");
    }

    private void validarOrganizacionActiva(Empresa empresa, Sucursal sucursal, Bodega bodega) {
        if (!Boolean.TRUE.equals(empresa.getActivo()) || !Boolean.TRUE.equals(sucursal.getActivo()) || !Boolean.TRUE.equals(bodega.getActivo())
                || !Objects.equals(sucursal.getEmpresa().getIdEmpresa(), empresa.getIdEmpresa())
                || !Objects.equals(bodega.getSucursal().getIdSucursal(), sucursal.getIdSucursal()))
            throw new IllegalArgumentException("Empresa, sucursal y bodega deben estar activas y relacionadas");
    }

    private Usuario validarUsuarioDeEmpresa(Long usuarioId, Long empresaId, boolean obligatorio) {
        if (usuarioId == null) {
            if (obligatorio) throw new AccessDeniedException("Se requiere un usuario autenticado");
            return null;
        }
        Usuario usuario = usuarios.findById(usuarioId).orElseThrow(() -> new NoSuchElementException("No existe usuario " + usuarioId));
        if (!Boolean.TRUE.equals(usuario.getActivo()) || !Objects.equals(usuario.getEmpresa().getIdEmpresa(), empresaId))
            throw new IllegalArgumentException("El usuario debe estar activo y pertenecer a la empresa");
        return usuario;
    }

    private Usuario exigirUsuarioActivo(Long usuarioId) {
        if (usuarioId == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario usuario = usuarios.findById(usuarioId).orElseThrow(() -> new NoSuchElementException("No existe usuario " + usuarioId));
        if (!Boolean.TRUE.equals(usuario.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return usuario;
    }

    private VentaResponse mapearRespuestaCompleta(FacturaVenta factura) {
        List<VentaLineaResponse> lineas = detalles.findAllByFacturaVenta_IdFacturaVenta(factura.getIdFacturaVenta()).stream()
                .map(d -> new VentaLineaResponse(
                        d.getIdDetalleVenta(),
                        d.getProducto().getIdProducto(),
                        d.getSkuSnapshot(),
                        d.getDescripcionSnapshot(),
                        d.getCantidad(),
                        d.getCantidadBase(),
                        d.getPrecioUnitario(),
                        d.getDescuento(),
                        d.getImpuestoTotal(),
                        d.getTotal()))
                .toList();
        return new VentaResponse(
                factura.getIdFacturaVenta(),
                factura.getConsecutivo(),
                factura.getEstado(),
                factura.getFechaVenta(),
                factura.getSubtotal(),
                factura.getDescuentoTotal(),
                factura.getImpuestoTotal(),
                factura.getTotal(),
                lineas);
    }

    private String normalizarIdempotencyKey(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        if (trimmed.length() > 64) {
            throw new IllegalArgumentException("La llave de idempotencia supera 64 caracteres");
        }
        return trimmed;
    }

    private String construirConceptoAnulacion(String consecutivo, String motivo) {
        String base = "Anulación venta " + consecutivo + (motivo == null || motivo.isBlank() ? "" : " - " + motivo.trim());
        return base.length() > 150 ? base.substring(0, 150) : base;
    }

    private BigDecimal dinero(BigDecimal valor) { return valor == null ? ZERO_MONEY : valor.setScale(2, RoundingMode.HALF_UP); }

    private record PagoPreparado(VentaPagoRequest request, MedioPago medio) { }

    private record LineaCalculada(
            Producto producto,
            ProductoPresentacion presentacion,
            BigDecimal cantidad,
            BigDecimal factor,
            BigDecimal cantidadBase,
            BigDecimal precioUnitario,
            BigDecimal bruto,
            BigDecimal descuento,
            CalculadorImpuestos.Resultado taxes,
            BigDecimal totalLinea) { }
}
