package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.inventario.DetalleTransferenciaInventario;
import com.codevision.pos.domain.entity.inventario.TransferenciaInventario;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.inventario.DetalleTransferenciaInventarioRepository;
import com.codevision.pos.domain.repository.inventario.TransferenciaInventarioRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.dto.inventario.LineaTransferenciaRequest;
import com.codevision.pos.domain.service.dto.inventario.RegistrarTransferenciaRequest;
import com.codevision.pos.domain.service.dto.inventario.TransferenciaResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

@Service
@Transactional
public class TransferenciaInventarioService {
    private final TransferenciaInventarioRepository transferencias;
    private final DetalleTransferenciaInventarioRepository detalles;
    private final BodegaRepository bodegas;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;
    private final InventarioService inventarioService;

    public TransferenciaInventarioService(TransferenciaInventarioRepository transferencias,
                                          DetalleTransferenciaInventarioRepository detalles,
                                          BodegaRepository bodegas,
                                          ProductoRepository productos,
                                          UsuarioRepository usuarios,
                                          InventarioService inventarioService) {
        this.transferencias = transferencias;
        this.detalles = detalles;
        this.bodegas = bodegas;
        this.productos = productos;
        this.usuarios = usuarios;
        this.inventarioService = inventarioService;
    }

    public TransferenciaResponse registrarBorrador(RegistrarTransferenciaRequest request, Long actorId) {
        validar(request);
        Bodega origen = bodegas.findById(request.bodegaOrigenId())
                .orElseThrow(() -> new NoSuchElementException("No existe bodega origen " + request.bodegaOrigenId()));
        Bodega destino = bodegas.findById(request.bodegaDestinoId())
                .orElseThrow(() -> new NoSuchElementException("No existe bodega destino " + request.bodegaDestinoId()));
        if (origen.getIdBodega().equals(destino.getIdBodega())) {
            throw new IllegalArgumentException("La bodega de origen y destino deben ser diferentes");
        }
        if (!Boolean.TRUE.equals(origen.getActivo()) || !Boolean.TRUE.equals(destino.getActivo())) {
            throw new IllegalArgumentException("Las bodegas de origen y destino deben estar activas");
        }
        Usuario usuario = usuario(actorId);
        autorizar(usuario, origen.getSucursal().getEmpresa().getIdEmpresa());
        autorizar(usuario, destino.getSucursal().getEmpresa().getIdEmpresa());

        // Consolidar líneas duplicadas del mismo producto
        Map<Long, BigDecimal> cantidadesPorProducto = new LinkedHashMap<>();
        for (LineaTransferenciaRequest line : request.lineas()) {
            BigDecimal qty = line.cantidadSolicitada().setScale(3, RoundingMode.HALF_UP);
            cantidadesPorProducto.merge(line.productoId(), qty, BigDecimal::add);
        }

        TransferenciaInventario transferencia = new TransferenciaInventario();
        transferencia.setBodegaOrigen(origen);
        transferencia.setBodegaDestino(destino);
        transferencia.setFechaSolicitud(LocalDateTime.now());
        transferencia.setEstado("BORRADOR");
        transferencia.setUsuario(usuario);
        transferencia.setObservacion(limpiar(request.observacion()));
        transferencias.save(transferencia);

        for (Map.Entry<Long, BigDecimal> entry : cantidadesPorProducto.entrySet()) {
            Producto producto = productos.findById(entry.getKey())
                    .orElseThrow(() -> new NoSuchElementException("No existe producto " + entry.getKey()));
            if (!Boolean.TRUE.equals(producto.getActivo())) {
                throw new IllegalArgumentException("El producto " + producto.getSku() + " está inactivo");
            }
            if (Boolean.TRUE.equals(producto.getEsCompuesto())) {
                throw new IllegalArgumentException("No se pueden transferir productos compuestos entre bodegas; libera sus componentes primero: " + producto.getSku());
            }
            DetalleTransferenciaInventario detalle = new DetalleTransferenciaInventario();
            detalle.setTransferencia(transferencia);
            detalle.setProducto(producto);
            detalle.setCantidadSolicitada(entry.getValue());
            detalles.save(detalle);
        }
        return respuesta(transferencia);
    }

