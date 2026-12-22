package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoComponente;
import com.codevision.pos.domain.entity.inventario.EnsambleCompuesto;
import com.codevision.pos.domain.entity.inventario.Inventario;
import com.codevision.pos.domain.entity.inventario.InventarioLote;
import com.codevision.pos.domain.entity.inventario.MovimientoInventario;
import com.codevision.pos.domain.entity.inventario.TipoMovimientoInventario;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.catalogo.ProductoComponenteRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.inventario.EnsambleCompuestoRepository;
import com.codevision.pos.domain.repository.inventario.InventarioLoteRepository;
import com.codevision.pos.domain.repository.inventario.InventarioRepository;
import com.codevision.pos.domain.repository.inventario.MovimientoInventarioRepository;
import com.codevision.pos.domain.repository.inventario.TipoMovimientoInventarioRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.dto.inventario.DisponibilidadCompuestoResponse;
import com.codevision.pos.domain.service.dto.inventario.DisponibilidadCompuestoResponse.ComponenteDisponibilidadResponse;
import com.codevision.pos.domain.service.dto.inventario.EnsambleCompuestoResponse;
import com.codevision.pos.domain.service.dto.inventario.OperacionCompuestoRequest;
import com.codevision.pos.domain.service.dto.producto.CrearProductoCompuestoRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoComponenteRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@Transactional
public class ProductoCompuestoService {
    private static final int QTY_SCALE = 3;
    private static final int COST_SCALE = 4;
    private static final BigDecimal ZERO_QTY = BigDecimal.ZERO.setScale(QTY_SCALE);
    private static final BigDecimal ZERO_COST = BigDecimal.ZERO.setScale(COST_SCALE);

    private final ProductoService productoService;
    private final ProductoRepository productos;
    private final ProductoComponenteRepository componentesRepo;
    private final InventarioRepository inventarios;
    private final InventarioLoteRepository lotes;
    private final MovimientoInventarioRepository movimientos;
    private final TipoMovimientoInventarioRepository tipos;
    private final EnsambleCompuestoRepository ensambles;
    private final BodegaRepository bodegas;
    private final UsuarioRepository usuarios;

    public ProductoCompuestoService(ProductoService productoService,
                                    ProductoRepository productos,
                                    ProductoComponenteRepository componentesRepo,
                                    InventarioRepository inventarios,
                                    InventarioLoteRepository lotes,
                                    MovimientoInventarioRepository movimientos,
                                    TipoMovimientoInventarioRepository tipos,
                                    EnsambleCompuestoRepository ensambles,
                                    BodegaRepository bodegas,
                                    UsuarioRepository usuarios) {
        this.productoService = productoService;
        this.productos = productos;
        this.componentesRepo = componentesRepo;
        this.inventarios = inventarios;
        this.lotes = lotes;
        this.movimientos = movimientos;
        this.tipos = tipos;
        this.ensambles = ensambles;
        this.bodegas = bodegas;
        this.usuarios = usuarios;
    }

