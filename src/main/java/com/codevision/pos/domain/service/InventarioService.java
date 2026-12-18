package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.compras.DetalleFacturaCompra;
import com.codevision.pos.domain.entity.inventario.*;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import com.codevision.pos.domain.repository.inventario.*;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.service.dto.compra.CompraLoteRequest;
import com.codevision.pos.domain.service.dto.inventario.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional
public class InventarioService {
    private static final int QTY_SCALE = 3;
    private static final int COST_SCALE = 4;
    private final InventarioRepository inventarios;
    private final InventarioLoteRepository lotes;
    private final MovimientoInventarioRepository movimientos;
    private final DetalleVentaLoteRepository ventasLote;
    private final TipoMovimientoInventarioRepository tipos;
    private final ProductoRepository productos;
    private final BodegaRepository bodegas;
    private final UsuarioRepository usuarios;

    public InventarioService(InventarioRepository inventarios, InventarioLoteRepository lotes,
                             MovimientoInventarioRepository movimientos, DetalleVentaLoteRepository ventasLote,
                             TipoMovimientoInventarioRepository tipos, ProductoRepository productos,
                             BodegaRepository bodegas, UsuarioRepository usuarios) {
        this.inventarios = inventarios; this.lotes = lotes; this.movimientos = movimientos;
        this.ventasLote = ventasLote; this.tipos = tipos; this.productos = productos;
        this.bodegas = bodegas; this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public StockResponse consultar(Long productoId, Long bodegaId, Long usuarioId) {
        validarAccesoBodega(bodegaId, usuarioId);
        Inventario i = inventarios.findByProducto_IdProductoAndBodega_IdBodega(productoId, bodegaId)
                .orElse(null);
        return i == null ? new StockResponse(productoId, bodegaId, BigDecimal.ZERO.setScale(QTY_SCALE), BigDecimal.ZERO.setScale(COST_SCALE))
                : stock(i);
    }

    @Transactional(readOnly = true)
    public Page<StockResponse> consultarBodega(Long bodegaId, Pageable pageable, Long usuarioId) {
        return consultarBodega(bodegaId, null, null, pageable, usuarioId);
    }

    @Transactional(readOnly = true)
    public Page<StockResponse> consultarBodega(Long bodegaId, String q, Boolean soloConStock,
                                               Pageable pageable, Long usuarioId) {
        validarAccesoBodega(bodegaId, usuarioId);
        String filtro = (q == null || q.isBlank()) ? null : q.trim();
        return inventarios.buscarPorBodega(bodegaId, filtro, soloConStock, pageable).map(this::stock);
    }

    @Transactional(readOnly = true)
    public Page<LoteInventarioResponse> consultarLotesBodega(Long bodegaId, Long productoId,
                                                             Integer diasVencimiento, boolean soloDisponibles,
                                                             Pageable pageable, Long usuarioId) {
        validarAccesoBodega(bodegaId, usuarioId);
        if (diasVencimiento != null && diasVencimiento < 0) {
            throw new IllegalArgumentException("El número de días de vencimiento no puede ser negativo");
        }
        LocalDate hoy = LocalDate.now();
        LocalDate fechaLimite = diasVencimiento == null ? null : hoy.plusDays(diasVencimiento);
        return lotes.buscarPorBodega(bodegaId, productoId, soloDisponibles, fechaLimite, pageable)
                .map(l -> loteResponse(l, hoy));
    }

    @Transactional(readOnly = true)
    public Page<MovimientoResponse> consultarMovimientos(Long productoId, Long bodegaId, Pageable pageable, Long usuarioId) {
        validarAccesoBodega(bodegaId, usuarioId);
        return movimientos.findAllByInventario_Producto_IdProductoAndInventario_Bodega_IdBodegaOrderByFechaMovimientoDesc(productoId, bodegaId, pageable)
                .map(m -> new MovimientoResponse(m.getIdMovimiento(), m.getInventario().getProducto().getIdProducto(),
                        m.getInventario().getBodega().getIdBodega(), m.getTipoMovimiento().getCodigo(), m.getCantidad(),
                        m.getCantidadFirmada(), m.getStockAnterior(), m.getStockPosterior(), m.getDocumentoTipo(),
                        m.getDocumentoId(), m.getFechaMovimiento(), m.getObservacion(),
                        m.getLote() != null ? m.getLote().getNumeroLote() : null));
    }

    public StockResponse ajustar(AjusteInventarioRequest request) {
        if (request == null || request.productoId() == null || request.bodegaId() == null || request.cantidad() == null || request.cantidad().signum() <= 0)
            throw new IllegalArgumentException("Producto, bodega y cantidad positiva son obligatorios");
        Producto producto = producto(request.productoId());
        Bodega bodega = bodega(request.bodegaId());
        if (!Boolean.TRUE.equals(producto.getActivo()) || !Boolean.TRUE.equals(bodega.getActivo())) throw new IllegalArgumentException("Producto y bodega deben estar activos");
        Usuario actor = usuario(request.usuarioId());
        if (actor != null && !java.util.Objects.equals(actor.getEmpresa().getIdEmpresa(), bodega.getSucursal().getEmpresa().getIdEmpresa()))
            throw new IllegalArgumentException("El usuario no pertenece a la empresa de la bodega");
        String tipo = request.entrada() ? "AJUSTE_ENTRADA" : "AJUSTE_SALIDA";
        BigDecimal cantidad = request.cantidad().setScale(QTY_SCALE, RoundingMode.HALF_UP);
        if (cantidad.signum() <= 0) throw new IllegalArgumentException("La cantidad debe ser al menos 0.001");
        if (request.entrada()) {
            if (request.costoUnitario() == null || request.costoUnitario().signum() < 0) throw new IllegalArgumentException("El costo unitario no puede ser nulo ni negativo para una entrada");
            Inventario inventario = obtenerOBloquear(producto, bodega);
            InventarioLote lote = null;
            if (Boolean.TRUE.equals(producto.getControlaVencimiento())) {
                if (request.fechaVencimiento() == null || request.numeroLote() == null || request.numeroLote().isBlank()) throw new IllegalArgumentException("El producto requiere número de lote y vencimiento");
                lote = crearLote(producto, bodega, null, request.numeroLote(), request.fechaFabricacion(), request.fechaVencimiento(), cantidad, request.costoUnitario().setScale(COST_SCALE, RoundingMode.HALF_UP));
            }
            entrada(inventario, tipos(tipo), cantidad, request.costoUnitario().setScale(COST_SCALE, RoundingMode.HALF_UP), lote,
                    "AJUSTE", null, request.observacion(), actor);
        } else {
            registrarSalida(producto, bodega, cantidad, tipo, "AJUSTE", null,
                    request.observacion(), actor, null);
        }
        return consultar(request.productoId(), request.bodegaId(), request.usuarioId());
    }

    public void registrarEntradaCompra(DetalleFacturaCompra detalle, Bodega bodega, CompraLoteRequest loteRequest, Long usuarioId) {
        Producto producto = detalle.getProducto();
        if (!Boolean.TRUE.equals(producto.getActivo()) || !Boolean.TRUE.equals(bodega.getActivo())) throw new IllegalArgumentException("Producto y bodega deben estar activos");
        Usuario actor = usuario(usuarioId);
        if (actor != null && !java.util.Objects.equals(actor.getEmpresa().getIdEmpresa(), bodega.getSucursal().getEmpresa().getIdEmpresa()))
            throw new IllegalArgumentException("El usuario no pertenece a la empresa de la bodega");
        BigDecimal cantidad = detalle.getCantidadBase();
        BigDecimal costo = detalle.getCostoUnitarioBase();
        Inventario inventario = obtenerOBloquear(producto, bodega);
        InventarioLote lote = null;
        if (Boolean.TRUE.equals(producto.getControlaVencimiento())) {
            if (loteRequest == null || loteRequest.fechaVencimiento() == null || loteRequest.numeroLote() == null || loteRequest.numeroLote().isBlank())
                throw new IllegalArgumentException("Se requiere lote y vencimiento para el producto " + producto.getSku());
            lote = crearLote(producto, bodega, detalle, loteRequest.numeroLote(), loteRequest.fechaFabricacion(),
                    loteRequest.fechaVencimiento(), cantidad, costo);
        }
        entrada(inventario, tipos("COMPRA"), cantidad, costo, lote, "COMPRA", detalle.getFacturaCompra().getIdFacturaCompra(),
                "Recepción de compra " + detalle.getFacturaCompra().getNumeroFactura(), actor);
    }

    public List<AsignacionLote> registrarSalidaVenta(DetalleFacturaVenta detalle, Long usuarioId) {
        return registrarSalida(detalle.getProducto(), detalle.getFacturaVenta().getBodega(), detalle.getCantidadBase(),
                "VENTA", "VENTA", detalle.getFacturaVenta().getIdFacturaVenta(), "Venta " + detalle.getFacturaVenta().getConsecutivo(),
                usuario(usuarioId), detalle);
    }

    public void reintegrarSalidaVenta(DetalleFacturaVenta detalle, Long usuarioId, String motivo) {
        Producto producto = detalle.getProducto();
        Bodega bodega = detalle.getFacturaVenta().getBodega();
        Usuario actor = usuario(usuarioId);
        Inventario inventario = obtenerOBloquear(producto, bodega);
        TipoMovimientoInventario tipo = tipos("DEVOLUCION_VENTA");
        String observacion = (motivo == null || motivo.isBlank())
                ? "Anulación venta " + detalle.getFacturaVenta().getConsecutivo()
                : "Anulación venta " + detalle.getFacturaVenta().getConsecutivo() + ": " + motivo.trim();
        if (observacion.length() > 250) {
            observacion = observacion.substring(0, 250);
        }
        Long documentoId = detalle.getFacturaVenta().getIdFacturaVenta();

        List<DetalleVentaLote> asignaciones = ventasLote.findAllByDetalleVenta_IdDetalleVenta(detalle.getIdDetalleVenta());
        if (!asignaciones.isEmpty()) {
            BigDecimal stock = inventario.getUnidadesDisponibles();
            for (DetalleVentaLote asignacion : asignaciones) {
                BigDecimal cantidad = asignacion.getCantidadBase().setScale(QTY_SCALE, RoundingMode.HALF_UP);
                InventarioLote lote = asignacion.getLote();
                BigDecimal nuevaDisponible = lote.getCantidadDisponible().add(cantidad).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                if (nuevaDisponible.compareTo(lote.getCantidadInicial()) > 0) {
                    throw new IllegalStateException("El reintegro excede la cantidad inicial del lote " + lote.getNumeroLote());
                }
                lote.setCantidadDisponible(nuevaDisponible);
                lotes.save(lote);
                BigDecimal anterior = stock;
                stock = stock.add(cantidad).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                movimiento(inventario, tipo, cantidad, cantidad, anterior, stock, asignacion.getCostoUnitario(), lote,
                        "ANULACION_VENTA", documentoId, observacion, actor);
            }
            inventario.setUnidadesDisponibles(stock);
            inventario.setActualizadoEn(LocalDateTime.now());
            inventarios.save(inventario);
        } else {
            BigDecimal cantidad = detalle.getCantidadBase().setScale(QTY_SCALE, RoundingMode.HALF_UP);
            BigDecimal anterior = inventario.getUnidadesDisponibles();
            BigDecimal posterior = anterior.add(cantidad).setScale(QTY_SCALE, RoundingMode.HALF_UP);
            inventario.setUnidadesDisponibles(posterior);
            inventario.setActualizadoEn(LocalDateTime.now());
            movimiento(inventario, tipo, cantidad, cantidad, anterior, posterior, inventario.getCostoPromedio(), null,
                    "ANULACION_VENTA", documentoId, observacion, actor);
            inventarios.save(inventario);
        }
    }

    public void reintegrarDevolucionVenta(DetalleFacturaVenta detalle, BigDecimal cantidadPresentacionDevolver,
                                          Long devolucionId, Long usuarioId, String motivo) {
        Producto producto = detalle.getProducto();
        Bodega bodega = detalle.getFacturaVenta().getBodega();
        Usuario actor = usuario(usuarioId);
        BigDecimal factor = detalle.getFactorABase() == null ? BigDecimal.ONE : detalle.getFactorABase();
        BigDecimal cantidadBase = cantidadPresentacionDevolver.multiply(factor).setScale(QTY_SCALE, RoundingMode.HALF_UP);
        if (cantidadBase.signum() <= 0) {
            throw new IllegalArgumentException("La cantidad a reintegrar debe ser mayor que cero");
        }
        Inventario inventario = obtenerOBloquear(producto, bodega);
        TipoMovimientoInventario tipo = tipos("DEVOLUCION_VENTA");
        String observacion = (motivo == null || motivo.isBlank())
                ? "Devolución venta " + detalle.getFacturaVenta().getConsecutivo()
                : "Devolución venta " + detalle.getFacturaVenta().getConsecutivo() + ": " + motivo.trim();
        if (observacion.length() > 250) {
            observacion = observacion.substring(0, 250);
        }

        List<DetalleVentaLote> asignaciones = ventasLote.findAllByDetalleVenta_IdDetalleVenta(detalle.getIdDetalleVenta());
        if (!asignaciones.isEmpty()) {
            BigDecimal restante = cantidadBase;
            BigDecimal stock = inventario.getUnidadesDisponibles();
            for (DetalleVentaLote asignacion : asignaciones) {
                if (restante.signum() <= 0) break;
                InventarioLote lote = asignacion.getLote();
                BigDecimal espacioEnLote = lote.getCantidadInicial().subtract(lote.getCantidadDisponible())
                        .max(BigDecimal.ZERO).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                BigDecimal tope = asignacion.getCantidadBase().min(espacioEnLote);
                BigDecimal reintegro = restante.min(tope).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                if (reintegro.signum() <= 0) continue;
                lote.setCantidadDisponible(lote.getCantidadDisponible().add(reintegro).setScale(QTY_SCALE, RoundingMode.HALF_UP));
                lotes.save(lote);
                BigDecimal anterior = stock;
                stock = stock.add(reintegro).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                movimiento(inventario, tipo, reintegro, reintegro, anterior, stock, asignacion.getCostoUnitario(), lote,
                        "DEVOLUCION_VENTA", devolucionId, observacion, actor);
                restante = restante.subtract(reintegro).setScale(QTY_SCALE, RoundingMode.HALF_UP);
            }
            if (restante.signum() > 0) {
                BigDecimal anterior = stock;
                stock = stock.add(restante).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                movimiento(inventario, tipo, restante, restante, anterior, stock, inventario.getCostoPromedio(), null,
                        "DEVOLUCION_VENTA", devolucionId, observacion, actor);
            }
            inventario.setUnidadesDisponibles(stock);
            inventario.setActualizadoEn(LocalDateTime.now());
            inventarios.save(inventario);
        } else {
            BigDecimal anterior = inventario.getUnidadesDisponibles();
            BigDecimal posterior = anterior.add(cantidadBase).setScale(QTY_SCALE, RoundingMode.HALF_UP);
            inventario.setUnidadesDisponibles(posterior);
            inventario.setActualizadoEn(LocalDateTime.now());
            movimiento(inventario, tipo, cantidadBase, cantidadBase, anterior, posterior, inventario.getCostoPromedio(), null,
                    "DEVOLUCION_VENTA", devolucionId, observacion, actor);
            inventarios.save(inventario);
        }
    }

    public void registrarSalidaDevolucionCompra(DetalleFacturaCompra detalle, Long bodegaId,
                                                BigDecimal cantidadPresentacionDevolver, Long devolucionId,
                                                Long usuarioId, String motivo) {
        Producto producto = detalle.getProducto();
        Bodega bodega = bodega(bodegaId);
        if (!Boolean.TRUE.equals(bodega.getActivo())) {
            throw new IllegalArgumentException("La bodega de salida está inactiva");
        }
        Usuario actor = usuario(usuarioId);
        if (actor != null && !java.util.Objects.equals(actor.getEmpresa().getIdEmpresa(), bodega.getSucursal().getEmpresa().getIdEmpresa())) {
            throw new org.springframework.security.access.AccessDeniedException("La bodega no pertenece a la empresa del usuario");
        }
        BigDecimal factor = detalle.getFactorABase() == null ? BigDecimal.ONE : detalle.getFactorABase();
        BigDecimal cantidadBase = cantidadPresentacionDevolver.multiply(factor).setScale(QTY_SCALE, RoundingMode.HALF_UP);
        if (cantidadBase.signum() <= 0) {
            throw new IllegalArgumentException("La cantidad a devolver debe ser mayor que cero");
        }
        String observacion = (motivo == null || motivo.isBlank())
                ? "Devolución compra " + detalle.getFacturaCompra().getNumeroFactura()
                : "Devolución compra " + detalle.getFacturaCompra().getNumeroFactura() + ": " + motivo.trim();
        if (observacion.length() > 250) {
            observacion = observacion.substring(0, 250);
        }
        registrarSalida(producto, bodega, cantidadBase, "DEVOLUCION_COMPRA", "DEVOLUCION_COMPRA",
                devolucionId, observacion, actor, null);
    }

    public void registrarSalidaTransferencia(Producto producto, Bodega bodegaOrigen, BigDecimal cantidad,
                                             Long transferenciaId, Long usuarioId, String observacion) {
        if (!Boolean.TRUE.equals(producto.getActivo()) || !Boolean.TRUE.equals(bodegaOrigen.getActivo())) {
            throw new IllegalArgumentException("El producto y la bodega de origen deben estar activos");
        }
        BigDecimal qty = cantidad.setScale(QTY_SCALE, RoundingMode.HALF_UP);
        if (qty.signum() <= 0) {
            throw new IllegalArgumentException("La cantidad a despachar debe ser mayor que cero");
        }
        String obs = truncarObs((observacion == null || observacion.isBlank())
                ? "Despacho transferencia #" + transferenciaId
                : "Transferencia #" + transferenciaId + ": " + observacion.trim());
        registrarSalida(producto, bodegaOrigen, qty, "TRANSFERENCIA_SALIDA", "TRANSFERENCIA",
                transferenciaId, obs, usuario(usuarioId), null);
    }

    public void registrarEntradaTransferencia(Producto producto, Bodega bodegaDestino, BigDecimal cantidadRecibida,
                                              Long transferenciaId, Long usuarioId, String observacion) {
        if (!Boolean.TRUE.equals(bodegaDestino.getActivo())) {
            throw new IllegalArgumentException("La bodega de destino está inactiva");
        }
        BigDecimal qty = cantidadRecibida.setScale(QTY_SCALE, RoundingMode.HALF_UP);
        if (qty.signum() <= 0) {
            throw new IllegalArgumentException("La cantidad a recibir debe ser mayor que cero");
        }
        Usuario actor = usuario(usuarioId);
        Inventario inventarioDestino = obtenerOBloquear(producto, bodegaDestino);
        TipoMovimientoInventario tipo = tipos("TRANSFERENCIA_ENTRADA");
        String obs = truncarObs((observacion == null || observacion.isBlank())
                ? "Recepción transferencia #" + transferenciaId
                : "Recepción transferencia #" + transferenciaId + ": " + observacion.trim());

        List<MovimientoInventario> salidas = movimientos.findByDocumentoYTipo("TRANSFERENCIA", transferenciaId, "TRANSFERENCIA_SALIDA")
                .stream()
                .filter(m -> m.getInventario().getProducto().getIdProducto().equals(producto.getIdProducto()))
                .toList();

        if (Boolean.TRUE.equals(producto.getControlaVencimiento()) && !salidas.isEmpty()) {
            BigDecimal restante = qty;
            for (MovimientoInventario salida : salidas) {
                if (restante.signum() <= 0) break;
                BigDecimal toma = salida.getCantidad().min(restante).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                if (toma.signum() <= 0) continue;
                InventarioLote loteOrigen = salida.getLote();
                BigDecimal costo = salida.getCostoUnitario() == null
                        ? BigDecimal.ZERO.setScale(COST_SCALE)
                        : salida.getCostoUnitario().setScale(COST_SCALE, RoundingMode.HALF_UP);
                InventarioLote loteDestino = null;
                if (loteOrigen != null) {
                    loteDestino = new InventarioLote();
                    loteDestino.setProducto(producto);
                    loteDestino.setBodega(bodegaDestino);
                    loteDestino.setDetalleCompra(loteOrigen.getDetalleCompra());
                    loteDestino.setNumeroLote(loteOrigen.getNumeroLote());
                    loteDestino.setFechaFabricacion(loteOrigen.getFechaFabricacion());
                    loteDestino.setFechaVencimiento(loteOrigen.getFechaVencimiento());
                    loteDestino.setCantidadInicial(toma);
                    loteDestino.setCantidadDisponible(toma);
                    loteDestino.setCostoUnitario(costo);
                    loteDestino.setCreadoEn(LocalDateTime.now());
                    loteDestino = lotes.save(loteDestino);
                }
                entrada(inventarioDestino, tipo, toma, costo, loteDestino, "TRANSFERENCIA", transferenciaId, obs, actor);
                restante = restante.subtract(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP);
            }
            if (restante.signum() > 0) {
                entrada(inventarioDestino, tipo, restante, inventarioDestino.getCostoPromedio(), null,
                        "TRANSFERENCIA", transferenciaId, obs, actor);
            }
        } else {
            BigDecimal costoPonderado = calcularCostoPonderadoSalidas(salidas, inventarioDestino.getCostoPromedio());
            entrada(inventarioDestino, tipo, qty, costoPonderado, null, "TRANSFERENCIA", transferenciaId, obs, actor);
        }
    }

    public void reintegrarTransferenciaCancelada(Producto producto, Bodega bodegaOrigen, BigDecimal cantidadEnviada,
                                                 Long transferenciaId, Long usuarioId) {
        BigDecimal qty = cantidadEnviada.setScale(QTY_SCALE, RoundingMode.HALF_UP);
        if (qty.signum() <= 0) return;
        Usuario actor = usuario(usuarioId);
        Inventario inventarioOrigen = obtenerOBloquear(producto, bodegaOrigen);
        TipoMovimientoInventario tipo = tipos("TRANSFERENCIA_ENTRADA");
        String obs = "Cancelación transferencia #" + transferenciaId;

        List<MovimientoInventario> salidas = movimientos.findByDocumentoYTipo("TRANSFERENCIA", transferenciaId, "TRANSFERENCIA_SALIDA")
                .stream()
                .filter(m -> m.getInventario().getProducto().getIdProducto().equals(producto.getIdProducto()))
                .toList();

        if (!salidas.isEmpty() && salidas.stream().anyMatch(m -> m.getLote() != null)) {
            BigDecimal stock = inventarioOrigen.getUnidadesDisponibles();
            BigDecimal restante = qty;
            for (MovimientoInventario salida : salidas) {
                if (restante.signum() <= 0) break;
                BigDecimal toma = salida.getCantidad().min(restante).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                InventarioLote lote = salida.getLote();
                if (lote != null) {
                    BigDecimal nuevaDisp = lote.getCantidadDisponible().add(toma).min(lote.getCantidadInicial())
                            .setScale(QTY_SCALE, RoundingMode.HALF_UP);
                    lote.setCantidadDisponible(nuevaDisp);
                    lotes.save(lote);
                }
                BigDecimal anterior = stock;
                stock = stock.add(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                movimiento(inventarioOrigen, tipo, toma, toma, anterior, stock,
                        salida.getCostoUnitario(), lote, "TRANSFERENCIA_CANCELADA", transferenciaId, obs, actor);
                restante = restante.subtract(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP);
            }
            inventarioOrigen.setUnidadesDisponibles(stock);
            inventarioOrigen.setActualizadoEn(LocalDateTime.now());
            inventarios.save(inventarioOrigen);
        } else {
            BigDecimal costo = calcularCostoPonderadoSalidas(salidas, inventarioOrigen.getCostoPromedio());
            entrada(inventarioOrigen, tipo, qty, costo, null, "TRANSFERENCIA_CANCELADA", transferenciaId, obs, actor);
        }
    }

    private BigDecimal calcularCostoPonderadoSalidas(List<MovimientoInventario> salidas, BigDecimal fallback) {
        if (salidas == null || salidas.isEmpty()) {
            return fallback == null ? BigDecimal.ZERO.setScale(COST_SCALE) : fallback.setScale(COST_SCALE, RoundingMode.HALF_UP);
        }
        BigDecimal totalValor = BigDecimal.ZERO;
        BigDecimal totalCant = BigDecimal.ZERO;
        for (MovimientoInventario m : salidas) {
            if (m.getCantidad() == null || m.getCostoUnitario() == null) continue;
            totalValor = totalValor.add(m.getCantidad().multiply(m.getCostoUnitario()));
            totalCant = totalCant.add(m.getCantidad());
        }
        if (totalCant.signum() <= 0) {
            return fallback == null ? BigDecimal.ZERO.setScale(COST_SCALE) : fallback.setScale(COST_SCALE, RoundingMode.HALF_UP);
        }
        return totalValor.divide(totalCant, COST_SCALE, RoundingMode.HALF_UP);
    }

    private String truncarObs(String obs) {
        return obs.length() > 250 ? obs.substring(0, 250) : obs;
    }

    private List<AsignacionLote> registrarSalida(Producto producto, Bodega bodega, BigDecimal cantidad, String codigoTipo,
                                                  String documentoTipo, Long documentoId, String observacion,
                                                  Usuario usuario, DetalleFacturaVenta detalleVenta) {
        Inventario inventario = inventarios.findForUpdate(producto.getIdProducto(), bodega.getIdBodega())
                .orElseThrow(() -> new IllegalStateException("No existe saldo de inventario para producto " + producto.getSku() + " en bodega " + bodega.getCodigo()));
        BigDecimal disponible = inventario.getUnidadesDisponibles();
        if (disponible.compareTo(cantidad) < 0) throw new IllegalStateException("Stock insuficiente para " + producto.getSku());
        TipoMovimientoInventario tipo = tipos(codigoTipo);
        List<AsignacionLote> asignaciones = new ArrayList<>();
        if (Boolean.TRUE.equals(producto.getControlaVencimiento())) {
            List<InventarioLote> disponibles = lotes.findAvailableFefoForUpdate(producto.getIdProducto(), bodega.getIdBodega(), LocalDate.now());
            BigDecimal totalLotes = disponibles.stream().map(InventarioLote::getCantidadDisponible).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (totalLotes.compareTo(cantidad) < 0) throw new IllegalStateException("Lotes vigentes insuficientes para " + producto.getSku());
            BigDecimal restante = cantidad;
            BigDecimal stock = disponible;
            for (InventarioLote lote : disponibles) {
                if (restante.signum() == 0) break;
                BigDecimal toma = lote.getCantidadDisponible().min(restante).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                BigDecimal anterior = stock;
                stock = stock.subtract(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                lote.setCantidadDisponible(lote.getCantidadDisponible().subtract(toma));
                movimiento(inventario, tipo, toma, toma.negate(), anterior, stock, lote.getCostoUnitario(), lote,
                        documentoTipo, documentoId, observacion, usuario);
                if (detalleVenta != null) {
                    DetalleVentaLote asignacion = new DetalleVentaLote();
                    asignacion.setDetalleVenta(detalleVenta); asignacion.setLote(lote); asignacion.setCantidadBase(toma);
                    asignacion.setCostoUnitario(lote.getCostoUnitario()); asignacion.setCreadoEn(LocalDateTime.now());
                    ventasLote.save(asignacion);
                }
                asignaciones.add(new AsignacionLote(lote.getIdLote(), toma, lote.getCostoUnitario()));
                restante = restante.subtract(toma);
            }
            inventario.setUnidadesDisponibles(stock);
        } else {
            BigDecimal posterior = disponible.subtract(cantidad).setScale(QTY_SCALE, RoundingMode.HALF_UP);
            inventario.setUnidadesDisponibles(posterior);
            movimiento(inventario, tipo, cantidad, cantidad.negate(), disponible, posterior, inventario.getCostoPromedio(), null,
                    documentoTipo, documentoId, observacion, usuario);
        }
        inventario.setActualizadoEn(LocalDateTime.now());
        inventarios.save(inventario);
        return asignaciones;
    }

    private void entrada(Inventario i, TipoMovimientoInventario tipo, BigDecimal cantidad, BigDecimal costo,
                         InventarioLote lote, String documentoTipo, Long documentoId, String observacion, Usuario usuario) {
        BigDecimal anterior = i.getUnidadesDisponibles();
        BigDecimal posterior = anterior.add(cantidad).setScale(QTY_SCALE, RoundingMode.HALF_UP);
        BigDecimal valorAnterior = anterior.multiply(i.getCostoPromedio());
        BigDecimal valorEntrada = cantidad.multiply(costo);
        BigDecimal nuevoCosto = posterior.signum() == 0 ? BigDecimal.ZERO
                : valorAnterior.add(valorEntrada).divide(posterior, COST_SCALE, RoundingMode.HALF_UP);
        i.setUnidadesDisponibles(posterior); i.setCostoPromedio(nuevoCosto); i.setActualizadoEn(LocalDateTime.now());
        movimiento(i, tipo, cantidad, cantidad, anterior, posterior, costo, lote, documentoTipo, documentoId, observacion, usuario);
        inventarios.save(i);
    }

    private InventarioLote crearLote(Producto producto, Bodega bodega, DetalleFacturaCompra detalle, String numero,
                                     LocalDate fabricacion, LocalDate vencimiento, BigDecimal cantidad, BigDecimal costo) {
        if (vencimiento.isBefore(LocalDate.now())) throw new IllegalArgumentException("No se puede ingresar un lote vencido");
        InventarioLote lote = new InventarioLote();
        lote.setProducto(producto); lote.setBodega(bodega); lote.setDetalleCompra(detalle); lote.setNumeroLote(numero);
        lote.setFechaFabricacion(fabricacion); lote.setFechaVencimiento(vencimiento);
        lote.setCantidadInicial(cantidad); lote.setCantidadDisponible(cantidad); lote.setCostoUnitario(costo); lote.setCreadoEn(LocalDateTime.now());
        return lotes.save(lote);
    }

    private void movimiento(Inventario i, TipoMovimientoInventario tipo, BigDecimal cantidad, BigDecimal firmada,
                            BigDecimal anterior, BigDecimal posterior, BigDecimal costo, InventarioLote lote,
                            String documentoTipo, Long documentoId, String observacion, Usuario usuario) {
        MovimientoInventario m = new MovimientoInventario();
        m.setInventario(i); m.setTipoMovimiento(tipo); m.setCantidad(cantidad); m.setCantidadFirmada(firmada);
        m.setStockAnterior(anterior); m.setStockPosterior(posterior); m.setCostoUnitario(costo); m.setLote(lote);
        m.setDocumentoTipo(documentoTipo); m.setDocumentoId(documentoId); m.setObservacion(observacion);
        m.setUsuario(usuario); m.setFechaMovimiento(LocalDateTime.now()); m.setCreadoEn(LocalDateTime.now());
        movimientos.save(m);
    }

    private Inventario obtenerOBloquear(Producto producto, Bodega bodega) {
        return inventarios.findForUpdate(producto.getIdProducto(), bodega.getIdBodega()).orElseGet(() -> {
            Inventario i = new Inventario(); i.setProducto(producto); i.setBodega(bodega);
            i.setUnidadesDisponibles(BigDecimal.ZERO.setScale(QTY_SCALE)); i.setCostoPromedio(BigDecimal.ZERO.setScale(COST_SCALE));
            i.setActualizadoEn(LocalDateTime.now());
            try {
                return inventarios.saveAndFlush(i);
            } catch (DataIntegrityViolationException concurrentInsert) {
                return inventarios.findForUpdate(producto.getIdProducto(), bodega.getIdBodega())
                        .orElseThrow(() -> concurrentInsert);
            }
        });
    }
    private Producto producto(Long id) { return productos.findById(id).orElseThrow(() -> new NoSuchElementException("No existe producto " + id)); }
    private Bodega bodega(Long id) { return bodegas.findById(id).orElseThrow(() -> new NoSuchElementException("No existe bodega " + id)); }
    private Usuario usuario(Long id) { return id == null ? null : usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id)); }
    private void validarAccesoBodega(Long bodegaId, Long usuarioId) {
        Bodega bodega = bodega(bodegaId);
        Usuario actor = usuario(usuarioId);
        if (actor == null || !Boolean.TRUE.equals(actor.getActivo())
                || !java.util.Objects.equals(actor.getEmpresa().getIdEmpresa(), bodega.getSucursal().getEmpresa().getIdEmpresa()))
            throw new org.springframework.security.access.AccessDeniedException("El usuario no puede consultar inventario de otra empresa");
    }
    private TipoMovimientoInventario tipos(String codigo) { return tipos.findByCodigoAndActivoTrue(codigo).orElseThrow(() -> new IllegalStateException("No existe tipo de movimiento activo " + codigo)); }
    private StockResponse stock(Inventario i) {
        Producto p = i.getProducto();
        return new StockResponse(
                p.getIdProducto(),
                i.getBodega().getIdBodega(),
                i.getUnidadesDisponibles(),
                i.getCostoPromedio(),
                p.getSku(),
                p.getDescripcion(),
                Boolean.TRUE.equals(p.getControlaVencimiento()),
                Boolean.TRUE.equals(p.getPermiteFraccion()),
                i.getActualizadoEn());
    }

    private LoteInventarioResponse loteResponse(InventarioLote l, LocalDate hoy) {
        Producto p = l.getProducto();
        LocalDate venc = l.getFechaVencimiento();
        boolean vencido = venc != null && venc.isBefore(hoy);
        boolean proximoAVencer = venc != null && !vencido && !venc.isAfter(hoy.plusDays(30));
        return new LoteInventarioResponse(
                l.getIdLote(),
                p.getIdProducto(),
                p.getSku(),
                p.getDescripcion(),
                l.getBodega().getIdBodega(),
                l.getNumeroLote(),
                l.getFechaFabricacion(),
                venc,
                l.getCantidadInicial(),
                l.getCantidadDisponible(),
                l.getCostoUnitario(),
                vencido,
                proximoAVencer);
    }

    public record AsignacionLote(Long loteId, BigDecimal cantidad, BigDecimal costoUnitario) { }
}