    /** BORRADOR → EN_TRANSITO: descuenta existencias/lotes en la bodega de origen. */
    public TransferenciaResponse despachar(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        TransferenciaInventario t = transferencias.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("No existe transferencia " + id));
        autorizar(actor, t.getBodegaOrigen().getSucursal().getEmpresa().getIdEmpresa());
        autorizar(actor, t.getBodegaDestino().getSucursal().getEmpresa().getIdEmpresa());

        if (!"BORRADOR".equals(t.getEstado())) {
            throw new IllegalStateException("Solo se pueden despachar transferencias en estado BORRADOR");
        }
        List<DetalleTransferenciaInventario> lineas = detalles.findAllByTransferencia_IdTransferencia(t.getIdTransferencia());
        if (lineas.isEmpty()) {
            throw new IllegalStateException("La transferencia no tiene productos registrados");
        }

        // Orden determinista por productoId para prevenir deadlocks
        List<DetalleTransferenciaInventario> ordenadas = lineas.stream()
                .sorted(Comparator.comparing(l -> l.getProducto().getIdProducto()))
                .toList();

        for (DetalleTransferenciaInventario linea : ordenadas) {
            BigDecimal qty = linea.getCantidadSolicitada().setScale(3, RoundingMode.HALF_UP);
            inventarioService.registrarSalidaTransferencia(
                    linea.getProducto(),
                    t.getBodegaOrigen(),
                    qty,
                    t.getIdTransferencia(),
                    actor.getIdUsuario(),
                    t.getObservacion()
            );
            linea.setCantidadEnviada(qty);
            detalles.save(linea);
        }

