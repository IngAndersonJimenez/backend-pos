package com.codevision.pos.domain.service.compra;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoPresentacion;
import com.codevision.pos.domain.entity.inventario.Inventario;
import com.codevision.pos.domain.entity.inventario.ProductoAbastecimiento;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.ProductoProveedor;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.compras.DetalleOrdenCompraRepository;
import com.codevision.pos.domain.repository.inventario.InventarioRepository;
import com.codevision.pos.domain.repository.inventario.ProductoAbastecimientoRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ProductoProveedorRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.service.CompraService;
import com.codevision.pos.domain.service.dto.compra.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Servicio de sugerido de compras (Fase 1) basado en tablas existentes de SuperV2:
 * inventario, producto_abastecimiento, producto_proveedor y ventas pagadas.
 * No requiere migraciones de BD.
 */
@Service
public class SugeridoCompraService {

    public static final int DEFAULT_MESES_HISTORIAL = 6;
    public static final int DEFAULT_DIAS_COBERTURA = 30;
    public static final String DEFAULT_TIPO_SUGERIDO = "INTERMEDIO";
    public static final BigDecimal DEFAULT_NIVEL_SERVICIO_Z = new BigDecimal("1.645"); // 95%
    public static final BigDecimal Z_CLASE_A = new BigDecimal("2.330"); // 99%
    public static final BigDecimal Z_CLASE_B = new BigDecimal("1.645"); // 95%
    public static final BigDecimal Z_CLASE_C = new BigDecimal("1.280"); // 90%
    private static final int DEFAULT_DIAS_REPOSICION = 7;
    private static final BigDecimal FACTOR_COBERTURA_TOTAL = new BigDecimal("1.25");
    private static final BigDecimal CIEN = new BigDecimal("100");
    private static final BigDecimal UMBRAL_ABC_A = new BigDecimal("80.00");
    private static final BigDecimal UMBRAL_ABC_B = new BigDecimal("95.00");

    private static final BigDecimal ZERO_QTY = new BigDecimal("0.000");
    private static final BigDecimal ZERO_COST = new BigDecimal("0.0000");
    private static final BigDecimal ZERO_MONEY = new BigDecimal("0.00");
    private static final BigDecimal ONE_FACTOR = new BigDecimal("1.000000");
    private static final DateTimeFormatter DOC_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final InventarioRepository inventarioRepository;
    private final ProductoAbastecimientoRepository abastecimientoRepository;
    private final ProductoProveedorRepository productoProveedorRepository;
    private final ProveedorRepository proveedorRepository;
    private final DetalleFacturaVentaRepository detalleVentaRepository;
    private final DetalleOrdenCompraRepository detalleOrdenCompraRepository;
    private final BodegaRepository bodegaRepository;
    private final UsuarioRepository usuarioRepository;
    private final CompraService compraService;
    private final ForecastStrategy forecastStrategy;

    public SugeridoCompraService(InventarioRepository inventarioRepository,
                                 ProductoAbastecimientoRepository abastecimientoRepository,
                                 ProductoProveedorRepository productoProveedorRepository,
                                 ProveedorRepository proveedorRepository,
                                 DetalleFacturaVentaRepository detalleVentaRepository,
                                 DetalleOrdenCompraRepository detalleOrdenCompraRepository,
                                 BodegaRepository bodegaRepository,
                                 UsuarioRepository usuarioRepository,
                                 CompraService compraService,
                                 ForecastStrategy forecastStrategy) {
        this.inventarioRepository = inventarioRepository;
        this.abastecimientoRepository = abastecimientoRepository;
        this.productoProveedorRepository = productoProveedorRepository;
        this.proveedorRepository = proveedorRepository;
        this.detalleVentaRepository = detalleVentaRepository;
        this.detalleOrdenCompraRepository = detalleOrdenCompraRepository;
        this.bodegaRepository = bodegaRepository;
        this.usuarioRepository = usuarioRepository;
        this.compraService = compraService;
        this.forecastStrategy = forecastStrategy;
    }

    @Transactional(readOnly = true)
    public SugeridoCompraResponse calcular(Long bodegaId,
                                           Long proveedorId,
                                           Integer mesesHistorialParam,
                                           Integer diasCoberturaParam,
                                           BigDecimal nivelServicioZParam,
                                           String tipoSugeridoParam,
                                           String claseAbcFiltro,
                                           Boolean soloReponer,
                                           String prioridadFiltro,
                                           String q,
                                           Long usuarioId) {
        return calcular(bodegaId, proveedorId, mesesHistorialParam, diasCoberturaParam,
                nivelServicioZParam, Boolean.FALSE, tipoSugeridoParam, claseAbcFiltro,
                soloReponer, prioridadFiltro, q, usuarioId);
    }

