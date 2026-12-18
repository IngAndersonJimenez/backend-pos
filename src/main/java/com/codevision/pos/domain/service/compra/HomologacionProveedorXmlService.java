package com.codevision.pos.domain.service.compra;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoCodigoBarras;
import com.codevision.pos.domain.entity.catalogo.ProductoPresentacion;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.ProductoProveedor;
import com.codevision.pos.domain.entity.terceros.ProductoProveedorAlias;
import com.codevision.pos.domain.entity.terceros.ProductoProveedorId;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.catalogo.ProductoCodigoBarrasRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoPresentacionRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ProductoProveedorAliasRepository;
import com.codevision.pos.domain.repository.terceros.ProductoProveedorRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.proveedor.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.*;

/**
 * Gestión y aprendizaje persistente de homologaciones XML (ítem de proveedor -> producto interno).
 * Soporta múltiples códigos externos por producto y emparejamiento por descripción normalizada.
 */
@Service
@Transactional
public class HomologacionProveedorXmlService {

    private final ProveedorRepository proveedores;
    private final ProductoRepository productos;
    private final ProductoPresentacionRepository presentaciones;
    private final ProductoCodigoBarrasRepository codigosBarras;
    private final ProductoProveedorRepository productoProveedores;
    private final ProductoProveedorAliasRepository aliasRepository;
    private final UsuarioRepository usuarios;

