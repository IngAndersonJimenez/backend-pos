package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.promociones.Promocion;
import com.codevision.pos.domain.entity.promociones.PromocionProducto;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.organizacion.EmpresaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.promociones.PromocionProductoRepository;
import com.codevision.pos.domain.repository.promociones.PromocionRepository;
import com.codevision.pos.domain.service.dto.promocion.PromocionRequest;
import com.codevision.pos.domain.service.dto.promocion.PromocionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class PromocionService {
    private static final Set<String> TIPOS = Set.of("PORCENTAJE", "VALOR_FIJO", "PRECIO_ESPECIAL", "CANTIDAD_X_PRECIO");
    private static final Set<String> ESTADOS = Set.of("BORRADOR", "ACTIVA", "FINALIZADA", "CANCELADA");
    private static final BigDecimal CIEN = new BigDecimal("100");
    private static final BigDecimal DOS = new BigDecimal("2");

    private final PromocionRepository promociones;
    private final PromocionProductoRepository productosPromocion;
    private final EmpresaRepository empresas;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;

    public PromocionService(PromocionRepository promociones,
                            PromocionProductoRepository productosPromocion,
                            EmpresaRepository empresas,
                            ProductoRepository productos,
                            UsuarioRepository usuarios) {
        this.promociones = promociones;
        this.productosPromocion = productosPromocion;
        this.empresas = empresas;
        this.productos = productos;
        this.usuarios = usuarios;
    }

    public PromocionResponse registrarBorrador(PromocionRequest request, Long actorId) {
        Usuario actor = usuario(actorId);
        Long empresaId = request != null && request.empresaId() != null
                ? request.empresaId()
                : actor.getEmpresa().getIdEmpresa();
        validar(request, empresaId);
        Empresa empresa = empresas.findById(empresaId)
                .orElseThrow(() -> new NoSuchElementException("No existe empresa " + empresaId));
        autorizar(actor, empresa.getIdEmpresa());

        Promocion promocion = new Promocion();
        promocion.setEmpresa(empresa);
        aplicar(promocion, request);
        promocion.setEstado("BORRADOR");
        promociones.save(promocion);

        sincronizarProductos(promocion.getIdPromocion(), request.productoIds());
        return respuesta(promocion);
    }

    public PromocionResponse actualizar(Long id, PromocionRequest request, Long actorId) {
        Usuario actor = usuario(actorId);
        Promocion promocion = obtener(id);
        autorizar(actor, promocion.getEmpresa().getIdEmpresa());
        if ("FINALIZADA".equals(promocion.getEstado()) || "CANCELADA".equals(promocion.getEstado())) {
            throw new IllegalStateException("No se puede editar una promoción en estado " + promocion.getEstado());
        }
        Long empresaId = promocion.getEmpresa().getIdEmpresa();
        validar(request, empresaId);
        if ("ACTIVA".equals(promocion.getEstado()) && (request.productoIds() == null || request.productoIds().isEmpty())) {
            throw new IllegalArgumentException("Una promoción activa debe tener al menos un producto asociado");
        }

        aplicar(promocion, request);
        promociones.save(promocion);
        productosPromocion.deleteAllByIdPromocion(promocion.getIdPromocion());
        productosPromocion.flush();
        sincronizarProductos(promocion.getIdPromocion(), request.productoIds());
        return respuesta(promocion);
    }

    public PromocionResponse activar(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        Promocion promocion = obtener(id);
        autorizar(actor, promocion.getEmpresa().getIdEmpresa());
        if (!"BORRADOR".equals(promocion.getEstado())) {
            throw new IllegalStateException("Solo se pueden activar promociones en estado BORRADOR");
        }
        if (promocion.getFechaFin() != null && !promocion.getFechaFin().isAfter(LocalDateTime.now())) {
            throw new IllegalStateException("La fecha fin de la promoción ya expiró; actualiza las fechas antes de activar");
        }
        if (productosPromocion.findAllByIdPromocion(promocion.getIdPromocion()).isEmpty()) {
            throw new IllegalStateException("Debes asociar al menos un producto antes de activar la promoción");
        }
        promocion.setEstado("ACTIVA");
        return respuesta(promociones.save(promocion));
    }

    public PromocionResponse finalizar(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        Promocion promocion = obtener(id);
        autorizar(actor, promocion.getEmpresa().getIdEmpresa());
        if (!"ACTIVA".equals(promocion.getEstado())) {
            throw new IllegalStateException("Solo se pueden finalizar promociones en estado ACTIVA");
        }
        promocion.setEstado("FINALIZADA");
        return respuesta(promociones.save(promocion));
    }

    public PromocionResponse cancelar(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        Promocion promocion = obtener(id);
        autorizar(actor, promocion.getEmpresa().getIdEmpresa());
        if ("FINALIZADA".equals(promocion.getEstado()) || "CANCELADA".equals(promocion.getEstado())) {
            throw new IllegalStateException("No se puede cancelar una promoción en estado " + promocion.getEstado());
        }
        promocion.setEstado("CANCELADA");
        return respuesta(promociones.save(promocion));
    }

    @Transactional(readOnly = true)
    public PromocionResponse consultar(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        Promocion p = obtener(id);
        autorizar(actor, p.getEmpresa().getIdEmpresa());
        return respuesta(p);
    }

    @Transactional(readOnly = true)
    public Page<PromocionResponse> listarPorEmpresa(Long empresaId, String estado, String q,
                                                    Pageable pageable, Long actorId) {
        Usuario actor = usuario(actorId);
        Long targetEmpresaId = empresaId != null ? empresaId : actor.getEmpresa().getIdEmpresa();
        autorizar(actor, targetEmpresaId);
        if (!empresas.existsById(targetEmpresaId)) {
            throw new NoSuchElementException("No existe empresa " + targetEmpresaId);
        }
        String estadoNorm = normalizarEstado(estado);
        String qNorm = (q == null || q.isBlank()) ? null : q.trim();
        return promociones.buscarPorEmpresa(targetEmpresaId, estadoNorm, qNorm, pageable).map(this::respuesta);
    }

    private void sincronizarProductos(Long promocionId, List<Long> productoIds) {
        if (productoIds == null) return;
        for (Long productoId : productoIds) {
            if (!productos.existsById(productoId)) {
                throw new NoSuchElementException("No existe producto " + productoId);
            }
            PromocionProducto relacion = new PromocionProducto();
            relacion.setIdPromocion(promocionId);
            relacion.setIdProducto(productoId);
            productosPromocion.save(relacion);
        }
    }

    private void aplicar(Promocion p, PromocionRequest r) {
        p.setNombre(r.nombre().trim());
        p.setDescripcion(limpiar(r.descripcion()));
        p.setTipo(r.tipo().trim().toUpperCase(Locale.ROOT));
        p.setValor(r.valor());
        p.setFechaInicio(r.fechaInicio());
        p.setFechaFin(r.fechaFin());
    }

    private void validar(PromocionRequest r, Long empresaId) {
        if (r == null || empresaId == null) throw new IllegalArgumentException("La empresa es obligatoria");
        if (r.nombre() == null || r.nombre().isBlank() || r.nombre().trim().length() > 120)
            throw new IllegalArgumentException("El nombre es obligatorio (máximo 120 caracteres)");
        if (r.descripcion() != null && r.descripcion().length() > 250)
            throw new IllegalArgumentException("La descripción supera 250 caracteres");
        if (r.tipo() == null || !TIPOS.contains(r.tipo().trim().toUpperCase(Locale.ROOT)))
            throw new IllegalArgumentException("Tipo de promoción no permitido por el modelo de datos");
        String tipo = r.tipo().trim().toUpperCase(Locale.ROOT);
        if (r.valor() == null || r.valor().signum() <= 0)
            throw new IllegalArgumentException("El valor de la promoción debe ser mayor que cero");
        if ("PORCENTAJE".equals(tipo) && r.valor().compareTo(CIEN) > 0)
            throw new IllegalArgumentException("El porcentaje de descuento no puede superar 100%");
        if ("CANTIDAD_X_PRECIO".equals(tipo) && r.valor().compareTo(DOS) < 0)
            throw new IllegalArgumentException("En promociones Cantidad x Precio el valor mínimo es 2 (ej. 2 para 2x1, 3 para 3x2)");
        if (r.fechaInicio() == null || r.fechaFin() == null || !r.fechaFin().isAfter(r.fechaInicio()))
            throw new IllegalArgumentException("La fecha fin debe ser posterior a la fecha inicio");
        if (r.productoIds() != null && r.productoIds().stream().anyMatch(Objects::isNull))
            throw new IllegalArgumentException("Los productos asociados requieren identificador");
        if (r.productoIds() != null && r.productoIds().stream().distinct().count() != r.productoIds().size())
            throw new IllegalArgumentException("No se puede repetir un producto en la promoción");
    }

    private String normalizarEstado(String estado) {
        if (estado == null || estado.isBlank()) return null;
        String norm = estado.trim().toUpperCase(Locale.ROOT);
        if ("TODAS".equals(norm) || "ALL".equals(norm)) return null;
        if (!ESTADOS.contains(norm)) throw new IllegalArgumentException("Estado de promoción inválido: " + estado);
        return norm;
    }

    private String limpiar(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private Promocion obtener(Long id) { return promociones.findById(id).orElseThrow(() -> new NoSuchElementException("No existe promoción " + id)); }

    private Usuario usuario(Long id) {
        if (id == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario u = usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id));
        if (!Boolean.TRUE.equals(u.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return u;
    }

    private void autorizar(Usuario usuario, Long empresaId) {
        if (!Objects.equals(usuario.getEmpresa().getIdEmpresa(), empresaId))
            throw new AccessDeniedException("El usuario no pertenece a la empresa de la promoción");
    }

    private PromocionResponse respuesta(Promocion p) {
        List<Long> productIds = productosPromocion.findAllByIdPromocion(p.getIdPromocion())
                .stream()
                .map(PromocionProducto::getIdProducto)
                .toList();
        Map<Long, Producto> mapaProductos = productIds.isEmpty()
                ? Map.of()
                : productos.findAllById(productIds).stream()
                        .collect(Collectors.toMap(Producto::getIdProducto, Function.identity()));
        List<PromocionResponse.ProductoResumen> resumenes = productIds.stream()
                .map(id -> {
                    Producto prod = mapaProductos.get(id);
                    return prod != null
                            ? new PromocionResponse.ProductoResumen(prod.getIdProducto(), prod.getSku(), prod.getDescripcion())
                            : new PromocionResponse.ProductoResumen(id, "", "Producto #" + id);
                })
                .toList();

        LocalDateTime ahora = LocalDateTime.now();
        boolean vigente = "ACTIVA".equals(p.getEstado())
                && p.getFechaInicio() != null && !ahora.isBefore(p.getFechaInicio())
                && p.getFechaFin() != null && !ahora.isAfter(p.getFechaFin());

        return new PromocionResponse(
                p.getIdPromocion(),
                p.getEmpresa().getIdEmpresa(),
                p.getNombre(),
                p.getDescripcion(),
                p.getTipo(),
                p.getValor(),
                p.getFechaInicio(),
                p.getFechaFin(),
                p.getEstado(),
                vigente,
                productIds,
                resumenes);
    }
}