    public ProductoResponse crearCompuesto(CrearProductoCompuestoRequest request, Long usuarioId) {
        if (request == null) {
            throw new IllegalArgumentException("Los datos del producto compuesto son obligatorios");
        }
        if (request.componentes() == null || request.componentes().isEmpty()) {
            throw new IllegalArgumentException("Un producto compuesto debe incluir al menos un producto componente");
        }

        // Validar componentes antes de persistir
        Set<Long> hijosVistos = new LinkedHashSet<>();
        List<Map.Entry<Producto, BigDecimal>> componentesValidados = new ArrayList<>();
        for (ProductoComponenteRequest comp : request.componentes()) {
            if (comp == null || comp.productoHijoId() == null || comp.cantidad() == null || comp.cantidad().signum() <= 0) {
                throw new IllegalArgumentException("Cada componente requiere un producto válido y cantidad mayor que cero");
            }
            if (!hijosVistos.add(comp.productoHijoId())) {
                throw new IllegalArgumentException("No puedes repetir el mismo producto componente en el compuesto");
            }
            Producto hijo = productos.findById(comp.productoHijoId())
                    .orElseThrow(() -> new NoSuchElementException("No existe producto componente " + comp.productoHijoId()));
            if (!Boolean.TRUE.equals(hijo.getActivo())) {
                throw new IllegalArgumentException("El producto componente " + hijo.getSku() + " está inactivo");
            }
            if (Boolean.TRUE.equals(hijo.getEsCompuesto())) {
                throw new IllegalArgumentException("No se permite anidar productos compuestos dentro de otro compuesto: " + hijo.getSku());
            }
            BigDecimal cant = comp.cantidad().setScale(QTY_SCALE, RoundingMode.HALF_UP);
            if (!Boolean.TRUE.equals(hijo.getPermiteFraccion()) && cant.stripTrailingZeros().scale() > 0) {
                throw new IllegalArgumentException("El componente " + hijo.getSku() + " no permite cantidades fraccionarias");
            }
            componentesValidados.add(Map.entry(hijo, cant));
        }

        BigDecimal cantidadInicial = request.cantidadInicial() == null
                ? ZERO_QTY
                : request.cantidadInicial().setScale(QTY_SCALE, RoundingMode.HALF_UP);
        if (cantidadInicial.signum() < 0) {
            throw new IllegalArgumentException("La cantidad inicial a armar no puede ser negativa");
        }
        if (cantidadInicial.signum() > 0) {
            validarCantidadEntera(cantidadInicial);
            if (request.bodegaId() == null) {
                throw new IllegalArgumentException("Debes indicar la bodega para armar las unidades iniciales del compuesto");
            }
        }

        // Crear el producto padre con las reglas del compuesto (sin fracción ni vencimiento propio)
        ProductoRequest baseReq = new ProductoRequest(
                request.sku(),
                request.descripcion(),
                request.nombreFactura(),
                request.marcaId(),
                request.categoriaId(),
                request.agrupacionId(),
                request.medidaInventarioId(),
                false,
                false,
                null,
                true,
                request.precioVenta(),
                null,
                request.motivoPrecio() == null || request.motivoPrecio().isBlank()
                        ? "Creación de producto compuesto"
                        : request.motivoPrecio(),
                request.codigosBarras(),
                List.of(),
                request.impuestos()
        );
        ProductoResponse creado = productoService.crear(baseReq, usuarioId);
        Producto padre = productos.findById(creado.id())
                .orElseThrow(() -> new IllegalStateException("No se pudo recuperar el producto compuesto creado"));
        padre.setEsCompuesto(Boolean.TRUE);
        productos.save(padre);

        LocalDateTime ahora = LocalDateTime.now();
        for (Map.Entry<Producto, BigDecimal> entry : componentesValidados) {
            ProductoComponente pc = new ProductoComponente();
            pc.setProductoPadre(padre);
            pc.setProductoHijo(entry.getKey());
            pc.setCantidad(entry.getValue());
            pc.setActivo(Boolean.TRUE);
            pc.setCreadoEn(ahora);
            componentesRepo.save(pc);
        }

        if (cantidadInicial.signum() > 0) {
            String obs = (request.observacionArmado() == null || request.observacionArmado().isBlank())
                    ? "Armado inicial al crear producto compuesto " + padre.getSku()
                    : request.observacionArmado().trim();
            armar(padre.getIdProducto(), new OperacionCompuestoRequest(request.bodegaId(), cantidadInicial, obs), usuarioId);
        }

        return productoService.buscarPorId(padre.getIdProducto());
    }