    public HomologacionProveedorXmlService(ProveedorRepository proveedores,
                                           ProductoRepository productos,
                                           ProductoPresentacionRepository presentaciones,
                                           ProductoCodigoBarrasRepository codigosBarras,
                                           ProductoProveedorRepository productoProveedores,
                                           ProductoProveedorAliasRepository aliasRepository,
                                           UsuarioRepository usuarios) {
        this.proveedores = proveedores;
        this.productos = productos;
        this.presentaciones = presentaciones;
        this.codigosBarras = codigosBarras;
        this.productoProveedores = productoProveedores;
        this.aliasRepository = aliasRepository;
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<HomologacionXmlResponse> listarPorProveedor(Long proveedorId, String q, Long usuarioId) {
        validarActor(usuarioId);
        obtenerProveedor(proveedorId);
        String filtro = (q == null || q.isBlank()) ? null : q.trim().toLowerCase(Locale.ROOT);
        return aliasRepository.findActivosConProductoPorProveedor(proveedorId).stream()
                .filter(a -> filtro == null || coincideFiltro(a, filtro))
                .map(this::toResponse)
                .toList();
    }

    public List<HomologacionXmlResponse> aprenderLote(Long proveedorId,
                                                      AprenderHomologacionesXmlRequest request,
                                                      Long usuarioId) {
        validarActor(usuarioId);
        Proveedor proveedor = obtenerProveedor(proveedorId);
        if (!Boolean.TRUE.equals(proveedor.getActivo())) {
            throw new IllegalArgumentException("El proveedor debe estar activo para registrar homologaciones");
        }
        if (request == null || request.items() == null || request.items().isEmpty()) {
            return List.of();
        }

        List<ProductoProveedorAlias> guardados = new ArrayList<>();
        for (HomologacionXmlItemRequest item : request.items()) {
            if (item == null || item.productoId() == null) {
                continue;
            }
            String codigo = truncar(limpiar(item.codigoExterno()), 80);
            String descXml = truncar(limpiar(item.descripcionXml()), 255);
            String descNorm = normalizarDescripcion(descXml);
            if (codigo == null && descNorm == null) {
                continue;
            }

            Producto producto = productos.findById(item.productoId())
                    .orElseThrow(() -> new NoSuchElementException("No existe producto " + item.productoId()));
            if (!Boolean.TRUE.equals(producto.getActivo())) {
                throw new IllegalArgumentException("El producto " + producto.getSku() + " debe estar activo");
            }

            ProductoPresentacion presentacion = null;
            if (item.presentacionId() != null) {
                presentacion = presentaciones
                        .findByIdPresentacionAndProducto_IdProducto(item.presentacionId(), producto.getIdProducto())
                        .orElseThrow(() -> new IllegalArgumentException("La presentación no pertenece al producto"));
            }

            BigDecimal costo = normalizarCosto(item.ultimoCosto());

            Optional<ProductoProveedorAlias> existente = Optional.empty();
            if (codigo != null) {
                existente = aliasRepository.findFirstByProveedor_IdProveedorAndCodigoExternoIgnoreCaseAndActivoTrue(
                        proveedorId, codigo);
            }
            if (existente.isEmpty() && descNorm != null) {
                existente = aliasRepository.findFirstByProveedor_IdProveedorAndDescripcionNormalizadaAndActivoTrue(
                        proveedorId, descNorm);
            }

            ProductoProveedorAlias alias = existente.orElseGet(ProductoProveedorAlias::new);
            boolean esNuevo = alias.getIdAlias() == null;
            alias.setProveedor(proveedor);
            alias.setProducto(producto);
            if (presentacion != null) {
                alias.setPresentacion(presentacion);
            } else if (esNuevo) {
                alias.setPresentacion(null);
            }
            if (codigo != null) {
                alias.setCodigoExterno(codigo);
            }
            if (descXml != null) {
                alias.setDescripcionXml(descXml);
                alias.setDescripcionNormalizada(descNorm);
            }
            if (costo != null) {
                alias.setUltimoCosto(costo);
            }
            alias.setActivo(true);
            alias.setVecesUsado(esNuevo ? 1 : (alias.getVecesUsado() == null ? 1 : alias.getVecesUsado() + 1));
            ProductoProveedorAlias saved = aliasRepository.save(alias);
            guardados.add(saved);

            sincronizarProductoProveedor(proveedor, producto, presentacion, codigo, costo);
        }

        return guardados.stream().map(this::toResponse).toList();
    }

    public void eliminarAlias(Long proveedorId, Long aliasId, Long usuarioId) {
        validarActor(usuarioId);
        obtenerProveedor(proveedorId);
        ProductoProveedorAlias alias = aliasRepository.findByIdAliasAndProveedor_IdProveedor(aliasId, proveedorId)
                .orElseThrow(() -> new NoSuchElementException("No existe homologación " + aliasId + " para el proveedor"));
        alias.setActivo(false);
        aliasRepository.save(alias);
    }

    @Transactional(readOnly = true)
    public List<SugerirHomologacionLineaResponse> sugerirEmparejamientos(Long proveedorId,
                                                                         SugerirHomologacionesRequest request,
                                                                         Long usuarioId) {
        validarActor(usuarioId);
        Proveedor proveedor = obtenerProveedor(proveedorId);
        if (request == null || request.lineas() == null || request.lineas().isEmpty()) {
            return List.of();
        }
        IndiceProveedor indice = construirIndice(proveedor.getIdProveedor());
        List<SugerirHomologacionLineaResponse> resultados = new ArrayList<>(request.lineas().size());
        for (SugerirHomologacionLineaRequest linea : request.lineas()) {
            if (linea == null) continue;
            ResultadoEmparejamiento match = emparejarConIndice(
                    indice, linea.codigoExterno(), linea.codigoEstandar(), linea.descripcionXml());
            resultados.add(new SugerirHomologacionLineaResponse(
                    linea.numeroLinea(),
                    match.producto() != null ? match.producto().getIdProducto() : null,
                    match.producto() != null ? match.producto().getSku() : null,
                    match.producto() != null ? match.producto().getDescripcion() : null,
                    match.presentacionId(),
                    match.metodo()));
        }
        return resultados;
    }

    @Transactional(readOnly = true)
    public IndiceProveedor construirIndice(Long proveedorId) {
        if (proveedorId == null) {
            return IndiceProveedor.VACIO;
        }
        Map<String, ProductoProveedorAlias> porCodigoAlias = new HashMap<>();
        Map<String, ProductoProveedorAlias> porDescripcionAlias = new HashMap<>();
        for (ProductoProveedorAlias alias : aliasRepository.findActivosConProductoPorProveedor(proveedorId)) {
            if (alias.getProducto() == null || !Boolean.TRUE.equals(alias.getProducto().getActivo())) {
                continue;
            }
            if (alias.getCodigoExterno() != null && !alias.getCodigoExterno().isBlank()) {
                porCodigoAlias.putIfAbsent(alias.getCodigoExterno().trim().toUpperCase(Locale.ROOT), alias);
            }
            if (alias.getDescripcionNormalizada() != null && !alias.getDescripcionNormalizada().isBlank()) {
                porDescripcionAlias.putIfAbsent(alias.getDescripcionNormalizada(), alias);
            }
        }

        Map<String, ProductoProveedor> porCodigoProveedor = new HashMap<>();
        for (ProductoProveedor pp : productoProveedores.findAllByIdProveedor(proveedorId)) {
            if (!Boolean.TRUE.equals(pp.getActivo())) continue;
            if (pp.getCodigoProductoProveedor() != null && !pp.getCodigoProductoProveedor().isBlank()) {
                porCodigoProveedor.putIfAbsent(pp.getCodigoProductoProveedor().trim().toUpperCase(Locale.ROOT), pp);
            }
        }
        return new IndiceProveedor(porCodigoAlias, porDescripcionAlias, porCodigoProveedor);
    }

    @Transactional(readOnly = true)
    public ResultadoEmparejamiento emparejarConIndice(IndiceProveedor indice,
                                                      String codigoExterno,
                                                      String codigoEstandar,
                                                      String descripcionXml) {
        List<String> candidatos = new ArrayList<>(2);
        if (codigoExterno != null && !codigoExterno.isBlank()) candidatos.add(codigoExterno.trim());
        if (codigoEstandar != null && !codigoEstandar.isBlank() && !candidatos.contains(codigoEstandar.trim())) {
            candidatos.add(codigoEstandar.trim());
        }

        // 1. Alias aprendido por código externo del proveedor
        if (indice != null && !indice.porCodigoAlias().isEmpty()) {
            for (String code : candidatos) {
                ProductoProveedorAlias alias = indice.porCodigoAlias().get(code.toUpperCase(Locale.ROOT));
                if (alias != null && alias.getProducto() != null && Boolean.TRUE.equals(alias.getProducto().getActivo())) {
                    Long presId = alias.getPresentacion() != null ? alias.getPresentacion().getIdPresentacion() : null;
                    return new ResultadoEmparejamiento(alias.getProducto(), presId, "ALIAS_CODIGO_PROVEEDOR");
                }
            }
        }

        // 2. Vínculo directo en producto_proveedor por código externo
        if (indice != null && !indice.porCodigoProveedor().isEmpty()) {
            for (String code : candidatos) {
                ProductoProveedor pp = indice.porCodigoProveedor().get(code.toUpperCase(Locale.ROOT));
                if (pp != null) {
                    Optional<Producto> prod = productos.findById(pp.getIdProducto())
                            .filter(p -> Boolean.TRUE.equals(p.getActivo()));
                    if (prod.isPresent()) {
                        Long presId = pp.getPresentacion() != null ? pp.getPresentacion().getIdPresentacion() : null;
                        return new ResultadoEmparejamiento(prod.get(), presId, "CODIGO_PROVEEDOR");
                    }
                }
            }
        }

        // 3. Alias aprendido por descripción normalizada del XML
        String descNorm = normalizarDescripcion(descripcionXml);
        if (indice != null && descNorm != null && !indice.porDescripcionAlias().isEmpty()) {
            ProductoProveedorAlias alias = indice.porDescripcionAlias().get(descNorm);
            if (alias != null && alias.getProducto() != null && Boolean.TRUE.equals(alias.getProducto().getActivo())) {
                Long presId = alias.getPresentacion() != null ? alias.getPresentacion().getIdPresentacion() : null;
                return new ResultadoEmparejamiento(alias.getProducto(), presId, "ALIAS_DESCRIPCION_XML");
            }
        }

        // 4. Código de barras (EAN/GTIN)
        for (String code : candidatos) {
            Optional<ProductoCodigoBarras> barcode = codigosBarras.findByCodigoBarrasIgnoreCaseAndActivoTrue(code);
            if (barcode.isPresent() && Boolean.TRUE.equals(barcode.get().getProducto().getActivo())) {
                return new ResultadoEmparejamiento(barcode.get().getProducto(), null, "CODIGO_BARRAS");
            }
        }

        // 5. SKU interno
        for (String code : candidatos) {
            Optional<Producto> bySku = productos.findBySkuIgnoreCase(code)
                    .filter(p -> Boolean.TRUE.equals(p.getActivo()));
            if (bySku.isPresent()) {
                return new ResultadoEmparejamiento(bySku.get(), null, "SKU");
            }
        }

        return new ResultadoEmparejamiento(null, null, "NO_ENCONTRADO");
    }

    public static String normalizarDescripcion(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String sinTildes = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        String limpio = sinTildes
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", " ")
                .trim();
        if (limpio.isEmpty()) {
            return null;
        }
        return limpio.length() > 255 ? limpio.substring(0, 255).trim() : limpio;
    }

    private void sincronizarProductoProveedor(Proveedor proveedor,
                                              Producto producto,
                                              ProductoPresentacion presentacion,
                                              String codigoExterno,
                                              BigDecimal costo) {
        ProductoProveedorId id = new ProductoProveedorId();
        id.setIdProducto(producto.getIdProducto());
        id.setIdProveedor(proveedor.getIdProveedor());
        Optional<ProductoProveedor> opt = productoProveedores.findById(id);
        ProductoProveedor pp = opt.orElseGet(ProductoProveedor::new);
        boolean esNuevo = opt.isEmpty();
        pp.setIdProducto(producto.getIdProducto());
        pp.setIdProveedor(proveedor.getIdProveedor());
        if (codigoExterno != null) {
            pp.setCodigoProductoProveedor(codigoExterno);
        }
        if (presentacion != null) {
            pp.setPresentacion(presentacion);
        }
        if (costo != null) {
            pp.setCostoReferencia(costo);
        }
        if (esNuevo) {
            pp.setDiasReposicion(0);
            pp.setProveedorPreferido(false);
        }
        pp.setActivo(true);
        productoProveedores.save(pp);
    }

    private boolean coincideFiltro(ProductoProveedorAlias a, String filtro) {
        return contains(a.getCodigoExterno(), filtro)
                || contains(a.getDescripcionXml(), filtro)
                || (a.getProducto() != null && (contains(a.getProducto().getSku(), filtro)
                || contains(a.getProducto().getDescripcion(), filtro)));
    }

    private boolean contains(String value, String filtro) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(filtro);
    }

