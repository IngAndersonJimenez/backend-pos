package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.*;
import com.codevision.pos.domain.repository.catalogo.*;
import com.codevision.pos.domain.repository.inventario.InventarioRepository;
import com.codevision.pos.domain.service.dto.producto.CodigoBarrasRequest;
import com.codevision.pos.domain.service.dto.producto.CodigoBarrasResponse;
import com.codevision.pos.domain.service.dto.producto.PrecioProductoRequest;
import com.codevision.pos.domain.service.dto.producto.PrecioProductoResponse;
import com.codevision.pos.domain.service.dto.producto.PresentacionResponse;
import com.codevision.pos.domain.service.dto.producto.ProductoComponenteResponse;
import com.codevision.pos.domain.service.dto.producto.ProductoImpuestoRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoImpuestoResponse;
import com.codevision.pos.domain.service.dto.producto.ProductoRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoResponse;
import com.codevision.pos.domain.service.dto.producto.ProductoSugerenciaResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class ProductoService {
    private final ProductoRepository productos;
    private final AgrupacionRepository agrupaciones;
    private final MarcaService marcaService;
    private final CategoriaService categoriaService;
    private final MedidaService medidaService;
    private final ImpuestoService impuestoService;
    private final PrecioProductoService precioProductoService;
    private final ProductoPresentacionService productoPresentacionService;
    private final ProductoCodigoBarrasRepository codigosBarras;
    private final ProductoImpuestoRepository productoImpuestos;
    private final ProductoPrecioHistorialRepository preciosHistorial;
    private final ProductoPresentacionRepository presentaciones;
    private final ProductoComponenteRepository productoComponentes;
    private final InventarioRepository inventarios;

    public ProductoService(ProductoRepository productos, AgrupacionRepository agrupaciones,
                           MarcaService marcaService, CategoriaService categoriaService,
                           MedidaService medidaService, ImpuestoService impuestoService,
                           PrecioProductoService precioProductoService, ProductoPresentacionService productoPresentacionService,
                           ProductoCodigoBarrasRepository codigosBarras, ProductoImpuestoRepository productoImpuestos,
                           ProductoPrecioHistorialRepository preciosHistorial, ProductoPresentacionRepository presentaciones) {
        this(productos, agrupaciones, marcaService, categoriaService, medidaService, impuestoService,
                precioProductoService, productoPresentacionService, codigosBarras, productoImpuestos,
                preciosHistorial, presentaciones, null, null);
    }

    @Autowired
    public ProductoService(ProductoRepository productos, AgrupacionRepository agrupaciones,
                           MarcaService marcaService, CategoriaService categoriaService,
                           MedidaService medidaService, ImpuestoService impuestoService,
                           PrecioProductoService precioProductoService, ProductoPresentacionService productoPresentacionService,
                           ProductoCodigoBarrasRepository codigosBarras, ProductoImpuestoRepository productoImpuestos,
                           ProductoPrecioHistorialRepository preciosHistorial, ProductoPresentacionRepository presentaciones,
                           ProductoComponenteRepository productoComponentes, InventarioRepository inventarios) {
        this.productos = productos;
        this.agrupaciones = agrupaciones;
        this.marcaService = marcaService;
        this.categoriaService = categoriaService;
        this.medidaService = medidaService;
        this.impuestoService = impuestoService;
        this.precioProductoService = precioProductoService;
        this.productoPresentacionService = productoPresentacionService;
        this.codigosBarras = codigosBarras;
        this.productoImpuestos = productoImpuestos;
        this.preciosHistorial = preciosHistorial;
        this.presentaciones = presentaciones;
        this.productoComponentes = productoComponentes;
        this.inventarios = inventarios;
    }

    public ProductoResponse crear(ProductoRequest request, Long usuarioId) {
        validar(request);
        if (productos.existsBySkuIgnoreCase(request.sku().trim())) throw new IllegalArgumentException("El SKU ya existe");
        Producto producto = new Producto();
        aplicar(producto, request);
        producto.setCreadoEn(LocalDateTime.now());
        producto.setActualizadoEn(null);
        productos.save(producto);
        actualizarComplementos(producto, request);
        if (request.precioVenta() != null) registrarPrecio(producto, request, usuarioId);
        return respuesta(producto);
    }

    public ProductoResponse actualizar(Long id, ProductoRequest request, Long usuarioId) {
        validar(request);
        Producto producto = obtener(id);
        if (productos.existsBySkuIgnoreCaseAndIdProductoNot(request.sku().trim(), id)) throw new IllegalArgumentException("El SKU ya existe");
        aplicar(producto, request);
        producto.setActualizadoEn(LocalDateTime.now());
        productos.save(producto);
        actualizarComplementos(producto, request);
        if (request.precioVenta() != null) {
            var vigente = precioProductoService.precioVigente(id, LocalDateTime.now());
            if (vigente.isEmpty()
                    || !mismoImporte(vigente.get().precioVenta(), request.precioVenta())
                    || !mismoImporte(vigente.get().precioCompraReferencia(), request.precioCompraReferencia())) {
                registrarPrecio(producto, request, usuarioId);
            }
        }
        return respuesta(productos.save(producto));
    }

    @Transactional(readOnly = true)
    public ProductoResponse buscarPorId(Long id) { return respuesta(obtener(id)); }

    @Transactional(readOnly = true)
    public ProductoResponse buscarPorSku(String sku) {
        Producto producto = productos.findBySkuIgnoreCase(sku)
                .orElseThrow(() -> new NoSuchElementException("No existe producto con SKU " + sku));
        return respuesta(producto);
    }

    @Transactional(readOnly = true)
    public ProductoResponse buscarPorCodigoBarras(String codigoBarras) {
        ProductoCodigoBarras codigo = codigosBarras.findByCodigoBarrasIgnoreCaseAndActivoTrue(codigoBarras)
                .orElseThrow(() -> new NoSuchElementException("No existe código de barras activo " + codigoBarras));
        Producto producto = codigo.getProducto();
        if (!Boolean.TRUE.equals(producto.getActivo())) {
            throw new IllegalArgumentException("El producto asociado al código de barras está inactivo: " + producto.getSku());
        }
        return respuesta(producto);
    }

    @Transactional(readOnly = true)
    public Page<ProductoResponse> listar(Pageable pageable) {
        return listar(null, null, null, null, pageable);
    }

    @Transactional(readOnly = true)
    public Page<ProductoResponse> listar(String q, Boolean activo, Long categoriaId, Pageable pageable) {
        return listar(q, activo, categoriaId, null, pageable);
    }

    @Transactional(readOnly = true)
    public Page<ProductoResponse> listar(String q, Boolean activo, Long categoriaId, Long marcaId, Pageable pageable) {
        String queryNorm = (q == null || q.isBlank()) ? null : q.trim();
        Page<Producto> pagina = (queryNorm == null && activo == null && categoriaId == null && marcaId == null)
                ? productos.findAll(pageable)
                : productos.buscarFiltrado(queryNorm, activo, categoriaId, marcaId, pageable);

        List<Producto> contenido = pagina.getContent();
        if (contenido.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, pagina.getTotalElements());
        }

        List<Long> ids = contenido.stream().map(Producto::getIdProducto).toList();
        LocalDateTime ahora = LocalDateTime.now();

        Map<Long, BigDecimal> precioPorProducto = new HashMap<>();
        for (ProductoPrecioHistorial historial : preciosHistorial.findVigentesPorProductos(ids, ahora)) {
            precioPorProducto.putIfAbsent(historial.getProducto().getIdProducto(), historial.getPrecioVenta());
        }

        Map<Long, List<CodigoBarrasResponse>> codigosPorProducto = codigosBarras.findAllByProducto_IdProductoIn(ids)
                .stream()
                .collect(Collectors.groupingBy(
                        c -> c.getProducto().getIdProducto(),
                        Collectors.mapping(this::mapearCodigoBarras, Collectors.toList())));

        Map<Long, List<PresentacionResponse>> presentacionesPorProducto = presentaciones.findAllByProducto_IdProductoIn(ids)
                .stream()
                .collect(Collectors.groupingBy(
                        pr -> pr.getProducto().getIdProducto(),
                        Collectors.mapping(this::mapearPresentacion, Collectors.toList())));

        List<ProductoImpuesto> impuestosLista = productoImpuestos.findAllByIdProductoIn(ids);
        Map<Long, Impuesto> defsImpuesto = cargarDefinicionesImpuesto(impuestosLista);
        Map<Long, List<ProductoImpuestoResponse>> impuestosPorProducto = impuestosLista.stream()
                .collect(Collectors.groupingBy(
                        ProductoImpuesto::getIdProducto,
                        Collectors.mapping(x -> mapearImpuesto(x, defsImpuesto.get(x.getIdImpuesto())), Collectors.toList())));

        Map<Long, List<ProductoComponenteResponse>> componentesPorProducto = cargarComponentesBatch(ids);

        List<ProductoResponse> dtos = contenido.stream()
                .map(p -> construirRespuesta(
                        p,
                        precioPorProducto.get(p.getIdProducto()),
                        codigosPorProducto.getOrDefault(p.getIdProducto(), List.of()),
                        presentacionesPorProducto.getOrDefault(p.getIdProducto(), List.of()),
                        impuestosPorProducto.getOrDefault(p.getIdProducto(), List.of()),
                        componentesPorProducto.getOrDefault(p.getIdProducto(), List.of())))
                .toList();

        return new PageImpl<>(dtos, pageable, pagina.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Page<ProductoSugerenciaResponse> sugerencias(String consulta) {
        String texto = consulta == null ? "" : consulta.trim();
        if (texto.length() < 4) throw new IllegalArgumentException("La búsqueda requiere mínimo 4 caracteres");
        Pageable limite = PageRequest.of(0, 10);
        Page<Producto> pagina = productos.findByActivoTrueAndDescripcionContainingIgnoreCaseOrActivoTrueAndNombreFacturaContainingIgnoreCase(
                texto, texto, limite);
        List<Producto> contenido = pagina.getContent();
        if (contenido.isEmpty()) {
            return new PageImpl<>(List.of(), limite, pagina.getTotalElements());
        }
        List<Long> ids = contenido.stream().map(Producto::getIdProducto).toList();
        Map<Long, BigDecimal> precioPorProducto = new HashMap<>();
        for (ProductoPrecioHistorial h : preciosHistorial.findVigentesPorProductos(ids, LocalDateTime.now())) {
            precioPorProducto.putIfAbsent(h.getProducto().getIdProducto(), h.getPrecioVenta());
        }
        Map<Long, String> codigoPrincipal = new HashMap<>();
        for (ProductoCodigoBarras c : codigosBarras.findAllByProducto_IdProductoIn(ids)) {
            if (Boolean.TRUE.equals(c.getActivo()) && Boolean.TRUE.equals(c.getEsPrincipal())) {
                codigoPrincipal.putIfAbsent(c.getProducto().getIdProducto(), c.getCodigoBarras());
            }
        }
        List<ProductoSugerenciaResponse> dtos = contenido.stream()
                .map(p -> new ProductoSugerenciaResponse(
                        p.getIdProducto(),
                        p.getSku(),
                        p.getDescripcion(),
                        p.getNombreFactura(),
                        codigoPrincipal.get(p.getIdProducto()),
                        precioPorProducto.get(p.getIdProducto())))
                .toList();
        return new PageImpl<>(dtos, limite, pagina.getTotalElements());
    }

    public void cambiarEstado(Long id, boolean activo) {
        Producto producto = obtener(id);
        if (!activo) {
            if (Boolean.TRUE.equals(producto.getEsCompuesto())
                    && inventarios != null
                    && inventarios.existsByProducto_IdProductoAndUnidadesDisponiblesGreaterThan(id, BigDecimal.ZERO)) {
                throw new IllegalStateException(
                        "No se puede inactivar el producto compuesto " + producto.getSku()
                                + " porque aún tiene unidades armadas en inventario. Libera/descompón las unidades primero.");
            }
            if (productoComponentes != null
                    && productoComponentes.existsByProductoHijo_IdProductoAndActivoTrueAndProductoPadre_ActivoTrue(id)) {
                throw new IllegalStateException(
                        "No se puede inactivar el producto " + producto.getSku()
                                + " porque está asociado como componente de un producto compuesto activo.");
            }
            if (inventarios != null
                    && inventarios.existsByProducto_IdProductoAndUnidadesReservadasGreaterThan(id, BigDecimal.ZERO)) {
                throw new IllegalStateException(
                        "No se puede inactivar el producto " + producto.getSku()
                                + " porque tiene unidades reservadas en productos compuestos.");
            }
        }
        producto.setActivo(activo);
        producto.setActualizadoEn(LocalDateTime.now());
    }

    private void aplicar(Producto p, ProductoRequest r) {
        p.setSku(r.sku().trim());
        p.setDescripcion(r.descripcion().trim());
        p.setNombreFactura(r.nombreFactura());
        p.setMarca(r.marcaId() == null ? null : marcaService.exigir(r.marcaId()));
        p.setCategoria(r.categoriaId() == null ? null : categoriaService.exigir(r.categoriaId()));
        p.setAgrupacion(ref(agrupaciones, r.agrupacionId(), "agrupación"));
        p.setMedidaInventario(medidaService.exigir(r.medidaInventarioId()));
        if (Boolean.TRUE.equals(p.getEsCompuesto())) {
            p.setPermiteFraccion(false);
            p.setControlaVencimiento(false);
        } else {
            p.setPermiteFraccion(r.permiteFraccion());
            p.setControlaVencimiento(r.controlaVencimiento());
        }
        p.setGramosAzucar(r.gramosAzucar());
        p.setActivo(r.activo());
    }

    private void validar(ProductoRequest r) {
        if (r == null || r.sku() == null || r.sku().isBlank() || r.sku().length() > 60) throw new IllegalArgumentException("SKU requerido (máximo 60 caracteres)");
        if (r.descripcion() == null || r.descripcion().isBlank() || r.descripcion().length() > 180) throw new IllegalArgumentException("Descripción requerida (máximo 180 caracteres)");
        if (r.medidaInventarioId() == null) throw new IllegalArgumentException("La medida de inventario es obligatoria");
        if (r.gramosAzucar() != null && r.gramosAzucar().signum() < 0) throw new IllegalArgumentException("Los gramos de azúcar no pueden ser negativos");
        if (r.precioVenta() != null && r.precioVenta().signum() < 0) throw new IllegalArgumentException("El precio no puede ser negativo");
    }

    private void registrarPrecio(Producto producto, ProductoRequest r, Long usuarioId) {
        precioProductoService.registrar(producto.getIdProducto(),
                new PrecioProductoRequest(r.precioVenta(), r.precioCompraReferencia(), r.motivoPrecio()), usuarioId);
    }

    private boolean mismoImporte(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.compareTo(b) == 0;
    }

    private void actualizarComplementos(Producto producto, ProductoRequest r) {
        if (r.codigosBarras() != null) {
            long principales = r.codigosBarras().stream().filter(CodigoBarrasRequest::principal).filter(CodigoBarrasRequest::activo).count();
            if (principales > 1) throw new IllegalArgumentException("Solo puede existir un código de barras principal activo");
            Set<String> codigosVistos = new HashSet<>();
            codigosBarras.findAllByProducto_IdProducto(producto.getIdProducto()).forEach(c -> c.setActivo(false));
            for (CodigoBarrasRequest request : r.codigosBarras()) {
                if (request.codigoBarras() == null || request.codigoBarras().isBlank() || request.codigoBarras().length() > 50
                        || request.factorConversion() == null || request.factorConversion().signum() <= 0)
                    throw new IllegalArgumentException("Código de barras y factor de conversión válidos son obligatorios");
                if (!codigosVistos.add(request.codigoBarras().trim().toLowerCase())) {
                    throw new IllegalArgumentException("No puedes repetir el mismo código de barras en el producto: " + request.codigoBarras().trim());
                }
                String tipoCodigo = request.tipoCodigo() == null ? "EAN13" : request.tipoCodigo().toUpperCase();
                if (!Set.of("EAN13", "EAN8", "UPC", "INTERNO", "OTRO").contains(tipoCodigo)) throw new IllegalArgumentException("Tipo de código de barras inválido");
                ProductoCodigoBarras codigo = codigosBarras.findByCodigoBarrasIgnoreCase(request.codigoBarras().trim()).orElse(null);
                if (codigo != null && !codigo.getProducto().getIdProducto().equals(producto.getIdProducto())
                        && Boolean.TRUE.equals(codigo.getActivo())) {
                    throw new IllegalArgumentException("El código de barras ya pertenece a otro producto");
                }
                if (codigo == null) codigo = new ProductoCodigoBarras();
                codigo.setProducto(producto); codigo.setCodigoBarras(request.codigoBarras().trim());
                codigo.setTipoCodigo(tipoCodigo);
                codigo.setFactorConversion(request.factorConversion()); codigo.setEsPrincipal(request.principal());
                codigo.setActivo(request.activo()); codigosBarras.save(codigo);
            }
        }
        if (r.presentaciones() != null) {
            BigDecimal precioEval = r.precioVenta();
            BigDecimal costoEval = r.precioCompraReferencia();
            if (precioEval == null || costoEval == null) {
                ProductoPrecioHistorial vigente = preciosHistorial
                        .findVigentes(producto.getIdProducto(), LocalDateTime.now())
                        .stream().findFirst().orElse(null);
                if (vigente != null) {
                    if (precioEval == null) precioEval = vigente.getPrecioVenta();
                    if (costoEval == null) costoEval = vigente.getPrecioCompraReferencia();
                }
            }
            ProductoPresentacionService.validarTopesDescuentoVolumen(r.presentaciones(), precioEval, costoEval);
            productoPresentacionService.sincronizar(producto.getIdProducto(), r.presentaciones());
        }
        if (r.impuestos() != null) {
            productoImpuestos.findAllByIdProducto(producto.getIdProducto()).forEach(i -> i.setActivo(false));
            for (ProductoImpuestoRequest request : r.impuestos()) {
                if (request.impuestoId() == null) throw new IllegalArgumentException("Impuesto requerido");
                Impuesto impuesto = impuestoService.exigir(request.impuestoId());
                if (!Boolean.TRUE.equals(impuesto.getActivo())) throw new IllegalArgumentException("El impuesto debe estar activo");
                if (request.valorEspecifico() != null && request.valorEspecifico().signum() < 0) throw new IllegalArgumentException("El valor específico no puede ser negativo");
                ProductoImpuestoId id = new ProductoImpuestoId(); id.setIdProducto(producto.getIdProducto()); id.setIdImpuesto(impuesto.getIdImpuesto());
                ProductoImpuesto asociacion = productoImpuestos.findById(id).orElseGet(ProductoImpuesto::new);
                asociacion.setIdProducto(producto.getIdProducto()); asociacion.setIdImpuesto(impuesto.getIdImpuesto());
                asociacion.setValorEspecifico(request.valorEspecifico()); asociacion.setIncluidoEnPrecio(request.incluidoEnPrecio());
                asociacion.setActivo(request.activo()); productoImpuestos.save(asociacion);
            }
        }
    }

    private Producto obtener(Long id) { return productos.findById(id).orElseThrow(() -> new NoSuchElementException("No existe producto " + id)); }

    private <T> T ref(org.springframework.data.jpa.repository.JpaRepository<T, Long> repo, Long id, String nombre) {
        if (id == null) return null;
        return repo.findById(id).orElseThrow(() -> new NoSuchElementException("No existe " + nombre + " " + id));
    }

    private ProductoResponse respuesta(Producto p) {
        BigDecimal precio = precioProductoService.precioVigente(p.getIdProducto(), LocalDateTime.now())
                .map(PrecioProductoResponse::precioVenta).orElse(null);
        List<CodigoBarrasResponse> codigos = codigosBarras.findAllByProducto_IdProducto(p.getIdProducto()).stream()
                .map(this::mapearCodigoBarras).toList();
        List<PresentacionResponse> presentacionesDto = productoPresentacionService.listarPorProducto(p.getIdProducto());
        List<ProductoImpuesto> impuestosLista = productoImpuestos.findAllByIdProducto(p.getIdProducto());
        Map<Long, Impuesto> defsImpuesto = cargarDefinicionesImpuesto(impuestosLista);
        List<ProductoImpuestoResponse> impuestosDto = impuestosLista.stream()
                .map(x -> mapearImpuesto(x, defsImpuesto.get(x.getIdImpuesto()))).toList();
        List<ProductoComponenteResponse> componentesDto = Boolean.TRUE.equals(p.getEsCompuesto()) && productoComponentes != null
                ? productoComponentes.findAllActivosPorPadre(p.getIdProducto()).stream()
                        .map(this::mapearComponente).toList()
                : List.of();
        return construirRespuesta(p, precio, codigos, presentacionesDto, impuestosDto, componentesDto);
    }

    private ProductoResponse construirRespuesta(Producto p, BigDecimal precio,
                                                List<CodigoBarrasResponse> codigos,
                                                List<PresentacionResponse> presentacionesDto,
                                                List<ProductoImpuestoResponse> impuestosDto,
                                                List<ProductoComponenteResponse> componentesDto) {
        return new ProductoResponse(p.getIdProducto(), p.getSku(), p.getDescripcion(), p.getNombreFactura(),
                p.getMarca() == null ? null : p.getMarca().getIdMarca(), p.getCategoria() == null ? null : p.getCategoria().getIdCategoria(),
                p.getAgrupacion() == null ? null : p.getAgrupacion().getIdAgrupacion(), p.getMedidaInventario().getIdMedida(),
                Boolean.TRUE.equals(p.getPermiteFraccion()), Boolean.TRUE.equals(p.getControlaVencimiento()), p.getGramosAzucar(),
                Boolean.TRUE.equals(p.getActivo()), precio, codigos, presentacionesDto, impuestosDto,
                Boolean.TRUE.equals(p.getEsCompuesto()), componentesDto);
    }

    private Map<Long, List<ProductoComponenteResponse>> cargarComponentesBatch(List<Long> ids) {
        if (productoComponentes == null || ids == null || ids.isEmpty()) return Map.of();
        List<ProductoComponente> lista = productoComponentes.findAllActivosPorPadres(ids);
        if (lista == null || lista.isEmpty()) return Map.of();
        return lista.stream().collect(Collectors.groupingBy(
                pc -> pc.getProductoPadre().getIdProducto(),
                Collectors.mapping(this::mapearComponente, Collectors.toList())));
    }

    private ProductoComponenteResponse mapearComponente(ProductoComponente pc) {
        Producto h = pc.getProductoHijo();
        return new ProductoComponenteResponse(h.getIdProducto(), h.getSku(), h.getDescripcion(), pc.getCantidad());
    }

    private CodigoBarrasResponse mapearCodigoBarras(ProductoCodigoBarras c) {
        return new CodigoBarrasResponse(c.getIdCodigoBarras(), c.getCodigoBarras(), c.getTipoCodigo(),
                c.getFactorConversion(), Boolean.TRUE.equals(c.getEsPrincipal()), Boolean.TRUE.equals(c.getActivo()));
    }

    private PresentacionResponse mapearPresentacion(ProductoPresentacion pr) {
        BigDecimal desc = pr.getDescuentoVolumenPct() == null ? BigDecimal.ZERO : pr.getDescuentoVolumenPct();
        return new PresentacionResponse(pr.getIdPresentacion(), pr.getNombre(), pr.getMedida().getIdMedida(),
                pr.getFactorABase(), desc, Boolean.TRUE.equals(pr.getPermiteCompra()),
                Boolean.TRUE.equals(pr.getPermiteVenta()), Boolean.TRUE.equals(pr.getActivo()));
    }

    private Map<Long, Impuesto> cargarDefinicionesImpuesto(List<ProductoImpuesto> lista) {
        if (lista == null || lista.isEmpty()) return Map.of();
        List<Long> impuestoIds = lista.stream().map(ProductoImpuesto::getIdImpuesto).distinct().toList();
        Map<Long, Impuesto> defs = impuestoService.buscarPorIds(impuestoIds);
        return defs == null ? Map.of() : defs;
    }

    private ProductoImpuestoResponse mapearImpuesto(ProductoImpuesto x, Impuesto def) {
        return new ProductoImpuestoResponse(
                x.getIdImpuesto(),
                def == null ? null : def.getCodigo(),
                def == null ? null : def.getDescripcion(),
                def == null ? null : def.getPorcentaje(),
                def == null ? null : def.getTipo(),
                x.getValorEspecifico(),
                Boolean.TRUE.equals(x.getIncluidoEnPrecio()),
                Boolean.TRUE.equals(x.getActivo()));
    }
}