        t.setEstado("EN_TRANSITO");
        transferencias.save(t);
        return respuesta(t);
    }

    /** EN_TRANSITO → RECIBIDA: ingresa existencias/lotes en la bodega destino preservando costo y vencimientos. */
    public TransferenciaResponse recibir(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        TransferenciaInventario t = transferencias.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("No existe transferencia " + id));
        autorizar(actor, t.getBodegaOrigen().getSucursal().getEmpresa().getIdEmpresa());
        autorizar(actor, t.getBodegaDestino().getSucursal().getEmpresa().getIdEmpresa());

        if (!"EN_TRANSITO".equals(t.getEstado())) {
            throw new IllegalStateException("Solo se pueden recibir transferencias en estado EN_TRANSITO");
        }
        List<DetalleTransferenciaInventario> lineas = detalles.findAllByTransferencia_IdTransferencia(t.getIdTransferencia());
        List<DetalleTransferenciaInventario> ordenadas = lineas.stream()
                .sorted(Comparator.comparing(l -> l.getProducto().getIdProducto()))
                .toList();

        for (DetalleTransferenciaInventario linea : ordenadas) {
            BigDecimal qty = (linea.getCantidadEnviada() != null ? linea.getCantidadEnviada() : linea.getCantidadSolicitada())
                    .setScale(3, RoundingMode.HALF_UP);
            inventarioService.registrarEntradaTransferencia(
                    linea.getProducto(),
                    t.getBodegaDestino(),
                    qty,
                    t.getIdTransferencia(),
                    actor.getIdUsuario(),
                    t.getObservacion()
            );
            linea.setCantidadRecibida(qty);
            detalles.save(linea);
        }

        t.setEstado("RECIBIDA");
        t.setFechaConfirmacion(LocalDateTime.now());
        transferencias.save(t);
        return respuesta(t);
    }

    /** Cancela una transferencia en BORRADOR o revierte stock al origen si estaba EN_TRANSITO. */
    public TransferenciaResponse cancelar(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        TransferenciaInventario t = transferencias.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("No existe transferencia " + id));
        autorizar(actor, t.getBodegaOrigen().getSucursal().getEmpresa().getIdEmpresa());
        autorizar(actor, t.getBodegaDestino().getSucursal().getEmpresa().getIdEmpresa());

        if ("RECIBIDA".equals(t.getEstado()) || "CANCELADA".equals(t.getEstado())) {
            throw new IllegalStateException("No se puede cancelar una transferencia en estado " + t.getEstado());
        }

        if ("EN_TRANSITO".equals(t.getEstado())) {
            List<DetalleTransferenciaInventario> ordenadas = detalles
                    .findAllByTransferencia_IdTransferencia(t.getIdTransferencia())
                    .stream()
                    .sorted(Comparator.comparing(l -> l.getProducto().getIdProducto()))
                    .toList();
            for (DetalleTransferenciaInventario linea : ordenadas) {
                BigDecimal qty = linea.getCantidadEnviada() != null
                        ? linea.getCantidadEnviada()
                        : linea.getCantidadSolicitada();
                inventarioService.reintegrarTransferenciaCancelada(
                        linea.getProducto(),
                        t.getBodegaOrigen(),
                        qty,
                        t.getIdTransferencia(),
                        actor.getIdUsuario()
                );
            }
        }

        t.setEstado("CANCELADA");
        transferencias.save(t);
        return respuesta(t);
    }

    @Transactional(readOnly = true)
    public TransferenciaResponse consultar(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        TransferenciaInventario t = transferencias.findByIdTransferenciaAndBodegaOrigen_Sucursal_Empresa_IdEmpresa(
                        id, actor.getEmpresa().getIdEmpresa())
                .orElseThrow(() -> new NoSuchElementException("No existe transferencia " + id));
        autorizar(actor, t.getBodegaDestino().getSucursal().getEmpresa().getIdEmpresa());
        return respuesta(t);
    }

    @Transactional(readOnly = true)
    public Page<TransferenciaResponse> listar(Pageable pageable, Long actorId) {
        Usuario actor = usuario(actorId);
        return transferencias.findAllByBodegaOrigen_Sucursal_Empresa_IdEmpresaOrderByFechaSolicitudDescIdTransferenciaDesc(
                        actor.getEmpresa().getIdEmpresa(), pageable)
                .map(this::respuesta);
    }

    private void validar(RegistrarTransferenciaRequest r) {
        if (r == null || r.bodegaOrigenId() == null || r.bodegaDestinoId() == null)
            throw new IllegalArgumentException("Las bodegas de origen y destino son obligatorias");
        if (r.observacion() != null && r.observacion().length() > 250)
            throw new IllegalArgumentException("La observación supera 250 caracteres");
        if (r.lineas() == null || r.lineas().isEmpty())
            throw new IllegalArgumentException("La transferencia debe incluir al menos un producto");
        for (LineaTransferenciaRequest line : r.lineas()) {
            if (line == null || line.productoId() == null || line.cantidadSolicitada() == null || line.cantidadSolicitada().signum() <= 0)
                throw new IllegalArgumentException("Cada línea requiere producto y cantidad solicitada positiva");
        }
    }

    private String limpiar(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Usuario usuario(Long id) {
        if (id == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario u = usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id));
        if (!Boolean.TRUE.equals(u.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return u;
    }

    private void autorizar(Usuario usuario, Long empresaId) {
        if (!Objects.equals(usuario.getEmpresa().getIdEmpresa(), empresaId))
            throw new AccessDeniedException("El usuario no pertenece a la empresa de las bodegas");
    }

    private TransferenciaResponse respuesta(TransferenciaInventario t) {
        List<TransferenciaResponse.LineaResponse> lineas = detalles.findAllByTransferencia_IdTransferencia(t.getIdTransferencia())
                .stream()
                .map(l -> new TransferenciaResponse.LineaResponse(
                        l.getIdDetalleTransferencia(),
                        l.getProducto().getIdProducto(),
                        l.getProducto().getSku(),
                        l.getProducto().getDescripcion(),
                        Boolean.TRUE.equals(l.getProducto().getControlaVencimiento()),
                        l.getCantidadSolicitada(),
                        l.getCantidadEnviada(),
                        l.getCantidadRecibida()))
                .toList();
        return new TransferenciaResponse(
                t.getIdTransferencia(),
                t.getBodegaOrigen().getIdBodega(),
                t.getBodegaOrigen().getCodigo(),
                t.getBodegaOrigen().getNombre(),
                t.getBodegaDestino().getIdBodega(),
                t.getBodegaDestino().getCodigo(),
                t.getBodegaDestino().getNombre(),
                t.getFechaSolicitud(),
                t.getFechaConfirmacion(),
                t.getEstado(),
                t.getUsuario() == null ? null : t.getUsuario().getIdUsuario(),
                t.getObservacion(),
                lineas);
    }
}