    private BigDecimal normalizarCosto(BigDecimal costo) {
        if (costo == null) return null;
        if (costo.signum() < 0) {
            throw new IllegalArgumentException("El costo de referencia no puede ser negativo");
        }
        return costo.setScale(4, RoundingMode.HALF_UP);
    }

    private String limpiar(String val) {
        if (val == null) return null;
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String truncar(String val, int max) {
        if (val == null) return null;
        return val.length() > max ? val.substring(0, max) : val;
    }

    private Proveedor obtenerProveedor(Long id) {
        return proveedores.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No existe proveedor " + id));
    }

    private void validarActor(Long actorId) {
        if (actorId == null) {
            throw new AccessDeniedException("Se requiere un usuario autenticado");
        }
        Usuario actor = usuarios.findById(actorId)
                .orElseThrow(() -> new NoSuchElementException("No existe usuario " + actorId));
        if (!Boolean.TRUE.equals(actor.getActivo())) {
            throw new AccessDeniedException("El usuario está inactivo");
        }
    }

    private HomologacionXmlResponse toResponse(ProductoProveedorAlias a) {
        return new HomologacionXmlResponse(
                a.getIdAlias(),
                a.getProveedor().getIdProveedor(),
                a.getProducto().getIdProducto(),
                a.getProducto().getSku(),
                a.getProducto().getDescripcion(),
                a.getPresentacion() != null ? a.getPresentacion().getIdPresentacion() : null,
                a.getCodigoExterno(),
                a.getDescripcionXml(),
                a.getUltimoCosto(),
                a.getVecesUsado() == null ? 1 : a.getVecesUsado(),
                a.getActualizadoEn());
    }

    public record IndiceProveedor(
            Map<String, ProductoProveedorAlias> porCodigoAlias,
            Map<String, ProductoProveedorAlias> porDescripcionAlias,
            Map<String, ProductoProveedor> porCodigoProveedor) {
        public static final IndiceProveedor VACIO = new IndiceProveedor(Map.of(), Map.of(), Map.of());
    }

    public record ResultadoEmparejamiento(
            Producto producto,
            Long presentacionId,
            String metodo) {
    }
}
