package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.compras.DetalleFacturaCompra;
import com.codevision.pos.domain.entity.compras.FacturaCompra;
import com.codevision.pos.domain.entity.devoluciones.DetalleDevolucionCompra;
import com.codevision.pos.domain.entity.devoluciones.DevolucionCompra;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.CuentaPorPagar;
import com.codevision.pos.domain.repository.compras.DetalleFacturaCompraRepository;
import com.codevision.pos.domain.repository.compras.FacturaCompraRepository;
import com.codevision.pos.domain.repository.devoluciones.DetalleDevolucionCompraRepository;
import com.codevision.pos.domain.repository.devoluciones.DevolucionCompraRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.CuentaPorPagarRepository;
import com.codevision.pos.domain.service.dto.devolucion.DevolucionCompraResponse;
import com.codevision.pos.domain.service.dto.devolucion.LineaDevolucionCompraRequest;
import com.codevision.pos.domain.service.dto.devolucion.ProcesarDevolucionCompraRequest;
import com.codevision.pos.domain.service.dto.devolucion.RegistrarDevolucionCompraRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

@Service
@Transactional
public class DevolucionCompraService {
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final DevolucionCompraRepository devoluciones;
    private final DetalleDevolucionCompraRepository detalles;
    private final FacturaCompraRepository facturas;
    private final DetalleFacturaCompraRepository detallesCompra;
    private final UsuarioRepository usuarios;
    private final InventarioService inventarioService;
    private final CuentaPorPagarRepository cuentasPorPagar;

    public DevolucionCompraService(DevolucionCompraRepository devoluciones,
                                   DetalleDevolucionCompraRepository detalles,
                                   FacturaCompraRepository facturas,
                                   DetalleFacturaCompraRepository detallesCompra,
                                   UsuarioRepository usuarios,
                                   InventarioService inventarioService,
                                   CuentaPorPagarRepository cuentasPorPagar) {
        this.devoluciones = devoluciones;
        this.detalles = detalles;
        this.facturas = facturas;
        this.detallesCompra = detallesCompra;
        this.usuarios = usuarios;
        this.inventarioService = inventarioService;
        this.cuentasPorPagar = cuentasPorPagar;
    }

    public DevolucionCompraResponse registrarBorrador(RegistrarDevolucionCompraRequest request, Long actorId) {
        validar(request);
        FacturaCompra factura = facturas.findById(request.facturaCompraId())
                .orElseThrow(() -> new NoSuchElementException("No existe compra " + request.facturaCompraId()));
        Usuario usuario = usuario(actorId);
        autorizar(usuario, factura.getEmpresa().getIdEmpresa());
        if (!"CONTABILIZADA".equals(factura.getEstado())) {
            throw new IllegalStateException("Solo se pueden registrar devoluciones sobre compras en estado CONTABILIZADA");
        }

        Map<Long, BigDecimal> acumuladoSolicitud = new HashMap<>();
        BigDecimal valorTotal = ZERO;
        List<DetalleFacturaCompra> lineasCompra = new ArrayList<>(request.lineas().size());

        for (LineaDevolucionCompraRequest line : request.lineas()) {
            DetalleFacturaCompra compra = detallesCompra.findById(line.detalleCompraId())
                    .orElseThrow(() -> new NoSuchElementException("No existe detalle de compra " + line.detalleCompraId()));
            if (!compra.getFacturaCompra().getIdFacturaCompra().equals(factura.getIdFacturaCompra())) {
                throw new IllegalArgumentException("El detalle no pertenece a la compra indicada");
            }
            BigDecimal cant = line.cantidad().setScale(3, RoundingMode.HALF_UP);
            BigDecimal yaDevuelta = detalles.sumarCantidadDevueltaActiva(compra.getIdDetalleCompra(), null);
            BigDecimal acumulada = acumuladoSolicitud.getOrDefault(compra.getIdDetalleCompra(), BigDecimal.ZERO).add(cant);
            if (yaDevuelta.add(acumulada).compareTo(compra.getCantidadPresentacion()) > 0) {
                throw new IllegalArgumentException("La cantidad a devolver de " + compra.getDescripcionSnapshot()
                        + " supera la cantidad comprada disponible (" + compra.getCantidadPresentacion().subtract(yaDevuelta) + ")");
            }
            acumuladoSolicitud.put(compra.getIdDetalleCompra(), acumulada);
            valorTotal = valorTotal.add(line.valorTotal().setScale(2, RoundingMode.HALF_UP));
            lineasCompra.add(compra);
        }

        DevolucionCompra devolucion = new DevolucionCompra();
        devolucion.setFacturaCompra(factura);
        devolucion.setFechaDevolucion(LocalDateTime.now());
        devolucion.setMotivo(request.motivo().trim());
        devolucion.setValorTotal(valorTotal.setScale(2, RoundingMode.HALF_UP));
        devolucion.setEstado("BORRADOR");
        devolucion.setUsuario(usuario);
        devoluciones.save(devolucion);

        for (int i = 0; i < request.lineas().size(); i++) {
            LineaDevolucionCompraRequest line = request.lineas().get(i);
            DetalleFacturaCompra compra = lineasCompra.get(i);
            DetalleDevolucionCompra detalle = new DetalleDevolucionCompra();
            detalle.setDevolucionCompra(devolucion);
            detalle.setDetalleCompra(compra);
            detalle.setCantidad(line.cantidad().setScale(3, RoundingMode.HALF_UP));
            detalle.setCostoUnitario(line.costoUnitario().setScale(4, RoundingMode.HALF_UP));
            detalle.setValorTotal(line.valorTotal().setScale(2, RoundingMode.HALF_UP));
            detalles.save(detalle);
        }
        return respuesta(devolucion);
    }