    public EnsambleCompuestoResponse armar(Long productoCompuestoId, OperacionCompuestoRequest request, Long usuarioId) {
        if (request == null || request.bodegaId() == null || request.cantidad() == null || request.cantidad().signum() <= 0) {
            throw new IllegalArgumentException("Bodega y cantidad entera positiva son obligatorias para armar");
        }
        BigDecimal cantidad = request.cantidad().setScale(QTY_SCALE, RoundingMode.HALF_UP);
        validarCantidadEntera(cantidad);

        Producto compuesto = exigirCompuesto(productoCompuestoId);
        if (!Boolean.TRUE.equals(compuesto.getActivo())) {
            throw new IllegalStateException("El producto compuesto " + compuesto.getSku() + " está inactivo");
        }
        Bodega bodega = exigirBodegaActiva(request.bodegaId());
        Usuario actor = exigirUsuarioEmpresa(usuarioId, bodega);

        List<ProductoComponente> componentes = exigirComponentesActivos(productoCompuestoId);
        for (ProductoComponente comp : componentes) {
            if (!Boolean.TRUE.equals(comp.getProductoHijo().getActivo())) {
                throw new IllegalStateException("El componente " + comp.getProductoHijo().getSku() + " está inactivo");
            }
        }

        // Bloqueo determinista por idProducto ascendente para prevenir deadlocks
        Map<Long, Inventario> bloqueados = bloquearInventariosEnOrden(compuesto, componentes, bodega);

        // Validar disponibilidad libre de todos los componentes antes de mutar
        for (ProductoComponente comp : componentes) {
            Producto hijo = comp.getProductoHijo();
            BigDecimal requerido = cantidad.multiply(comp.getCantidad()).setScale(QTY_SCALE, RoundingMode.HALF_UP);
            Inventario invHijo = bloqueados.get(hijo.getIdProducto());
            BigDecimal libre = invHijo.getUnidadesDisponibles();
            if (libre.compareTo(requerido) < 0) {
                BigDecimal maxArmable = libre.divide(comp.getCantidad(), 0, RoundingMode.FLOOR);
                throw new IllegalStateException("Stock libre insuficiente de " + hijo.getSku()
                        + " (" + hijo.getDescripcion() + "): disponible " + libre.stripTrailingZeros().toPlainString()
                        + ", requerido " + requerido.stripTrailingZeros().toPlainString()
                        + " (máximo armable: " + maxArmable.toPlainString() + ")");
            }
        }

        EnsambleCompuesto ensamble = new EnsambleCompuesto();
        ensamble.setProductoCompuesto(compuesto);
        ensamble.setBodega(bodega);
        ensamble.setTipoOperacion("ARMADO");
        ensamble.setCantidad(cantidad);
        ensamble.setObservacion(truncarObs(request.observacion() == null || request.observacion().isBlank()
                ? "Armado de " + compuesto.getSku()
                : request.observacion().trim()));
        ensamble.setUsuario(actor);
        ensamble.setFechaOperacion(LocalDateTime.now());
        ensamble = ensambles.save(ensamble);

        TipoMovimientoInventario tipoReserva = exigirTipo("RESERVA_COMPUESTO");
        TipoMovimientoInventario tipoArmado = exigirTipo("ARMADO_ENTRADA");
        LocalDate hoy = LocalDate.now();
        String obsReserva = truncarObs("Reserva para armado #" + ensamble.getIdEnsamble() + " de " + compuesto.getSku());

        // Reservar cada componente (y sus lotes FEFO si controla vencimiento)
        for (ProductoComponente comp : componentes) {
            Producto hijo = comp.getProductoHijo();
            BigDecimal requerido = cantidad.multiply(comp.getCantidad()).setScale(QTY_SCALE, RoundingMode.HALF_UP);
            Inventario invHijo = bloqueados.get(hijo.getIdProducto());

            if (Boolean.TRUE.equals(hijo.getControlaVencimiento())) {
                List<InventarioLote> disponibles = lotes.findAvailableFefoForUpdate(hijo.getIdProducto(), bodega.getIdBodega(), hoy);
                BigDecimal totalLotes = disponibles.stream().map(InventarioLote::getCantidadDisponible).reduce(BigDecimal.ZERO, BigDecimal::add);
                if (totalLotes.compareTo(requerido) < 0) {
                    throw new IllegalStateException("Lotes vigentes insuficientes para reservar " + hijo.getSku());
                }
                BigDecimal restante = requerido;
                BigDecimal stockLibre = invHijo.getUnidadesDisponibles();
                for (InventarioLote lote : disponibles) {
                    if (restante.signum() <= 0) break;
                    BigDecimal toma = lote.getCantidadDisponible().min(restante).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                    BigDecimal anterior = stockLibre;
                    stockLibre = stockLibre.subtract(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                    lote.setCantidadDisponible(lote.getCantidadDisponible().subtract(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP));
                    lote.setCantidadReservada(seguro(lote.getCantidadReservada()).add(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP));
                    lotes.save(lote);
                    registrarMovimiento(invHijo, tipoReserva, toma, toma.negate(), anterior, stockLibre,
                            lote.getCostoUnitario(), lote, "ENSAMBLE_COMPUESTO", ensamble.getIdEnsamble(), obsReserva, actor);
                    restante = restante.subtract(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                }
                invHijo.setUnidadesDisponibles(stockLibre);
            } else {
                BigDecimal anterior = invHijo.getUnidadesDisponibles();
                BigDecimal posterior = anterior.subtract(requerido).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                invHijo.setUnidadesDisponibles(posterior);
                registrarMovimiento(invHijo, tipoReserva, requerido, requerido.negate(), anterior, posterior,
                        invHijo.getCostoPromedio(), null, "ENSAMBLE_COMPUESTO", ensamble.getIdEnsamble(), obsReserva, actor);
            }
            invHijo.setUnidadesReservadas(seguro(invHijo.getUnidadesReservadas()).add(requerido).setScale(QTY_SCALE, RoundingMode.HALF_UP));
            invHijo.setActualizadoEn(LocalDateTime.now());
            inventarios.save(invHijo);
        }

        // Sumar stock armado al compuesto (costo_promedio = 0 para no duplicar valoración contable)
        Inventario invCompuesto = bloqueados.get(compuesto.getIdProducto());
        BigDecimal anteriorComp = invCompuesto.getUnidadesDisponibles();
        BigDecimal posteriorComp = anteriorComp.add(cantidad).setScale(QTY_SCALE, RoundingMode.HALF_UP);
        invCompuesto.setUnidadesDisponibles(posteriorComp);
        invCompuesto.setCostoPromedio(ZERO_COST);
        invCompuesto.setActualizadoEn(LocalDateTime.now());
        inventarios.save(invCompuesto);
        registrarMovimiento(invCompuesto, tipoArmado, cantidad, cantidad, anteriorComp, posteriorComp,
                ZERO_COST, null, "ENSAMBLE_COMPUESTO", ensamble.getIdEnsamble(), ensamble.getObservacion(), actor);

        return mapearEnsamble(ensamble, posteriorComp);
    }

    public EnsambleCompuestoResponse descomponer(Long productoCompuestoId, OperacionCompuestoRequest request, Long usuarioId) {
        if (request == null || request.bodegaId() == null || request.cantidad() == null || request.cantidad().signum() <= 0) {
            throw new IllegalArgumentException("Bodega y cantidad entera positiva son obligatorias para liberar/descomponer");
        }
        BigDecimal cantidad = request.cantidad().setScale(QTY_SCALE, RoundingMode.HALF_UP);
        validarCantidadEntera(cantidad);

        Producto compuesto = exigirCompuesto(productoCompuestoId);
        Bodega bodega = exigirBodegaActiva(request.bodegaId());
        Usuario actor = exigirUsuarioEmpresa(usuarioId, bodega);
        List<ProductoComponente> componentes = exigirComponentesActivos(productoCompuestoId);

        Map<Long, Inventario> bloqueados = bloquearInventariosEnOrden(compuesto, componentes, bodega);
        Inventario invCompuesto = bloqueados.get(compuesto.getIdProducto());
        if (invCompuesto.getUnidadesDisponibles().compareTo(cantidad) < 0) {
            throw new IllegalStateException("Solo hay " + invCompuesto.getUnidadesDisponibles().stripTrailingZeros().toPlainString()
                    + " unidades armadas de " + compuesto.getSku() + " disponibles para descomponer");
        }
        for (ProductoComponente comp : componentes) {
            BigDecimal aLiberar = cantidad.multiply(comp.getCantidad()).setScale(QTY_SCALE, RoundingMode.HALF_UP);
            Inventario invHijo = bloqueados.get(comp.getProductoHijo().getIdProducto());
            if (seguro(invHijo.getUnidadesReservadas()).compareTo(aLiberar) < 0) {
                throw new IllegalStateException("Saldo reservado inconsistente para componente " + comp.getProductoHijo().getSku());
            }
        }

        EnsambleCompuesto ensamble = new EnsambleCompuesto();
        ensamble.setProductoCompuesto(compuesto);
        ensamble.setBodega(bodega);
        ensamble.setTipoOperacion("DESCOMPOSICION");
        ensamble.setCantidad(cantidad);
        ensamble.setObservacion(truncarObs(request.observacion() == null || request.observacion().isBlank()
                ? "Descomposición / liberación de " + compuesto.getSku()
                : request.observacion().trim()));
        ensamble.setUsuario(actor);
        ensamble.setFechaOperacion(LocalDateTime.now());
        ensamble = ensambles.save(ensamble);

        TipoMovimientoInventario tipoDesarmado = exigirTipo("DESARMADO_SALIDA");
        TipoMovimientoInventario tipoLiberacion = exigirTipo("LIBERACION_COMPUESTO");

        // Descontar unidades armadas del compuesto
        BigDecimal anteriorComp = invCompuesto.getUnidadesDisponibles();
        BigDecimal posteriorComp = anteriorComp.subtract(cantidad).setScale(QTY_SCALE, RoundingMode.HALF_UP);
        invCompuesto.setUnidadesDisponibles(posteriorComp);
        invCompuesto.setActualizadoEn(LocalDateTime.now());
        inventarios.save(invCompuesto);
        registrarMovimiento(invCompuesto, tipoDesarmado, cantidad, cantidad.negate(), anteriorComp, posteriorComp,
                ZERO_COST, null, "ENSAMBLE_COMPUESTO", ensamble.getIdEnsamble(), ensamble.getObservacion(), actor);

        // Liberar reserva de cada componente y devolver a disponible (incluyendo lotes FEFO)
        String obsLib = truncarObs("Liberación por descomposición #" + ensamble.getIdEnsamble() + " de " + compuesto.getSku());
        for (ProductoComponente comp : componentes) {
            Producto hijo = comp.getProductoHijo();
            BigDecimal aLiberar = cantidad.multiply(comp.getCantidad()).setScale(QTY_SCALE, RoundingMode.HALF_UP);
            Inventario invHijo = bloqueados.get(hijo.getIdProducto());

            if (Boolean.TRUE.equals(hijo.getControlaVencimiento())) {
                List<InventarioLote> reservados = lotes.findReservedForReleaseForUpdate(hijo.getIdProducto(), bodega.getIdBodega());
                BigDecimal restante = aLiberar;
                BigDecimal stockLibre = invHijo.getUnidadesDisponibles();
                for (InventarioLote lote : reservados) {
                    if (restante.signum() <= 0) break;
                    BigDecimal toma = seguro(lote.getCantidadReservada()).min(restante).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                    if (toma.signum() <= 0) continue;
                    BigDecimal anterior = stockLibre;
                    stockLibre = stockLibre.add(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                    lote.setCantidadReservada(seguro(lote.getCantidadReservada()).subtract(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP));
                    lote.setCantidadDisponible(lote.getCantidadDisponible().add(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP));
                    lotes.save(lote);
                    registrarMovimiento(invHijo, tipoLiberacion, toma, toma, anterior, stockLibre,
                            lote.getCostoUnitario(), lote, "ENSAMBLE_COMPUESTO", ensamble.getIdEnsamble(), obsLib, actor);
                    restante = restante.subtract(toma).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                }
                if (restante.signum() > 0) {
                    BigDecimal anterior = stockLibre;
                    stockLibre = stockLibre.add(restante).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                    registrarMovimiento(invHijo, tipoLiberacion, restante, restante, anterior, stockLibre,
                            invHijo.getCostoPromedio(), null, "ENSAMBLE_COMPUESTO", ensamble.getIdEnsamble(), obsLib, actor);
                }
                invHijo.setUnidadesDisponibles(stockLibre);
            } else {
                BigDecimal anterior = invHijo.getUnidadesDisponibles();
                BigDecimal posterior = anterior.add(aLiberar).setScale(QTY_SCALE, RoundingMode.HALF_UP);
                invHijo.setUnidadesDisponibles(posterior);
                registrarMovimiento(invHijo, tipoLiberacion, aLiberar, aLiberar, anterior, posterior,
                        invHijo.getCostoPromedio(), null, "ENSAMBLE_COMPUESTO", ensamble.getIdEnsamble(), obsLib, actor);
            }
            invHijo.setUnidadesReservadas(seguro(invHijo.getUnidadesReservadas()).subtract(aLiberar).setScale(QTY_SCALE, RoundingMode.HALF_UP));
            invHijo.setActualizadoEn(LocalDateTime.now());
            inventarios.save(invHijo);
        }

        return mapearEnsamble(ensamble, posteriorComp);
    }

    @Transactional(readOnly = true)
    public DisponibilidadCompuestoResponse consultarDisponibilidad(Long productoCompuestoId, Long bodegaId, Long usuarioId) {
        Producto compuesto = exigirCompuesto(productoCompuestoId);
        Bodega bodega = bodegas.findById(bodegaId).orElseThrow(() -> new NoSuchElementException("No existe bodega " + bodegaId));
        exigirUsuarioEmpresa(usuarioId, bodega);

        List<ProductoComponente> componentes = exigirComponentesActivos(productoCompuestoId);
        BigDecimal armadas = inventarios.findByProducto_IdProductoAndBodega_IdBodega(productoCompuestoId, bodegaId)
                .map(Inventario::getUnidadesDisponibles)
                .orElse(ZERO_QTY);

        BigDecimal maxArmable = null;
        BigDecimal costoReferencia = ZERO_COST;
        List<ComponenteDisponibilidadResponse> detalles = new ArrayList<>();

        for (ProductoComponente comp : componentes) {
            Producto hijo = comp.getProductoHijo();
            Inventario invHijo = inventarios.findByProducto_IdProductoAndBodega_IdBodega(hijo.getIdProducto(), bodegaId).orElse(null);
            BigDecimal libre = invHijo == null ? ZERO_QTY : invHijo.getUnidadesDisponibles();
            BigDecimal reservado = invHijo == null ? ZERO_QTY : seguro(invHijo.getUnidadesReservadas());
            BigDecimal costo = invHijo == null ? ZERO_COST : invHijo.getCostoPromedio();
            BigDecimal maxPorComp = libre.divide(comp.getCantidad(), 0, RoundingMode.FLOOR);

            if (maxArmable == null || maxPorComp.compareTo(maxArmable) < 0) {
                maxArmable = maxPorComp;
            }
            costoReferencia = costoReferencia.add(comp.getCantidad().multiply(costo)).setScale(COST_SCALE, RoundingMode.HALF_UP);
            detalles.add(new ComponenteDisponibilidadResponse(
                    hijo.getIdProducto(),
                    hijo.getSku(),
                    hijo.getDescripcion(),
                    comp.getCantidad(),
                    libre,
                    reservado,
                    costo,
                    maxPorComp));
        }

        return new DisponibilidadCompuestoResponse(
                compuesto.getIdProducto(),
                compuesto.getSku(),
                compuesto.getDescripcion(),
                bodegaId,
                armadas,
                maxArmable == null ? BigDecimal.ZERO : maxArmable,
                costoReferencia,
                List.copyOf(detalles));
    }

    @Transactional(readOnly = true)
    public Page<EnsambleCompuestoResponse> historialEnsambles(Long productoCompuestoId, Long bodegaId, Pageable pageable, Long usuarioId) {
        Producto compuesto = exigirCompuesto(productoCompuestoId);
        Bodega bodega = bodegas.findById(bodegaId).orElseThrow(() -> new NoSuchElementException("No existe bodega " + bodegaId));
        exigirUsuarioEmpresa(usuarioId, bodega);
        BigDecimal armadas = inventarios.findByProducto_IdProductoAndBodega_IdBodega(productoCompuestoId, bodegaId)
                .map(Inventario::getUnidadesDisponibles)
                .orElse(ZERO_QTY);
        return ensambles.findAllByProductoCompuesto_IdProductoAndBodega_IdBodegaOrderByFechaOperacionDesc(
                        compuesto.getIdProducto(), bodegaId, pageable)
                .map(e -> mapearEnsamble(e, armadas));
    }

    private Map<Long, Inventario> bloquearInventariosEnOrden(Producto compuesto, List<ProductoComponente> componentes, Bodega bodega) {
        Map<Long, Producto> porId = new TreeMap<>();
        porId.put(compuesto.getIdProducto(), compuesto);
        for (ProductoComponente comp : componentes) {
            porId.put(comp.getProductoHijo().getIdProducto(), comp.getProductoHijo());
        }
        Map<Long, Inventario> result = new LinkedHashMap<>();
        for (Producto p : porId.values()) {
            result.put(p.getIdProducto(), obtenerOBloquear(p, bodega));
        }
        return result;
    }

    private Inventario obtenerOBloquear(Producto producto, Bodega bodega) {
        return inventarios.findForUpdate(producto.getIdProducto(), bodega.getIdBodega()).orElseGet(() -> {
            Inventario i = new Inventario();
            i.setProducto(producto);
            i.setBodega(bodega);
            i.setUnidadesDisponibles(ZERO_QTY);
            i.setUnidadesReservadas(ZERO_QTY);
            i.setCostoPromedio(ZERO_COST);
            i.setActualizadoEn(LocalDateTime.now());
            try {
                return inventarios.saveAndFlush(i);
            } catch (DataIntegrityViolationException concurrentInsert) {
                return inventarios.findForUpdate(producto.getIdProducto(), bodega.getIdBodega())
                        .orElseThrow(() -> concurrentInsert);
            }
        });
    }

    private void registrarMovimiento(Inventario inv, TipoMovimientoInventario tipo, BigDecimal cantidad, BigDecimal firmada,
                                     BigDecimal anterior, BigDecimal posterior, BigDecimal costo, InventarioLote lote,
                                     String docTipo, Long docId, String obs, Usuario actor) {
        MovimientoInventario m = new MovimientoInventario();
        m.setInventario(inv);
        m.setTipoMovimiento(tipo);
        m.setCantidad(cantidad);
        m.setCantidadFirmada(firmada);
        m.setStockAnterior(anterior);
        m.setStockPosterior(posterior);
        m.setCostoUnitario(costo);
        m.setLote(lote);
        m.setDocumentoTipo(docTipo);
        m.setDocumentoId(docId);
        m.setObservacion(obs);
        m.setUsuario(actor);
        m.setFechaMovimiento(LocalDateTime.now());
        m.setCreadoEn(LocalDateTime.now());
        movimientos.save(m);
    }

    private Producto exigirCompuesto(Long id) {
        Producto p = productos.findById(id).orElseThrow(() -> new NoSuchElementException("No existe producto " + id));
        if (!Boolean.TRUE.equals(p.getEsCompuesto())) {
            throw new IllegalArgumentException("El producto " + p.getSku() + " no es un producto compuesto");
        }
        return p;
    }

    private List<ProductoComponente> exigirComponentesActivos(Long padreId) {
        List<ProductoComponente> list = componentesRepo.findAllActivosPorPadre(padreId);
        if (list.isEmpty()) {
            throw new IllegalStateException("El producto compuesto no tiene componentes registrados");
        }
        return list;
    }

    private Bodega exigirBodegaActiva(Long bodegaId) {
        Bodega b = bodegas.findById(bodegaId).orElseThrow(() -> new NoSuchElementException("No existe bodega " + bodegaId));
        if (!Boolean.TRUE.equals(b.getActivo())) {
            throw new IllegalArgumentException("La bodega debe estar activa");
        }
        return b;
    }

    private Usuario exigirUsuarioEmpresa(Long usuarioId, Bodega bodega) {
        if (usuarioId == null) {
            throw new AccessDeniedException("Se requiere un usuario autenticado");
        }
        Usuario u = usuarios.findById(usuarioId).orElseThrow(() -> new NoSuchElementException("No existe usuario " + usuarioId));
        if (!Boolean.TRUE.equals(u.getActivo())
                || !Objects.equals(u.getEmpresa().getIdEmpresa(), bodega.getSucursal().getEmpresa().getIdEmpresa())) {
            throw new AccessDeniedException("El usuario no puede operar inventario de otra empresa");
        }
        return u;
    }

    private TipoMovimientoInventario exigirTipo(String codigo) {
        return tipos.findByCodigoAndActivoTrue(codigo)
                .orElseThrow(() -> new IllegalStateException("No existe tipo de movimiento activo " + codigo));
    }

    private void validarCantidadEntera(BigDecimal cantidad) {
        if (cantidad.stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException("Los productos compuestos solo admiten cantidades enteras");
        }
    }

    private BigDecimal seguro(BigDecimal v) {
        return v == null ? ZERO_QTY : v;
    }

    private String truncarObs(String obs) {
        return obs.length() > 250 ? obs.substring(0, 250) : obs;
    }

    private EnsambleCompuestoResponse mapearEnsamble(EnsambleCompuesto e, BigDecimal armadasResultantes) {
        return new EnsambleCompuestoResponse(
                e.getIdEnsamble(),
                e.getProductoCompuesto().getIdProducto(),
                e.getProductoCompuesto().getSku(),
                e.getProductoCompuesto().getDescripcion(),
                e.getBodega().getIdBodega(),
                e.getTipoOperacion(),
                e.getCantidad(),
                armadasResultantes,
                e.getObservacion(),
                e.getFechaOperacion());
    }
}
