package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.devoluciones.DetalleDevolucionVenta;
import com.codevision.pos.domain.entity.devoluciones.DevolucionVenta;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import com.codevision.pos.domain.repository.devoluciones.DetalleDevolucionVentaRepository;
import com.codevision.pos.domain.repository.devoluciones.DevolucionVentaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.repository.ventas.FacturaVentaRepository;
import com.codevision.pos.domain.service.dto.devolucion.DevolucionVentaResponse;
import com.codevision.pos.domain.service.dto.devolucion.LineaDevolucionVentaRequest;
import com.codevision.pos.domain.service.dto.devolucion.ProcesarDevolucionVentaRequest;
import com.codevision.pos.domain.service.dto.devolucion.RegistrarDevolucionVentaRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

@Service
@Transactional
public class DevolucionVentaService {
    private static final Set<String> ESTADOS_PRODUCTO = Set.of("VENDIBLE", "DANADO", "VENCIDO", "NO_REINGRESA");
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final DevolucionVentaRepository devoluciones;
    private final DetalleDevolucionVentaRepository detalles;
    private final FacturaVentaRepository facturas;
    private final DetalleFacturaVentaRepository detallesVenta;
    private final UsuarioRepository usuarios;
    private final InventarioService inventarioService;
    private final CajaService cajaService;

    public DevolucionVentaService(DevolucionVentaRepository devoluciones,
                                  DetalleDevolucionVentaRepository detalles,
                                  FacturaVentaRepository facturas,
                                  DetalleFacturaVentaRepository detallesVenta,
                                  UsuarioRepository usuarios,
                                  InventarioService inventarioService,
                                  CajaService cajaService) {
        this.devoluciones = devoluciones;
        this.detalles = detalles;
        this.facturas = facturas;
        this.detallesVenta = detallesVenta;
        this.usuarios = usuarios;
        this.inventarioService = inventarioService;
        this.cajaService = cajaService;
    }

    public DevolucionVentaResponse registrarBorrador(RegistrarDevolucionVentaRequest request, Long actorId) {
        validar(request);
        FacturaVenta factura = facturas.findById(request.facturaVentaId())
                .orElseThrow(() -> new NoSuchElementException("No existe venta " + request.facturaVentaId()));
        Usuario usuario = usuario(actorId);
        autorizar(usuario, factura.getBodega().getSucursal().getEmpresa().getIdEmpresa());
        if (!"PAGADA".equals(factura.getEstado())) {
            throw new IllegalStateException("Solo se pueden registrar devoluciones sobre ventas en estado PAGADA");
        }

        Map<Long, BigDecimal> acumuladoSolicitud = new HashMap<>();
        BigDecimal valorTotal = ZERO;
        List<DetalleFacturaVenta> lineasVenta = new java.util.ArrayList<>(request.lineas().size());

        for (LineaDevolucionVentaRequest line : request.lineas()) {
            DetalleFacturaVenta venta = detallesVenta.findById(line.detalleVentaId())
                    .orElseThrow(() -> new NoSuchElementException("No existe detalle de venta " + line.detalleVentaId()));
            if (!venta.getFacturaVenta().getIdFacturaVenta().equals(factura.getIdFacturaVenta())) {
                throw new IllegalArgumentException("El detalle no pertenece a la venta indicada");
            }
            BigDecimal cant = line.cantidad().setScale(3, RoundingMode.HALF_UP);
            BigDecimal yaDevuelta = detalles.sumarCantidadDevueltaActiva(venta.getIdDetalleVenta(), null);
            BigDecimal acumulada = acumuladoSolicitud.getOrDefault(venta.getIdDetalleVenta(), BigDecimal.ZERO).add(cant);
            if (yaDevuelta.add(acumulada).compareTo(venta.getCantidad()) > 0) {
                throw new IllegalArgumentException("La cantidad a devolver de " + venta.getDescripcionSnapshot()
                        + " supera la cantidad vendida disponible (" + venta.getCantidad().subtract(yaDevuelta) + ")");
            }
            acumuladoSolicitud.put(venta.getIdDetalleVenta(), acumulada);
            valorTotal = valorTotal.add(line.valorTotal().setScale(2, RoundingMode.HALF_UP));
            lineasVenta.add(venta);
        }

        DevolucionVenta devolucion = new DevolucionVenta();
        devolucion.setFacturaVenta(factura);
        devolucion.setFechaDevolucion(LocalDateTime.now());
        devolucion.setMotivo(request.motivo().trim());
        devolucion.setValorTotal(valorTotal.setScale(2, RoundingMode.HALF_UP));
        devolucion.setEstado("BORRADOR");
        devolucion.setUsuario(usuario);
        devoluciones.save(devolucion);

        for (int i = 0; i < request.lineas().size(); i++) {
            LineaDevolucionVentaRequest line = request.lineas().get(i);
            DetalleFacturaVenta venta = lineasVenta.get(i);
            String estadoProd = line.estadoProducto().trim().toUpperCase();
            boolean reintegrar = Boolean.TRUE.equals(line.reintegrarInventario()) && "VENDIBLE".equals(estadoProd);

            DetalleDevolucionVenta detalle = new DetalleDevolucionVenta();
            detalle.setDevolucionVenta(devolucion);
            detalle.setDetalleVenta(venta);
            detalle.setCantidad(line.cantidad().setScale(3, RoundingMode.HALF_UP));
            detalle.setValorUnitario(line.valorUnitario().setScale(4, RoundingMode.HALF_UP));
            detalle.setValorTotal(line.valorTotal().setScale(2, RoundingMode.HALF_UP));
            detalle.setReintegrarInventario(reintegrar);
            detalle.setEstadoProducto(estadoProd);
            detalles.save(detalle);
        }
        return respuesta(devolucion);
    }