    /**
     * Confirma y aplica de forma atómica una devolución a proveedor:
     * descuenta inventario/lotes en la bodega seleccionada (DEVOLUCION_COMPRA)
     * y reduce el saldo pendiente de la Cuenta por Pagar asociada cuando aplique.
     */
    public DevolucionCompraResponse procesar(Long id, ProcesarDevolucionCompraRequest request, Long actorId) {
        if (request == null || request.bodegaId() == null) {
            throw new IllegalArgumentException("La bodega de salida es obligatoria para procesar la devolución de compra");
        }
        Usuario actor = usuario(actorId);
        DevolucionCompra devolucion = devoluciones.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("No existe devolución de compra " + id));
        FacturaCompra factura = devolucion.getFacturaCompra();
        autorizar(actor, factura.getEmpresa().getIdEmpresa());

        if (!"BORRADOR".equals(devolucion.getEstado()) && !"APROBADA".equals(devolucion.getEstado())) {
            throw new IllegalStateException("Solo se pueden procesar devoluciones en estado BORRADOR o APROBADA");
        }
        if (!"CONTABILIZADA".equals(factura.getEstado())) {
            throw new IllegalStateException("La factura de compra asociada ya no se encuentra CONTABILIZADA");
        }

        List<DetalleDevolucionCompra> lineas = detalles.findAllByDevolucionCompra_IdDevolucionCompra(devolucion.getIdDevolucionCompra());
        if (lineas.isEmpty()) {
            throw new IllegalStateException("La devolución no tiene líneas registradas");
        }

        List<DetalleDevolucionCompra> ordenadas = lineas.stream()
                .sorted(Comparator.comparing(l -> l.getDetalleCompra().getProducto().getIdProducto()))
                .toList();

        for (DetalleDevolucionCompra linea : ordenadas) {
            DetalleFacturaCompra compraLinea = linea.getDetalleCompra();
            BigDecimal yaDevueltaOtras = detalles.sumarCantidadDevueltaActiva(
                    compraLinea.getIdDetalleCompra(), devolucion.getIdDevolucionCompra());
            if (yaDevueltaOtras.add(linea.getCantidad()).compareTo(compraLinea.getCantidadPresentacion()) > 0) {
                throw new IllegalStateException("La devolución excede la cantidad comprada disponible de " + compraLinea.getDescripcionSnapshot());
            }
            inventarioService.registrarSalidaDevolucionCompra(
                    compraLinea,
                    request.bodegaId(),
                    linea.getCantidad(),
                    devolucion.getIdDevolucionCompra(),
                    actor.getIdUsuario(),
                    devolucion.getMotivo()
            );
        }

        boolean ajustarCxp = request.ajustarCuentaPorPagar() == null || Boolean.TRUE.equals(request.ajustarCuentaPorPagar());
        if (ajustarCxp && devolucion.getValorTotal() != null && devolucion.getValorTotal().signum() > 0) {
            cuentasPorPagar.findByFacturaCompraForUpdate(factura.getIdFacturaCompra()).ifPresent(cxp -> {
                if (!"ANULADA".equals(cxp.getEstado()) && cxp.getSaldoPendiente() != null && cxp.getSaldoPendiente().signum() > 0) {
                    BigDecimal nuevoSaldo = cxp.getSaldoPendiente().subtract(devolucion.getValorTotal())
                            .max(ZERO).setScale(2, RoundingMode.HALF_UP);
                    cxp.setSaldoPendiente(nuevoSaldo);
                    actualizarEstadoCxp(cxp);
                    cuentasPorPagar.save(cxp);
                }
            });
        }