    @Transactional(readOnly = true)
    public SugeridoCompraResponse calcular(Long bodegaId,
                                           Long proveedorId,
                                           Integer mesesHistorialParam,
                                           Integer diasCoberturaParam,
                                           BigDecimal nivelServicioZParam,
                                           Boolean usarZPorAbcParam,
                                           String tipoSugeridoParam,
                                           String claseAbcFiltro,
                                           Boolean soloReponer,
                                           String prioridadFiltro,
                                           String q,
                                           Long usuarioId) {
        if (bodegaId == null) {
            throw new IllegalArgumentException("La bodega es obligatoria para calcular el sugerido de compras");
        }
        int mesesHistorial = normalizarMeses(mesesHistorialParam);
        int diasCobertura = normalizarDiasCobertura(diasCoberturaParam);
        BigDecimal nivelServicioZ = normalizarZ(nivelServicioZParam);
        boolean usarZPorAbc = Boolean.TRUE.equals(usarZPorAbcParam);
        String tipoSugerido = normalizarTipoSugerido(tipoSugeridoParam);
        String claseAbcNorm = (claseAbcFiltro == null || claseAbcFiltro.isBlank())
                ? null : claseAbcFiltro.trim().toUpperCase(Locale.ROOT);
        String query = (q == null || q.isBlank()) ? null : q.trim().toLowerCase(Locale.ROOT);
        String prioridadNorm = (prioridadFiltro == null || prioridadFiltro.isBlank())
                ? null : prioridadFiltro.trim().toUpperCase(Locale.ROOT);

        Usuario actor = validarUsuario(usuarioId);
        Bodega bodega = bodegaRepository.findById(bodegaId)
                .orElseThrow(() -> new NoSuchElementException("Bodega no encontrada: " + bodegaId));
        if (!Objects.equals(actor.getEmpresa().getIdEmpresa(), bodega.getSucursal().getEmpresa().getIdEmpresa())) {
            throw new AccessDeniedException("La bodega no pertenece a la empresa del usuario");
        }
        Long empresaId = actor.getEmpresa().getIdEmpresa();

        // 1. Precarga en batch (evita N+1).
        List<Inventario> inventarios = inventarioRepository.findAllActivosNoCompuestosByBodega(bodegaId);
        Map<Long, ProductoAbastecimiento> abastecimientoMap = abastecimientoRepository.findAllByIdBodega(bodegaId)
                .stream()
                .collect(Collectors.toMap(ProductoAbastecimiento::getIdProducto, a -> a, (a, b) -> a));

        Map<Long, List<ProductoProveedor>> proveedoresPorProducto = productoProveedorRepository
                .findAllActivosConPresentacion()
                .stream()
                .collect(Collectors.groupingBy(ProductoProveedor::getIdProducto));

        Map<Long, Proveedor> proveedoresMap = proveedorRepository.findAll()
                .stream()
                .collect(Collectors.toMap(Proveedor::getIdProveedor, p -> p, (a, b) -> a));

        Map<Long, BigDecimal> enTransitoMap = new HashMap<>();
        for (DetalleOrdenCompraRepository.StockEnTransitoProjection row :
                detalleOrdenCompraRepository.stockEnTransitoPorBodega(empresaId, bodegaId)) {
            if (row.getProductoId() != null && row.getCantidadBasePendiente() != null) {
                enTransitoMap.put(row.getProductoId(), safeQty(row.getCantidadBasePendiente()));
            }
        }

        // 2. Ventas mensuales cerradas (últimos N meses completos hasta el mes anterior al actual).
        YearMonth mesActual = YearMonth.now();
        YearMonth ultimoMesCerrado = mesActual.minusMonths(1);
        YearMonth primerMes = ultimoMesCerrado.minusMonths(mesesHistorial - 1L);
        LocalDateTime desde = primerMes.atDay(1).atStartOfDay();
        LocalDateTime hastaExclusiva = mesActual.atDay(1).atStartOfDay();

        Map<Long, Map<YearMonth, BigDecimal>> ventasMensuales = new HashMap<>();
        Map<Long, BigDecimal> valorVentaPorProducto = new HashMap<>();
        BigDecimal totalVentasBodega = ZERO_MONEY;
        for (DetalleFacturaVentaRepository.VentaMensualProductoProjection row :
                detalleVentaRepository.ventasMensualesPorBodega(empresaId, bodegaId, desde, hastaExclusiva)) {
            if (row.getProductoId() == null || row.getAnio() == null || row.getMes() == null) {
                continue;
            }
            YearMonth ym = YearMonth.of(row.getAnio(), row.getMes());
            BigDecimal qty = row.getCantidadVendida() == null ? BigDecimal.ZERO : row.getCantidadVendida();
            BigDecimal valor = row.getValorVendido() == null ? BigDecimal.ZERO : row.getValorVendido();
            ventasMensuales.computeIfAbsent(row.getProductoId(), k -> new HashMap<>())
                    .merge(ym, qty, BigDecimal::add);
            if (valor.signum() > 0) {
                valorVentaPorProducto.merge(row.getProductoId(), valor, BigDecimal::add);
                totalVentasBodega = totalVentasBodega.add(valor);
            }
        }

        // 2b. Fallback para tiendas nuevas / productos sin meses cerrados: ventas del mes en curso prorrateadas.
        LocalDate hoy = LocalDate.now();
        int diasTranscurridos = Math.max(1, hoy.getDayOfMonth());
        LocalDateTime inicioMesActual = mesActual.atDay(1).atStartOfDay();
        LocalDateTime finMesActualExclusivo = mesActual.plusMonths(1).atDay(1).atStartOfDay();

        Map<Long, BigDecimal> qtyMesActual = new HashMap<>();
        Map<Long, BigDecimal> valorMesActual = new HashMap<>();
        for (DetalleFacturaVentaRepository.VentaMesActualProjection row :
                detalleVentaRepository.ventasMesActualPorBodega(empresaId, bodegaId, inicioMesActual, finMesActualExclusivo)) {
            if (row.getProductoId() == null) {
                continue;
            }
            BigDecimal qty = row.getCantidadVendida() == null ? BigDecimal.ZERO : row.getCantidadVendida();
            BigDecimal valor = row.getValorVendido() == null ? BigDecimal.ZERO : row.getValorVendido();
            if (qty.signum() > 0) {
                qtyMesActual.put(row.getProductoId(), qty);
            }
            if (valor.signum() > 0) {
                valorMesActual.put(row.getProductoId(), valor);
            }
        }

        // Si no hubo ventas en meses cerrados, usar el valor del mes en curso para calcular la clasificación ABC.
        if (totalVentasBodega.signum() <= 0 && !valorMesActual.isEmpty()) {
            valorVentaPorProducto.putAll(valorMesActual);
            for (BigDecimal v : valorMesActual.values()) {
                totalVentasBodega = totalVentasBodega.add(v);
            }
        }

        // 2c. Clasificación ABC (Pareto 80 / 15 / 5 por valor de venta en la ventana).
        Map<Long, String> claseAbcMap = clasificarAbc(inventarios, valorVentaPorProducto, totalVentasBodega);
        int totalClaseA = 0;
        int totalClaseB = 0;
        int totalClaseC = 0;
        for (String cls : claseAbcMap.values()) {
            switch (cls) {
                case "A" -> totalClaseA++;
                case "B" -> totalClaseB++;
                default -> totalClaseC++;
            }
        }

        // 3. Evaluación por producto.
        List<SugeridoCompraItemResponse> todosItems = new ArrayList<>();
        int totalCriticos = 0;
        int totalPorAgotar = 0;
        int totalSobrestock = 0;
        int totalOk = 0;
        BigDecimal inversionMinimaTotal = ZERO_MONEY;
        BigDecimal inversionIntermediaTotal = ZERO_MONEY;
        BigDecimal inversionEscenarioTotal = ZERO_MONEY;
        BigDecimal inversionTotal = ZERO_MONEY;

        for (Inventario inv : inventarios) {
            Producto producto = inv.getProducto();
            Long productoId = producto.getIdProducto();

            if (query != null && !coincideBusqueda(producto, query)) {
                continue;
            }

            ProductoProveedor pp = seleccionarProveedor(proveedoresPorProducto.get(productoId), proveedorId);
            if (proveedorId != null && pp == null) {
                continue;
            }

            Proveedor proveedor = pp != null ? proveedoresMap.get(pp.getIdProveedor()) : null;
            ProductoAbastecimiento pa = abastecimientoMap.get(productoId);

            BigDecimal stockDisponible = safeQty(inv.getUnidadesDisponibles());
            BigDecimal stockEnTransito = enTransitoMap.getOrDefault(productoId, ZERO_QTY);
            BigDecimal stockEfectivo = stockDisponible.add(stockEnTransito).setScale(3, RoundingMode.HALF_UP);
            BigDecimal stockMinimo = pa != null ? safeQty(pa.getStockMinimo()) : ZERO_QTY;
            BigDecimal stockMaximo = pa != null && pa.getStockMaximo() != null ? safeQty(pa.getStockMaximo()) : null;
            BigDecimal cantidadSeguridadCfg = pa != null ? safeQty(pa.getCantidadSeguridad()) : ZERO_QTY;
            int diasReposicion = resolverDiasReposicion(pa, pp);

            String claseAbc = claseAbcMap.getOrDefault(productoId, "C");
            BigDecimal zAplicado = usarZPorAbc ? resolverZPorAbc(claseAbc) : nivelServicioZ;

            Map<YearMonth, BigDecimal> serieProducto = ventasMensuales.getOrDefault(productoId, Map.of());
            ForecastStrategy.ForecastResult forecast = forecastStrategy.evaluar(
                    serieProducto, ultimoMesCerrado, mesesHistorial, diasReposicion, diasCobertura, zAplicado
            );

            // Fallback: si el producto no tiene meses cerrados con venta pero sí vendió en el mes en curso, prorratear.
            boolean usandoMesActual = false;
            if (forecast.mesesObservados() == 0 && qtyMesActual.containsKey(productoId)) {
                BigDecimal qtyActual = qtyMesActual.get(productoId);
                BigDecimal ddpActual = qtyActual.divide(BigDecimal.valueOf(diasTranscurridos), 3, RoundingMode.HALF_UP);
                BigDecimal mensualActual = ddpActual.multiply(BigDecimal.valueOf(30)).setScale(3, RoundingMode.HALF_UP);
                int horizonteDias = Math.max(1, diasReposicion + diasCobertura);
                BigDecimal horizonteActual = ddpActual.multiply(BigDecimal.valueOf(horizonteDias)).setScale(3, RoundingMode.HALF_UP);
                forecast = new ForecastStrategy.ForecastResult(
                        1,
                        ddpActual,
                        mensualActual,
                        horizonteActual,
                        ZERO_QTY,
                        null,
                        null,
                        null,
                        ForecastStrategy.NivelConfianza.BAJA
                );
                usandoMesActual = true;
            }

            // Stock de seguridad efectivo: el mayor entre el estadístico y el configurado manualmente.
            BigDecimal stockSeguridadAplicado = forecast.stockSeguridadEstadistico().max(cantidadSeguridadCfg)
                    .setScale(3, RoundingMode.HALF_UP);

            // Punto de reorden: usa el configurado si > 0, si no el dinámico (DDP * leadTime + SS).
            BigDecimal prDinamico = forecast.demandaDiariaPromedio()
                    .multiply(BigDecimal.valueOf(diasReposicion))
                    .add(stockSeguridadAplicado)
                    .setScale(3, RoundingMode.HALF_UP);
            BigDecimal prConfig = pa != null && pa.getPuntoReorden() != null ? safeQty(pa.getPuntoReorden()) : ZERO_QTY;
            BigDecimal puntoReorden = prConfig.signum() > 0 ? prConfig : prDinamico.max(stockMinimo);

            // Stock objetivo por escenarios (Mínimo, Intermedio, Total).
            BigDecimal objetivoMinimo = puntoReorden.max(stockMinimo);
            BigDecimal objetivoIntermedio;
            String origenCalculo;
            if (forecast.mesesObservados() > 0 && forecast.demandaHorizonte().signum() > 0) {
                objetivoIntermedio = forecast.demandaHorizonte().add(stockSeguridadAplicado);
                if (stockMaximo != null && stockMaximo.signum() > 0) {
                    objetivoIntermedio = objetivoIntermedio.max(stockMaximo);
                }
                origenCalculo = usandoMesActual ? "MES_EN_CURSO_PRORRATEADO" : "FORECAST_ESTADISTICO";
            } else if (stockMaximo != null && stockMaximo.signum() > 0) {
                objetivoIntermedio = stockMaximo;
                origenCalculo = "PARAMETRO_MAXIMO";
            } else {
                objetivoIntermedio = objetivoMinimo;
                origenCalculo = "PARAMETRO_MINIMO";
            }
            BigDecimal objetivoTotal = objetivoIntermedio.multiply(FACTOR_COBERTURA_TOTAL)
                    .setScale(3, RoundingMode.HALF_UP);
            if (stockMaximo != null && stockMaximo.signum() > 0) {
                objetivoTotal = objetivoTotal.max(stockMaximo);
            }

            BigDecimal diasStock = calcularDiasStock(stockEfectivo, forecast.demandaDiariaPromedio());
            String prioridad = clasificarPrioridad(stockEfectivo, stockMaximo, puntoReorden, diasStock, diasReposicion);
            BigDecimal valorVentaProducto = valorVentaPorProducto.getOrDefault(productoId, ZERO_MONEY)
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal participacionPct = totalVentasBodega.signum() > 0
                    ? valorVentaProducto.multiply(CIEN).divide(totalVentasBodega, 2, RoundingMode.HALF_UP)
                    : ZERO_MONEY;

            // Cantidades base por escenario (solo cuando requiere reposición).
            boolean requiereReposicion = "CRITICO".equals(prioridad) || "POR_AGOTAR".equals(prioridad);
            BigDecimal baseMinimo = calcularFaltante(objetivoMinimo, stockEfectivo, requiereReposicion);
            BigDecimal baseIntermedio = calcularFaltante(objetivoIntermedio, stockEfectivo, requiereReposicion);
            BigDecimal baseTotal = calcularFaltante(objetivoTotal, stockEfectivo, requiereReposicion);

            BigDecimal sugeridoBase = switch (tipoSugerido) {
                case "MINIMO" -> baseMinimo;
                case "TOTAL" -> baseTotal;
                default -> baseIntermedio;
            };

            // Redondeo a presentación de compra (CEILING a múltiplos enteros de empaque).
            ProductoPresentacion pres = (pp != null) ? pp.getPresentacion() : null;
            BigDecimal factor = (pres != null && pres.getFactorABase() != null && pres.getFactorABase().signum() > 0)
                    ? pres.getFactorABase().setScale(6, RoundingMode.HALF_UP)
                    : ONE_FACTOR;
            BigDecimal sugeridoMinPres = redondearPresentacion(baseMinimo, factor);
            BigDecimal sugeridoIntPres = redondearPresentacion(baseIntermedio, factor);
            BigDecimal sugeridoTotPres = redondearPresentacion(baseTotal, factor);
            BigDecimal sugeridoPresentacion = switch (tipoSugerido) {
                case "MINIMO" -> sugeridoMinPres;
                case "TOTAL" -> sugeridoTotPres;
                default -> sugeridoIntPres;
            };

            BigDecimal costoUnitarioRef = resolverCostoUnitario(pp, inv.getCostoPromedio(), factor);
            BigDecimal costoMinimo = sugeridoMinPres.multiply(costoUnitarioRef).setScale(2, RoundingMode.HALF_UP);
            BigDecimal costoIntermedio = sugeridoIntPres.multiply(costoUnitarioRef).setScale(2, RoundingMode.HALF_UP);
            BigDecimal costoTotalEsc = sugeridoTotPres.multiply(costoUnitarioRef).setScale(2, RoundingMode.HALF_UP);
            BigDecimal costoTotal = sugeridoPresentacion.multiply(costoUnitarioRef).setScale(2, RoundingMode.HALF_UP);

            switch (prioridad) {
                case "CRITICO" -> totalCriticos++;
                case "POR_AGOTAR" -> totalPorAgotar++;
                case "SOBRESTOCK" -> totalSobrestock++;
                default -> totalOk++;
            }

            if (Boolean.TRUE.equals(soloReponer) && sugeridoBase.signum() <= 0) {
                continue;
            }
            if (prioridadNorm != null && !prioridadNorm.equals(prioridad)) {
                continue;
            }
            if (claseAbcNorm != null && !claseAbcNorm.equals(claseAbc)) {
                continue;
            }
            inversionMinimaTotal = inversionMinimaTotal.add(costoMinimo);
            inversionIntermediaTotal = inversionIntermediaTotal.add(costoIntermedio);
            inversionEscenarioTotal = inversionEscenarioTotal.add(costoTotalEsc);
            inversionTotal = inversionTotal.add(costoTotal);

            todosItems.add(new SugeridoCompraItemResponse(
                    productoId,
                    producto.getSku(),
                    producto.getDescripcion(),
                    bodega.getIdBodega(),
                    bodega.getNombre(),
                    proveedor != null ? proveedor.getIdProveedor() : null,
                    proveedor != null ? proveedor.getRazonSocial() : "Sin proveedor preferido",
                    pres != null ? pres.getIdPresentacion() : null,
                    pres != null ? pres.getNombre() : "Unidad base",
                    factor,
                    stockDisponible,
                    stockEnTransito,
                    stockEfectivo,
                    stockMinimo,
                    stockMaximo,
                    puntoReorden,
                    cantidadSeguridadCfg,
                    forecast.stockSeguridadEstadistico(),
                    stockSeguridadAplicado,
                    zAplicado,
                    diasReposicion,
                    forecast.mesesObservados(),
                    forecast.demandaDiariaPromedio(),
                    forecast.demandaMensualProyectada(),
                    forecast.demandaHorizonte(),
                    diasStock,
                    sugeridoBase,
                    sugeridoPresentacion,
                    sugeridoMinPres,
                    sugeridoIntPres,
                    sugeridoTotPres,
                    costoMinimo,
                    costoIntermedio,
                    costoTotalEsc,
                    costoUnitarioRef,
                    costoTotal,
                    valorVentaProducto,
                    participacionPct,
                    claseAbc,
                    forecast.mae(),
                    forecast.rmse(),
                    forecast.wape(),
                    forecast.confianza().name(),
                    prioridad,
                    origenCalculo
            ));
        }

        // Ordenar por criticidad y luego mayor costo/necesidad.
        todosItems.sort(Comparator
                .comparingInt((SugeridoCompraItemResponse i) -> ordenPrioridad(i.prioridad()))
                .thenComparing(SugeridoCompraItemResponse::diasStock, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(SugeridoCompraItemResponse::costoTotalEstimado, Comparator.reverseOrder())
                .thenComparing(SugeridoCompraItemResponse::descripcion, String.CASE_INSENSITIVE_ORDER));

        // Resumen agrupado por proveedor para ítems con cantidad sugerida > 0.
        List<SugeridoCompraProveedorResumenResponse> resumenProveedores = todosItems.stream()
                .filter(i -> i.cantidadSugeridaBase().signum() > 0)
                .collect(Collectors.groupingBy(
                        i -> i.proveedorId() != null ? i.proveedorId() : -1L,
                        LinkedHashMap::new,
                        Collectors.toList()
                ))
                .values().stream()
                .map(lista -> {
                    SugeridoCompraItemResponse first = lista.get(0);
                    int criticos = (int) lista.stream().filter(i -> "CRITICO".equals(i.prioridad())).count();
                    BigDecimal totalProv = lista.stream()
                            .map(SugeridoCompraItemResponse::costoTotalEstimado)
                            .reduce(ZERO_MONEY, BigDecimal::add);
                    return new SugeridoCompraProveedorResumenResponse(
                            first.proveedorId(),
                            first.proveedorNombre(),
                            lista.size(),
                            criticos,
                            totalProv
                    );
                })
                .sorted(Comparator.comparing(SugeridoCompraProveedorResumenResponse::costoTotalEstimado).reversed())
                .toList();

        return new SugeridoCompraResponse(
                bodega.getIdBodega(),
                bodega.getNombre(),
                LocalDateTime.now(),
                mesesHistorial,
                diasCobertura,
                nivelServicioZ,
                usarZPorAbc,
                tipoSugerido,
                inventarios.size(),
                totalCriticos,
                totalPorAgotar,
                totalSobrestock,
                totalOk,
                totalClaseA,
                totalClaseB,
                totalClaseC,
                inversionMinimaTotal,
                inversionIntermediaTotal,
                inversionEscenarioTotal,
                inversionTotal,
                resumenProveedores,
                todosItems
        );
    }

    @Transactional
    public CrearBorradoresSugeridoResponse crearBorradores(CrearBorradoresSugeridoRequest request, Long usuarioId) {
        if (request == null || request.bodegaId() == null) {
            throw new IllegalArgumentException("La bodega es obligatoria para crear borradores desde sugerido");
        }
        if (request.lineas() == null || request.lineas().isEmpty()) {
            throw new IllegalArgumentException("Debes seleccionar al menos un producto para crear borradores");
        }

        Usuario actor = validarUsuario(usuarioId);
        Bodega bodega = bodegaRepository.findById(request.bodegaId())
                .orElseThrow(() -> new NoSuchElementException("Bodega no encontrada: " + request.bodegaId()));
        if (!Objects.equals(actor.getEmpresa().getIdEmpresa(), bodega.getSucursal().getEmpresa().getIdEmpresa())) {
            throw new AccessDeniedException("La bodega no pertenece a la empresa del usuario");
        }

        Map<Long, List<CrearBorradoresSugeridoRequest.Linea>> porProveedor = new LinkedHashMap<>();
        for (CrearBorradoresSugeridoRequest.Linea linea : request.lineas()) {
            if (linea.proveedorId() == null) {
                throw new IllegalArgumentException("Todas las líneas seleccionadas deben tener un proveedor asignado");
            }
            if (linea.cantidadPresentacion() == null || linea.cantidadPresentacion().signum() <= 0) {
                throw new IllegalArgumentException("La cantidad sugerida debe ser mayor que cero");
            }
            if (linea.costoUnitarioPresentacion() == null || linea.costoUnitarioPresentacion().signum() < 0) {
                throw new IllegalArgumentException("El costo unitario no puede ser negativo");
            }
            porProveedor.computeIfAbsent(linea.proveedorId(), k -> new ArrayList<>()).add(linea);
        }

        String ts = LocalDateTime.now().format(DOC_TS);
        List<CompraResponse> creados = new ArrayList<>();
        int index = 1;
        for (Map.Entry<Long, List<CrearBorradoresSugeridoRequest.Linea>> entry : porProveedor.entrySet()) {
            Long provId = entry.getKey();
            List<CompraLineaRequest> lineasCompra = entry.getValue().stream()
                    .map(l -> new CompraLineaRequest(
                            l.productoId(),
                            l.presentacionId(),
                            l.cantidadPresentacion().setScale(3, RoundingMode.HALF_UP),
                            l.costoUnitarioPresentacion().setScale(4, RoundingMode.HALF_UP),
                            ZERO_MONEY
                    ))
                    .toList();

            String numBorrador = "SUG-" + ts + "-" + index++;
            String obs = (request.observacion() == null || request.observacion().isBlank())
                    ? "Generado automáticamente desde Sugerido de Compras (Bodega: " + bodega.getNombre() + ")"
                    : request.observacion().trim();
            if (obs.length() > 250) {
                obs = obs.substring(0, 250);
            }

            CompraRequest compraReq = new CompraRequest(
                    actor.getEmpresa().getIdEmpresa(),
                    bodega.getSucursal().getIdSucursal(),
                    provId,
                    numBorrador,
                    LocalDate.now(),
                    null,
                    obs,
                    actor.getIdUsuario(),
                    lineasCompra
            );
            creados.add(compraService.crearBorrador(compraReq));
        }

        return new CrearBorradoresSugeridoResponse(creados.size(), creados);
    }

    private ProductoProveedor seleccionarProveedor(List<ProductoProveedor> candidatos, Long proveedorFiltroId) {
        if (candidatos == null || candidatos.isEmpty()) {
            return null;
        }
        if (proveedorFiltroId != null) {
            return candidatos.stream()
                    .filter(pp -> Objects.equals(pp.getIdProveedor(), proveedorFiltroId))
                    .findFirst()
                    .orElse(null);
        }
        return candidatos.stream()
                .sorted(Comparator
                        .comparing((ProductoProveedor pp) -> Boolean.TRUE.equals(pp.getProveedorPreferido()) ? 0 : 1)
                        .thenComparing(pp -> pp.getCostoReferencia() != null ? pp.getCostoReferencia() : new BigDecimal("999999999")))
                .findFirst()
                .orElse(null);
    }

    private int resolverDiasReposicion(ProductoAbastecimiento pa, ProductoProveedor pp) {
        if (pp != null && pp.getDiasReposicion() != null && pp.getDiasReposicion() > 0) {
            return pp.getDiasReposicion();
        }
        if (pa != null && pa.getDiasReposicion() != null && pa.getDiasReposicion() > 0) {
            return pa.getDiasReposicion();
        }
        return DEFAULT_DIAS_REPOSICION;
    }

    private BigDecimal calcularDiasStock(BigDecimal stockDisponible, BigDecimal ddp) {
        if (ddp == null || ddp.signum() <= 0) {
            return null;
        }
        if (stockDisponible.signum() <= 0) {
            return new BigDecimal("0.0");
        }
        return stockDisponible.divide(ddp, 1, RoundingMode.HALF_UP);
    }

    private String clasificarPrioridad(BigDecimal stockDisponible,
                                       BigDecimal stockMaximo,
                                       BigDecimal puntoReorden,
                                       BigDecimal diasStock,
                                       int diasReposicion) {
        if (stockDisponible.signum() <= 0) {
            return "CRITICO";
        }
        if (diasStock != null && diasStock.compareTo(BigDecimal.valueOf(diasReposicion)) <= 0) {
            return "CRITICO";
        }
        if (puntoReorden.signum() > 0 && stockDisponible.compareTo(puntoReorden) <= 0) {
            return "POR_AGOTAR";
        }
        if (stockMaximo != null && stockMaximo.signum() > 0 && stockDisponible.compareTo(stockMaximo) > 0) {
            return "SOBRESTOCK";
        }
        return "OK";
    }

    private BigDecimal resolverCostoUnitario(ProductoProveedor pp, BigDecimal costoPromedioBase, BigDecimal factor) {
        if (pp != null && pp.getCostoReferencia() != null && pp.getCostoReferencia().signum() > 0) {
            return pp.getCostoReferencia().setScale(4, RoundingMode.HALF_UP);
        }
        if (costoPromedioBase != null && costoPromedioBase.signum() > 0) {
            return costoPromedioBase.multiply(factor).setScale(4, RoundingMode.HALF_UP);
        }
        return ZERO_COST;
    }

    private boolean coincideBusqueda(Producto producto, String query) {
        return (producto.getSku() != null && producto.getSku().toLowerCase(Locale.ROOT).contains(query))
                || (producto.getDescripcion() != null && producto.getDescripcion().toLowerCase(Locale.ROOT).contains(query))
                || (producto.getNombreFactura() != null && producto.getNombreFactura().toLowerCase(Locale.ROOT).contains(query));
    }

    private int ordenPrioridad(String prioridad) {
        return switch (prioridad) {
            case "CRITICO" -> 0;
            case "POR_AGOTAR" -> 1;
            case "OK" -> 2;
            case "SOBRESTOCK" -> 3;
            default -> 4;
        };
    }

    private int normalizarMeses(Integer value) {
        if (value == null) return DEFAULT_MESES_HISTORIAL;
        if (value < 1 || value > 24) {
            throw new IllegalArgumentException("El historial de ventas debe estar entre 1 y 24 meses");
        }
        return value;
    }

    private int normalizarDiasCobertura(Integer value) {
        if (value == null) return DEFAULT_DIAS_COBERTURA;
        if (value < 1 || value > 180) {
            throw new IllegalArgumentException("Los días de cobertura deben estar entre 1 y 180");
        }
        return value;
    }

    private BigDecimal normalizarZ(BigDecimal value) {
        if (value == null) return DEFAULT_NIVEL_SERVICIO_Z;
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(new BigDecimal("3.5")) > 0) {
            throw new IllegalArgumentException("El factor de nivel de servicio Z debe estar entre 0 y 3.5");
        }
        return value.setScale(3, RoundingMode.HALF_UP);
    }