    /**
     * Confirma y aplica de forma atómica una devolución de venta:
     * reintegra stock/lotes de ítems VENDIBLE marcados para reingreso y registra salida DEVOLUCION en caja si aplica.
     */
    public DevolucionVentaResponse procesar(Long id, ProcesarDevolucionVentaRequest request, Long actorId) {
        Usuario actor = usuario(actorId);
        DevolucionVenta devolucion = devoluciones.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("No existe devolución de venta " + id));
        FacturaVenta factura = devolucion.getFacturaVenta();
        autorizar(actor, factura.getBodega().getSucursal().getEmpresa().getIdEmpresa());

        if (!"BORRADOR".equals(devolucion.getEstado()) && !"APROBADA".equals(devolucion.getEstado())) {
            throw new IllegalStateException("Solo se pueden procesar devoluciones en estado BORRADOR o APROBADA");
        }
        if (!"PAGADA".equals(factura.getEstado())) {
            throw new IllegalStateException("La factura de venta asociada ya no se encuentra en estado PAGADA");
        }

        List<DetalleDevolucionVenta> lineas = detalles.findAllByDevolucionVenta_IdDevolucionVenta(devolucion.getIdDevolucionVenta());
        if (lineas.isEmpty()) {
            throw new IllegalStateException("La devolución no tiene líneas registradas");
        }

        // Orden determinista por productoId para prevenir deadlocks al bloquear inventario
        List<DetalleDevolucionVenta> ordenadas = lineas.stream()
                .sorted(Comparator.comparing(l -> l.getDetalleVenta().getProducto().getIdProducto()))
                .toList();

        for (DetalleDevolucionVenta linea : ordenadas) {
            DetalleFacturaVenta ventaLinea = linea.getDetalleVenta();
            BigDecimal yaDevueltaOtras = detalles.sumarCantidadDevueltaActiva(
                    ventaLinea.getIdDetalleVenta(), devolucion.getIdDevolucionVenta());
            if (yaDevueltaOtras.add(linea.getCantidad()).compareTo(ventaLinea.getCantidad()) > 0) {
                throw new IllegalStateException("La devolución excede la cantidad disponible de " + ventaLinea.getDescripcionSnapshot());
            }
            if (Boolean.TRUE.equals(linea.getReintegrarInventario()) && "VENDIBLE".equals(linea.getEstadoProducto())) {
                inventarioService.reintegrarDevolucionVenta(
                        ventaLinea,
                        linea.getCantidad(),
                        devolucion.getIdDevolucionVenta(),
                        actor.getIdUsuario(),
                        devolucion.getMotivo()
                );
            }
        }

        boolean reintegrarCaja = request != null && Boolean.TRUE.equals(request.reintegrarEfectivoCaja());
        Long cajaSesionId = request != null ? request.cajaSesionId() : null;
        if (reintegrarCaja || cajaSesionId != null) {
            if (cajaSesionId == null && factura.getCajaSesion() != null) {
                cajaSesionId = factura.getCajaSesion().getIdCajaSesion();
            }
            if (cajaSesionId == null) {
                throw new IllegalArgumentException("Debes indicar una sesión de caja abierta para reintegrar efectivo");
            }
            if (devolucion.getValorTotal() != null && devolucion.getValorTotal().signum() > 0) {
                String concepto = "Devolución venta " + factura.getConsecutivo() + ": " + devolucion.getMotivo();
                if (concepto.length() > 150) {
                    concepto = concepto.substring(0, 150);
                }
                cajaService.registrarMovimientoVinculado(
                        cajaSesionId,
                        "DEVOLUCION",
                        concepto,
                        devolucion.getValorTotal(),
                        "DEVOLUCION_VENTA",
                        devolucion.getIdDevolucionVenta(),
                        factura.getConsecutivo(),
                        actor.getIdUsuario()
                );
            }
        }