        devolucion.setEstado("PROCESADA");
        devoluciones.save(devolucion);
        return respuesta(devolucion);
    }

    public DevolucionCompraResponse anular(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        DevolucionCompra devolucion = devoluciones.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("No existe devolución de compra " + id));
        autorizar(actor, devolucion.getFacturaCompra().getEmpresa().getIdEmpresa());
        if (!"BORRADOR".equals(devolucion.getEstado()) && !"APROBADA".equals(devolucion.getEstado())) {
            throw new IllegalStateException("Solo se pueden anular devoluciones en estado BORRADOR o APROBADA");
        }
        devolucion.setEstado("ANULADA");
        devoluciones.save(devolucion);
        return respuesta(devolucion);
    }

    @Transactional(readOnly = true)
    public DevolucionCompraResponse consultar(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        DevolucionCompra d = devoluciones.findByIdDevolucionCompraAndFacturaCompra_Empresa_IdEmpresa(
                        id, actor.getEmpresa().getIdEmpresa())
                .orElseThrow(() -> new NoSuchElementException("No existe devolución de compra " + id));
        return respuesta(d);
    }

    @Transactional(readOnly = true)
    public Page<DevolucionCompraResponse> listar(Pageable pageable, Long actorId) {
        Usuario actor = usuario(actorId);
        return devoluciones.findAllByFacturaCompra_Empresa_IdEmpresaOrderByFechaDevolucionDescIdDevolucionCompraDesc(
                        actor.getEmpresa().getIdEmpresa(), pageable)
                .map(this::respuesta);
    }

    private void actualizarEstadoCxp(CuentaPorPagar c) {
        if (c.getSaldoPendiente().signum() == 0) {
            c.setEstado("PAGADA");
        } else if (c.getFechaVencimiento() != null && c.getFechaVencimiento().isBefore(LocalDate.now())) {
            c.setEstado("VENCIDA");
        } else {
            c.setEstado("PENDIENTE");
        }
    }

    private void validar(RegistrarDevolucionCompraRequest r) {
        if (r == null || r.facturaCompraId() == null) throw new IllegalArgumentException("La compra es obligatoria");
        if (r.motivo() == null || r.motivo().isBlank() || r.motivo().trim().length() > 220)
            throw new IllegalArgumentException("El motivo es obligatorio (máximo 220 caracteres)");
        if (r.lineas() == null || r.lineas().isEmpty())
            throw new IllegalArgumentException("La devolución debe tener al menos una línea");
        for (LineaDevolucionCompraRequest line : r.lineas()) {
            if (line == null || line.detalleCompraId() == null || line.cantidad() == null || line.cantidad().signum() <= 0
                    || line.costoUnitario() == null || line.costoUnitario().signum() < 0
                    || line.valorTotal() == null || line.valorTotal().signum() < 0)
                throw new IllegalArgumentException("Cada línea requiere detalle, cantidad positiva y valores no negativos");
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

    private DevolucionCompraResponse respuesta(DevolucionCompra d) {
        List<DevolucionCompraResponse.LineaResponse> lineas = detalles.findAllByDevolucionCompra_IdDevolucionCompra(d.getIdDevolucionCompra())
                .stream()
                .map(l -> new DevolucionCompraResponse.LineaResponse(
                        l.getIdDetalleDevolucionCompra(),
                        l.getDetalleCompra().getIdDetalleCompra(),
                        l.getDetalleCompra().getSkuSnapshot(),
                        l.getDetalleCompra().getDescripcionSnapshot(),
                        l.getCantidad(),
                        l.getCostoUnitario(),
                        l.getValorTotal()))
                .toList();
        return new DevolucionCompraResponse(
                d.getIdDevolucionCompra(),
                d.getFacturaCompra().getIdFacturaCompra(),
                d.getFacturaCompra().getNumeroFactura(),
                d.getFacturaCompra().getProveedor().getRazonSocial(),
                d.getFechaDevolucion(),
                d.getMotivo(),
                d.getValorTotal(),
                d.getEstado(),
                d.getUsuario() == null ? null : d.getUsuario().getIdUsuario(),
                lineas);
    }
}