    private Map<Long, String> clasificarAbc(List<Inventario> inventarios,
                                            Map<Long, BigDecimal> valorVentaPorProducto,
                                            BigDecimal totalVentas) {
        Map<Long, String> result = new HashMap<>();
        if (totalVentas == null || totalVentas.signum() <= 0) {
            for (Inventario inv : inventarios) {
                result.put(inv.getProducto().getIdProducto(), "C");
            }
            return result;
        }
        List<Long> ordenados = inventarios.stream()
                .map(inv -> inv.getProducto().getIdProducto())
                .distinct()
                .sorted(Comparator.comparing(
                        (Long id) -> valorVentaPorProducto.getOrDefault(id, ZERO_MONEY),
                        Comparator.reverseOrder()))
                .toList();

        BigDecimal acumulado = ZERO_MONEY;
        for (int i = 0; i < ordenados.size(); i++) {
            Long id = ordenados.get(i);
            BigDecimal valor = valorVentaPorProducto.getOrDefault(id, ZERO_MONEY);
            if (valor.signum() <= 0) {
                result.put(id, "C");
                continue;
            }
            BigDecimal pctAntes = acumulado.multiply(CIEN).divide(totalVentas, 2, RoundingMode.HALF_UP);
            acumulado = acumulado.add(valor);
            if (i == 0 || pctAntes.compareTo(UMBRAL_ABC_A) < 0) {
                result.put(id, "A");
            } else if (pctAntes.compareTo(UMBRAL_ABC_B) < 0) {
                result.put(id, "B");
            } else {
                result.put(id, "C");
            }
        }
        return result;
    }