        devolucion.setEstado("PROCESADA");
        devoluciones.save(devolucion);
        return respuesta(devolucion);
    }

    public DevolucionVentaResponse anular(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        DevolucionVenta devolucion = devoluciones.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("No existe devolución de venta " + id));
        autorizar(actor, devolucion.getFacturaVenta().getBodega().getSucursal().getEmpresa().getIdEmpresa());
        if (!"BORRADOR".equals(devolucion.getEstado()) && !"APROBADA".equals(devolucion.getEstado())) {
            throw new IllegalStateException("Solo se pueden anular devoluciones en estado BORRADOR o APROBADA");
        }
        devolucion.setEstado("ANULADA");
        devoluciones.save(devolucion);
        return respuesta(devolucion);
    }

    @Transactional(readOnly = true)
    public DevolucionVentaResponse consultar(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        DevolucionVenta d = devoluciones.findByIdDevolucionVentaAndFacturaVenta_Bodega_Sucursal_Empresa_IdEmpresa(
                        id, actor.getEmpresa().getIdEmpresa())
                .orElseThrow(() -> new NoSuchElementException("No existe devolución de venta " + id));
        return respuesta(d);
    }

    @Transactional(readOnly = true)
    public Page<DevolucionVentaResponse> listar(Pageable pageable, Long actorId) {
        Usuario actor = usuario(actorId);
        return devoluciones.findAllByFacturaVenta_Bodega_Sucursal_Empresa_IdEmpresaOrderByFechaDevolucionDescIdDevolucionVentaDesc(
                        actor.getEmpresa().getIdEmpresa(), pageable)
                .map(this::respuesta);
    }

    private void validar(RegistrarDevolucionVentaRequest r) {
        if (r == null || r.facturaVentaId() == null) throw new IllegalArgumentException("La venta es obligatoria");
        if (r.motivo() == null || r.motivo().isBlank() || r.motivo().trim().length() > 220)
            throw new IllegalArgumentException("El motivo es obligatorio (máximo 220 caracteres)");
        if (r.lineas() == null || r.lineas().isEmpty())
            throw new IllegalArgumentException("La devolución debe tener al menos una línea");
        for (LineaDevolucionVentaRequest line : r.lineas()) {
            if (line == null || line.detalleVentaId() == null || line.cantidad() == null || line.cantidad().signum() <= 0
                    || line.valorUnitario() == null || line.valorUnitario().signum() < 0
                    || line.valorTotal() == null || line.valorTotal().signum() < 0
                    || line.reintegrarInventario() == null
                    || line.estadoProducto() == null || !ESTADOS_PRODUCTO.contains(line.estadoProducto().trim().toUpperCase()))
                throw new IllegalArgumentException("Cada línea requiere detalle, cantidad positiva, valores no negativos y estado de producto válido");
        }
    }

    private Usuario usuario(Long id) {
        if (id == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario u = usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id));
        if (!Boolean.TRUE.equals(u.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return u;
    }

    private void autorizar(Usuario usuario, Long empresaId) {
        if (!Objects.equals(usuario.getEmpresa().getIdEmpresa(), empresaId))
            throw new AccessDeniedException("El usuario no puede gestionar devoluciones de otra empresa");
    }

    private DevolucionVentaResponse respuesta(DevolucionVenta d) {
        List<DevolucionVentaResponse.LineaResponse> lineas = detalles.findAllByDevolucionVenta_IdDevolucionVenta(d.getIdDevolucionVenta())
                .stream()
                .map(l -> new DevolucionVentaResponse.LineaResponse(
                        l.getIdDetalleDevolucion(),
                        l.getDetalleVenta().getIdDetalleVenta(),
                        l.getDetalleVenta().getSkuSnapshot(),
                        l.getDetalleVenta().getDescripcionSnapshot(),
                        l.getCantidad(),
                        l.getValorUnitario(),
                        l.getValorTotal(),
                        Boolean.TRUE.equals(l.getReintegrarInventario()),
                        l.getEstadoProducto()))
                .toList();
        return new DevolucionVentaResponse(
                d.getIdDevolucionVenta(),
                d.getFacturaVenta().getIdFacturaVenta(),
                d.getFacturaVenta().getConsecutivo(),
                d.getFechaDevolucion(),
                d.getMotivo(),
                d.getValorTotal(),
                d.getEstado(),
                d.getUsuario() == null ? null : d.getUsuario().getIdUsuario(),
                lineas);
    }
}
