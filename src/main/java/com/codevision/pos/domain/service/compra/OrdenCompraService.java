package com.codevision.pos.domain.service.compra;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoPresentacion;
import com.codevision.pos.domain.entity.compras.DetalleOrdenCompra;
import com.codevision.pos.domain.entity.compras.FacturaCompra;
import com.codevision.pos.domain.entity.compras.OrdenCompra;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.catalogo.ProductoPresentacionRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.compras.DetalleOrdenCompraRepository;
import com.codevision.pos.domain.repository.compras.FacturaCompraRepository;
import com.codevision.pos.domain.repository.compras.OrdenCompraRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.CompraService;
import com.codevision.pos.domain.service.dto.compra.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class OrdenCompraService {

    private static final BigDecimal ZERO_QTY = new BigDecimal("0.000");
    private static final BigDecimal ZERO_MONEY = new BigDecimal("0.00");
    private static final BigDecimal ONE_FACTOR = new BigDecimal("1.000000");
    private static final DateTimeFormatter DOC_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final OrdenCompraRepository ordenCompraRepository;
    private final DetalleOrdenCompraRepository detalleRepository;
    private final BodegaRepository bodegaRepository;
    private final ProveedorRepository proveedorRepository;
    private final ProductoRepository productoRepository;
    private final ProductoPresentacionRepository presentacionRepository;
    private final UsuarioRepository usuarioRepository;
    private final FacturaCompraRepository facturaCompraRepository;
    private final CompraService compraService;

    public OrdenCompraService(OrdenCompraRepository ordenCompraRepository,
                              DetalleOrdenCompraRepository detalleRepository,
                              BodegaRepository bodegaRepository,
                              ProveedorRepository proveedorRepository,
                              ProductoRepository productoRepository,
                              ProductoPresentacionRepository presentacionRepository,
                              UsuarioRepository usuarioRepository,
                              FacturaCompraRepository facturaCompraRepository,
                              CompraService compraService) {
        this.ordenCompraRepository = ordenCompraRepository;
        this.detalleRepository = detalleRepository;
        this.bodegaRepository = bodegaRepository;
        this.proveedorRepository = proveedorRepository;
        this.productoRepository = productoRepository;
        this.presentacionRepository = presentacionRepository;
        this.usuarioRepository = usuarioRepository;
        this.facturaCompraRepository = facturaCompraRepository;
        this.compraService = compraService;
    }

    @Transactional(readOnly = true)
    public Page<OrdenCompraResumenResponse> listar(Long bodegaId,
                                                   Long proveedorId,
                                                   String estado,
                                                   String q,
                                                   Pageable pageable,
                                                   Long usuarioId) {
        Usuario actor = validarUsuario(usuarioId);
        String estadoNorm = (estado == null || estado.isBlank()) ? null : estado.trim().toUpperCase(Locale.ROOT);
        String query = (q == null || q.isBlank()) ? null : q.trim();
        return ordenCompraRepository.buscar(
                actor.getEmpresa().getIdEmpresa(),
                bodegaId,
                proveedorId,
                estadoNorm,
                query,
                pageable
        ).map(this::toResumen);
    }

    @Transactional(readOnly = true)
    public OrdenCompraResponse consultar(Long id, Long usuarioId) {
        Usuario actor = validarUsuario(usuarioId);
        OrdenCompra oc = obtenerYValidarEmpresa(id, actor.getEmpresa().getIdEmpresa(), false);
        return toResponse(oc, detalleRepository.findAllByOrdenCompraId(oc.getIdOrdenCompra()));
    }

    @Transactional
    public OrdenCompraResponse crear(OrdenCompraRequest request, Long usuarioId) {
        if (request == null || request.bodegaId() == null || request.proveedorId() == null) {
            throw new IllegalArgumentException("La bodega y el proveedor son obligatorios");
        }
        if (request.lineas() == null || request.lineas().isEmpty()) {
            throw new IllegalArgumentException("La orden de compra debe tener al menos una línea");
        }

        Usuario actor = validarUsuario(usuarioId);
        Bodega bodega = bodegaRepository.findById(request.bodegaId())
                .orElseThrow(() -> new NoSuchElementException("Bodega no encontrada: " + request.bodegaId()));
        if (!Objects.equals(actor.getEmpresa().getIdEmpresa(), bodega.getSucursal().getEmpresa().getIdEmpresa())) {
            throw new AccessDeniedException("La bodega no pertenece a la empresa del usuario");
        }
        Proveedor proveedor = proveedorRepository.findById(request.proveedorId())
                .orElseThrow(() -> new NoSuchElementException("Proveedor no encontrado: " + request.proveedorId()));

        LocalDate hoy = LocalDate.now();
        if (request.fechaEsperada() != null && request.fechaEsperada().isBefore(hoy)) {
            throw new IllegalArgumentException("La fecha esperada de entrega no puede ser anterior a hoy");
        }

        OrdenCompra oc = new OrdenCompra();
        oc.setEmpresa(actor.getEmpresa());
        oc.setSucursal(bodega.getSucursal());
        oc.setBodega(bodega);
        oc.setProveedor(proveedor);
        oc.setNumeroOrden("OC-" + LocalDateTime.now().format(DOC_TS) + "-" + String.format("%03d", (int) (Math.random() * 900) + 100));
        oc.setEstado("BORRADOR");
        oc.setFechaEmision(hoy);
        oc.setFechaEsperada(request.fechaEsperada());
        oc.setObservacion(truncar(request.observacion(), 250));
        oc.setUsuarioCrea(actor);
        oc.setCreadoEn(LocalDateTime.now());
        oc.setSubtotal(ZERO_MONEY);
        oc.setTotal(ZERO_MONEY);
        oc = ordenCompraRepository.save(oc);

        BigDecimal total = ZERO_MONEY;
        List<DetalleOrdenCompra> detalles = new ArrayList<>();
        for (OrdenCompraRequest.Linea reqLinea : request.lineas()) {
            if (reqLinea.productoId() == null) {
                throw new IllegalArgumentException("Todas las líneas deben incluir producto");
            }
            if (reqLinea.cantidadOrdenada() == null || reqLinea.cantidadOrdenada().signum() <= 0) {
                throw new IllegalArgumentException("La cantidad ordenada debe ser mayor que cero");
            }
            BigDecimal costo = reqLinea.costoUnitarioEstimado() == null
                    ? BigDecimal.ZERO
                    : reqLinea.costoUnitarioEstimado();
            if (costo.signum() < 0) {
                throw new IllegalArgumentException("El costo estimado no puede ser negativo");
            }

            Producto producto = productoRepository.findById(reqLinea.productoId())
                    .orElseThrow(() -> new NoSuchElementException("Producto no encontrado: " + reqLinea.productoId()));
            if (Boolean.TRUE.equals(producto.getEsCompuesto())) {
                throw new IllegalArgumentException("No se pueden ordenar productos compuestos directamente: " + producto.getSku());
            }

            ProductoPresentacion pres = null;
            BigDecimal factor = ONE_FACTOR;
            if (reqLinea.presentacionId() != null) {
                pres = presentacionRepository.findByIdPresentacionAndProducto_IdProducto(
                                reqLinea.presentacionId(), producto.getIdProducto())
                        .orElseThrow(() -> new IllegalArgumentException("Presentación inválida para el producto " + producto.getSku()));
                if (pres.getFactorABase() != null && pres.getFactorABase().signum() > 0) {
                    factor = pres.getFactorABase().setScale(6, RoundingMode.HALF_UP);
                }
            }

            BigDecimal qty = reqLinea.cantidadOrdenada().setScale(3, RoundingMode.HALF_UP);
            BigDecimal costoScaled = costo.setScale(4, RoundingMode.HALF_UP);
            BigDecimal subtotalLinea = qty.multiply(costoScaled).setScale(2, RoundingMode.HALF_UP);

            DetalleOrdenCompra det = new DetalleOrdenCompra();
            det.setOrdenCompra(oc);
            det.setProducto(producto);
            det.setPresentacion(pres);
            det.setFactorABase(factor);
            det.setCantidadOrdenada(qty);
            det.setCantidadRecibida(ZERO_QTY);
            det.setCostoUnitarioEstimado(costoScaled);
            det.setSubtotal(subtotalLinea);
            det.setOrigenSugerido(Boolean.TRUE.equals(reqLinea.origenSugerido()));
            detalles.add(det);
            total = total.add(subtotalLinea);
        }

        detalleRepository.saveAll(detalles);
        oc.setSubtotal(total);
        oc.setTotal(total);
        ordenCompraRepository.save(oc);

        return toResponse(oc, detalles);
    }

    @Transactional
    public CrearOrdenesSugeridoResponse crearDesdeSugerido(CrearBorradoresSugeridoRequest request, Long usuarioId) {
        if (request == null || request.bodegaId() == null) {
            throw new IllegalArgumentException("La bodega es obligatoria");
        }
        if (request.lineas() == null || request.lineas().isEmpty()) {
            throw new IllegalArgumentException("Debes seleccionar al menos un producto");
        }

        Map<Long, List<CrearBorradoresSugeridoRequest.Linea>> porProveedor = new LinkedHashMap<>();
        for (CrearBorradoresSugeridoRequest.Linea l : request.lineas()) {
            if (l.proveedorId() == null) {
                throw new IllegalArgumentException("Todas las líneas seleccionadas deben tener proveedor");
            }
            porProveedor.computeIfAbsent(l.proveedorId(), k -> new ArrayList<>()).add(l);
        }

        List<OrdenCompraResponse> creadas = new ArrayList<>();
        for (Map.Entry<Long, List<CrearBorradoresSugeridoRequest.Linea>> entry : porProveedor.entrySet()) {
            List<OrdenCompraRequest.Linea> lineas = entry.getValue().stream()
                    .map(l -> new OrdenCompraRequest.Linea(
                            l.productoId(),
                            l.presentacionId(),
                            l.cantidadPresentacion(),
                            l.costoUnitarioPresentacion(),
                            Boolean.TRUE
                    ))
                    .toList();

            String obs = (request.observacion() == null || request.observacion().isBlank())
                    ? "Generada desde Sugerido de Compras"
                    : request.observacion().trim();

            creadas.add(crear(new OrdenCompraRequest(
                    request.bodegaId(),
                    entry.getKey(),
                    null,
                    obs,
                    lineas
            ), usuarioId));
        }

        return new CrearOrdenesSugeridoResponse(creadas.size(), creadas);
    }

    @Transactional
    public OrdenCompraResponse aprobar(Long id, Long usuarioId) {
        Usuario actor = validarUsuario(usuarioId);
        OrdenCompra oc = obtenerYValidarEmpresa(id, actor.getEmpresa().getIdEmpresa(), true);
        if (!"BORRADOR".equals(oc.getEstado())) {
            throw new IllegalStateException("Solo se pueden aprobar órdenes en estado BORRADOR");
        }
        oc.setEstado("APROBADA");
        oc.setUsuarioAprueba(actor);
        oc.setFechaAprobacion(LocalDateTime.now());
        oc.setActualizadoEn(LocalDateTime.now());
        ordenCompraRepository.save(oc);
        return toResponse(oc, detalleRepository.findAllByOrdenCompraId(oc.getIdOrdenCompra()));
    }

    @Transactional
    public OrdenCompraResponse marcarEnviada(Long id, Long usuarioId) {
        Usuario actor = validarUsuario(usuarioId);
        OrdenCompra oc = obtenerYValidarEmpresa(id, actor.getEmpresa().getIdEmpresa(), true);
        if (!"APROBADA".equals(oc.getEstado())) {
            throw new IllegalStateException("Solo se pueden marcar como enviadas órdenes en estado APROBADA");
        }
        oc.setEstado("ENVIADA");
        oc.setFechaEnvio(LocalDateTime.now());
        oc.setActualizadoEn(LocalDateTime.now());
        ordenCompraRepository.save(oc);
        return toResponse(oc, detalleRepository.findAllByOrdenCompraId(oc.getIdOrdenCompra()));
    }

    @Transactional
    public OrdenCompraResponse registrarRecepcion(Long id, RegistrarRecepcionOrdenRequest request, Long usuarioId) {
        if (request == null || request.lineas() == null || request.lineas().isEmpty()) {
            throw new IllegalArgumentException("Debes indicar al menos una línea recibida");
        }
        Usuario actor = validarUsuario(usuarioId);
        OrdenCompra oc = obtenerYValidarEmpresa(id, actor.getEmpresa().getIdEmpresa(), true);
        if (!Set.of("APROBADA", "ENVIADA", "RECIBIDA_PARCIAL").contains(oc.getEstado())) {
            throw new IllegalStateException("La orden no admite recepción en estado " + oc.getEstado());
        }

        List<DetalleOrdenCompra> detalles = detalleRepository.findAllByOrdenCompraId(oc.getIdOrdenCompra());
        Map<Long, DetalleOrdenCompra> detMap = new HashMap<>();
        for (DetalleOrdenCompra d : detalles) {
            detMap.put(d.getIdDetalleOrdenCompra(), d);
        }

        boolean huboCambio = false;
        for (RegistrarRecepcionOrdenRequest.LineaRecepcion l : request.lineas()) {
            if (l.cantidadRecibidaAhora() == null || l.cantidadRecibidaAhora().signum() <= 0) {
                continue;
            }
            DetalleOrdenCompra det = detMap.get(l.detalleOrdenCompraId());
            if (det == null) {
                throw new IllegalArgumentException("La línea no pertenece a la orden de compra: " + l.detalleOrdenCompraId());
            }
            BigDecimal nuevaRecibida = det.getCantidadRecibida().add(l.cantidadRecibidaAhora())
                    .setScale(3, RoundingMode.HALF_UP);
            if (nuevaRecibida.compareTo(det.getCantidadOrdenada()) > 0) {
                throw new IllegalArgumentException("La cantidad recibida supera la ordenada para el producto " + det.getProducto().getSku());
            }
            det.setCantidadRecibida(nuevaRecibida);
            huboCambio = true;
        }

        if (!huboCambio) {
            throw new IllegalArgumentException("Debes ingresar una cantidad recibida mayor que cero");
        }

        detalleRepository.saveAll(detalles);
        boolean completa = detalles.stream()
                .allMatch(d -> d.getCantidadRecibida().compareTo(d.getCantidadOrdenada()) >= 0);
        oc.setEstado(completa ? "RECIBIDA_TOTAL" : "RECIBIDA_PARCIAL");
        oc.setActualizadoEn(LocalDateTime.now());
        ordenCompraRepository.save(oc);

        return toResponse(oc, detalles);
    }

    @Transactional
    public OrdenCompraResponse cancelar(Long id, Long usuarioId) {
        Usuario actor = validarUsuario(usuarioId);
        OrdenCompra oc = obtenerYValidarEmpresa(id, actor.getEmpresa().getIdEmpresa(), true);
        if (!Set.of("BORRADOR", "APROBADA", "ENVIADA").contains(oc.getEstado())) {
            throw new IllegalStateException("No se puede cancelar una orden en estado " + oc.getEstado());
        }
        oc.setEstado("CANCELADA");
        oc.setActualizadoEn(LocalDateTime.now());
        ordenCompraRepository.save(oc);
        return toResponse(oc, detalleRepository.findAllByOrdenCompraId(oc.getIdOrdenCompra()));
    }

    @Transactional
    public CompraResponse generarBorradorCompra(Long id, Long usuarioId) {
        Usuario actor = validarUsuario(usuarioId);
        OrdenCompra oc = obtenerYValidarEmpresa(id, actor.getEmpresa().getIdEmpresa(), true);
        if (Set.of("CANCELADA", "BORRADOR").contains(oc.getEstado())) {
            throw new IllegalStateException("Aprueba la orden antes de convertirla en factura de compra");
        }

        List<DetalleOrdenCompra> detalles = detalleRepository.findAllByOrdenCompraId(oc.getIdOrdenCompra());
        List<CompraLineaRequest> lineas = detalles.stream()
                .map(d -> {
                    BigDecimal qty = d.getCantidadRecibida().signum() > 0
                            ? d.getCantidadRecibida()
                            : d.getCantidadOrdenada();
                    return new CompraLineaRequest(
                            d.getProducto().getIdProducto(),
                            d.getPresentacion() != null ? d.getPresentacion().getIdPresentacion() : null,
                            qty,
                            d.getCostoUnitarioEstimado(),
                            ZERO_MONEY
                    );
                })
                .toList();

        CompraRequest req = new CompraRequest(
                oc.getEmpresa().getIdEmpresa(),
                oc.getSucursal().getIdSucursal(),
                oc.getProveedor().getIdProveedor(),
                "FAC-" + oc.getNumeroOrden(),
                LocalDate.now(),
                null,
                truncar("Originada desde Orden de Compra " + oc.getNumeroOrden(), 250),
                actor.getIdUsuario(),
                lineas
        );
        CompraResponse borrador = compraService.crearBorrador(req);

        // Enlazar trazabilidad OC -> FacturaCompra
        FacturaCompra fc = facturaCompraRepository.findById(borrador.id()).orElse(null);
        if (fc != null) {
            fc.setOrdenCompra(oc);
            facturaCompraRepository.save(fc);
        }
        return borrador;
    }

    private OrdenCompra obtenerYValidarEmpresa(Long id, Long empresaId, boolean forUpdate) {
        Optional<OrdenCompra> opt = forUpdate
                ? ordenCompraRepository.findByIdForUpdate(id)
                : ordenCompraRepository.findById(id);
        OrdenCompra oc = opt.orElseThrow(() -> new NoSuchElementException("Orden de compra no encontrada: " + id));
        if (!Objects.equals(oc.getEmpresa().getIdEmpresa(), empresaId)) {
            throw new AccessDeniedException("La orden de compra no pertenece a la empresa del usuario");
        }
        return oc;
    }

    private Usuario validarUsuario(Long usuarioId) {
        if (usuarioId == null) {
            throw new AccessDeniedException("Usuario autenticado requerido");
        }
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado: " + usuarioId));
    }

    private OrdenCompraResumenResponse toResumen(OrdenCompra oc) {
        return new OrdenCompraResumenResponse(
                oc.getIdOrdenCompra(),
                oc.getNumeroOrden(),
                oc.getBodega().getIdBodega(),
                oc.getBodega().getNombre(),
                oc.getSucursal().getIdSucursal(),
                oc.getProveedor().getIdProveedor(),
                oc.getProveedor().getRazonSocial(),
                oc.getEstado(),
                oc.getFechaEmision(),
                oc.getFechaEsperada(),
                oc.getSubtotal(),
                oc.getTotal(),
                oc.getCreadoEn()
        );
    }

    private OrdenCompraResponse toResponse(OrdenCompra oc, List<DetalleOrdenCompra> detalles) {
        List<OrdenCompraResponse.LineaResponse> lineas = detalles.stream()
                .map(d -> new OrdenCompraResponse.LineaResponse(
                        d.getIdDetalleOrdenCompra(),
                        d.getProducto().getIdProducto(),
                        d.getProducto().getSku(),
                        d.getProducto().getDescripcion(),
                        d.getPresentacion() != null ? d.getPresentacion().getIdPresentacion() : null,
                        d.getPresentacion() != null ? d.getPresentacion().getNombre() : "Unidad base",
                        d.getFactorABase(),
                        d.getCantidadOrdenada(),
                        d.getCantidadRecibida(),
                        d.getCantidadOrdenada().subtract(d.getCantidadRecibida()).max(ZERO_QTY),
                        d.getCostoUnitarioEstimado(),
                        d.getSubtotal(),
                        Boolean.TRUE.equals(d.getOrigenSugerido())
                ))
                .toList();

        return new OrdenCompraResponse(
                oc.getIdOrdenCompra(),
                oc.getNumeroOrden(),
                oc.getBodega().getIdBodega(),
                oc.getBodega().getNombre(),
                oc.getSucursal().getIdSucursal(),
                oc.getProveedor().getIdProveedor(),
                oc.getProveedor().getRazonSocial(),
                oc.getEstado(),
                oc.getFechaEmision(),
                oc.getFechaEsperada(),
                oc.getSubtotal(),
                oc.getTotal(),
                oc.getObservacion(),
                oc.getFechaAprobacion(),
                oc.getFechaEnvio(),
                oc.getCreadoEn(),
                lineas
        );
    }

    private String truncar(String text, int max) {
        if (text == null) return null;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > max ? trimmed.substring(0, max) : trimmed;
    }
}