    private BigDecimal calcularFaltante(BigDecimal objetivo, BigDecimal stockEfectivo, boolean requiereReposicion) {
        if (!requiereReposicion) {
            return ZERO_QTY;
        }
        BigDecimal raw = objetivo.subtract(stockEfectivo);
        return raw.signum() > 0 ? raw.setScale(3, RoundingMode.HALF_UP) : ZERO_QTY;
    }

    private BigDecimal redondearPresentacion(BigDecimal qtyBase, BigDecimal factor) {
        if (qtyBase == null || qtyBase.signum() <= 0) {
            return ZERO_QTY;
        }
        return qtyBase.divide(factor, 0, RoundingMode.CEILING).setScale(3, RoundingMode.HALF_UP);
    }

    private String normalizarTipoSugerido(String value) {
        if (value == null || value.isBlank()) {
            return DEFAULT_TIPO_SUGERIDO;
        }
        String norm = value.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("MINIMO", "INTERMEDIO", "TOTAL").contains(norm)) {
            throw new IllegalArgumentException("Tipo de sugerido inválido. Usa: MINIMO, INTERMEDIO o TOTAL");
        }
        return norm;
    }

    private BigDecimal resolverZPorAbc(String claseAbc) {
        return switch (claseAbc) {
            case "A" -> Z_CLASE_A;
            case "B" -> Z_CLASE_B;
            default -> Z_CLASE_C;
        };
    }

    private BigDecimal safeQty(BigDecimal value) {
        return value == null ? ZERO_QTY : value.setScale(3, RoundingMode.HALF_UP);
    }

    private Usuario validarUsuario(Long usuarioId) {
        if (usuarioId == null) {
            throw new AccessDeniedException("Usuario autenticado requerido");
        }
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado: " + usuarioId));
    }
}
