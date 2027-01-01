package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoPresentacion;
import com.codevision.pos.domain.repository.catalogo.ProductoPresentacionRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.service.dto.producto.PresentacionRequest;
import com.codevision.pos.domain.service.dto.producto.PresentacionResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional
public class ProductoPresentacionService {
    private final ProductoPresentacionRepository presentaciones;
    private final ProductoRepository productos;
    private final MedidaService medidas;

    public ProductoPresentacionService(ProductoPresentacionRepository presentaciones, ProductoRepository productos, MedidaService medidas) {
        this.presentaciones = presentaciones; this.productos = productos; this.medidas = medidas;
    }

    public PresentacionResponse crear(Long productoId, PresentacionRequest request) {
        validar(request); Producto producto = producto(productoId); validarNombre(productoId, request.nombre().trim(), null);
        return respuesta(presentaciones.save(aplicar(new ProductoPresentacion(), producto, request)));
    }

    public PresentacionResponse actualizar(Long productoId, Long id, PresentacionRequest request) {
        validar(request); ProductoPresentacion presentacion = presentaciones.findByIdPresentacionAndProducto_IdProducto(id, productoId)
                .orElseThrow(() -> new NoSuchElementException("No existe presentación " + id + " para el producto " + productoId));
        validarNombre(productoId, request.nombre().trim(), id);
        return respuesta(aplicar(presentacion, presentacion.getProducto(), request));
    }

    @Transactional(readOnly = true)
    public List<PresentacionResponse> listarPorProducto(Long productoId) {
        producto(productoId);
        return presentaciones.findAllByProducto_IdProducto(productoId).stream().map(this::respuesta).toList();
    }

    @Transactional(readOnly = true)
    public PresentacionResponse consultar(Long productoId, Long id) {
        return presentaciones.findByIdPresentacionAndProducto_IdProducto(id, productoId).map(this::respuesta)
                .orElseThrow(() -> new NoSuchElementException("No existe presentación " + id + " para el producto " + productoId));
    }

    public void sincronizar(Long productoId, List<PresentacionRequest> requests) {
        Producto producto = producto(productoId);
        if (requests == null) return;
        requests.forEach(this::validar);
        java.util.Set<String> nombresVistos = new java.util.HashSet<>();
        for (PresentacionRequest request : requests) {
            String norm = request.nombre().trim().toLowerCase();
            if (!nombresVistos.add(norm)) {
                throw new IllegalArgumentException("No puedes repetir el nombre de presentación en el producto: " + request.nombre().trim());
            }
        }
        presentaciones.findAllByProducto_IdProducto(productoId).forEach(p -> p.setActivo(false));
        for (PresentacionRequest request : requests) {
            ProductoPresentacion presentacion = presentaciones.findByProducto_IdProductoAndNombreIgnoreCase(productoId, request.nombre().trim())
                    .orElseGet(ProductoPresentacion::new);
            presentaciones.save(aplicar(presentacion, producto, request));
        }
    }

    public PresentacionResponse cambiarEstado(Long productoId, Long id, boolean activo) {
        ProductoPresentacion p = presentaciones.findByIdPresentacionAndProducto_IdProducto(id, productoId)
                .orElseThrow(() -> new NoSuchElementException("No existe presentación " + id + " para el producto " + productoId));
        p.setActivo(activo); return respuesta(p);
    }

    private ProductoPresentacion aplicar(ProductoPresentacion p, Producto producto, PresentacionRequest r) {
        var medida = medidas.exigir(r.medidaId());
        if (!Boolean.TRUE.equals(medida.getActivo())) throw new IllegalArgumentException("La medida debe estar activa");
        p.setProducto(producto); p.setNombre(r.nombre().trim()); p.setMedida(medida); p.setFactorABase(r.factorABase());
        BigDecimal desc = r.descuentoVolumenPct() == null ? BigDecimal.ZERO : r.descuentoVolumenPct().setScale(2, RoundingMode.HALF_UP);
        p.setDescuentoVolumenPct(desc);
        p.setPermiteCompra(r.permiteCompra()); p.setPermiteVenta(r.permiteVenta()); p.setActivo(r.activo());
        return p;
    }

    private void validar(PresentacionRequest r) {
        if (r == null || r.nombre() == null || r.nombre().isBlank() || r.nombre().trim().length() > 80
                || r.factorABase() == null || r.factorABase().signum() <= 0 || r.medidaId() == null)
            throw new IllegalArgumentException("Nombre, medida y factor positivo son obligatorios para presentación");
        if (r.descuentoVolumenPct() != null
                && (r.descuentoVolumenPct().signum() < 0 || r.descuentoVolumenPct().compareTo(BigDecimal.valueOf(100)) >= 0)) {
            throw new IllegalArgumentException("El descuento por volumen debe estar entre 0% y menor a 100%");
        }
    }

    public static void validarTopesDescuentoVolumen(List<PresentacionRequest> requests,
                                                    BigDecimal precioVenta,
                                                    BigDecimal costoReferencia) {
        if (requests == null || requests.isEmpty()) return;
        boolean tieneDescuento = requests.stream()
                .anyMatch(r -> r != null && r.activo()
                        && r.descuentoVolumenPct() != null
                        && r.descuentoVolumenPct().signum() > 0);
        if (!tieneDescuento) return;

        if (costoReferencia == null || costoReferencia.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Para configurar descuento por volumen primero debes registrar el costo sin IVA del producto");
        }
        if (precioVenta == null || precioVenta.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Para configurar descuento por volumen el producto debe tener un precio de venta válido");
        }
        BigDecimal margenRealPct = precioVenta.subtract(costoReferencia)
                .multiply(BigDecimal.valueOf(100))
                .divide(precioVenta, 4, RoundingMode.HALF_UP);
        if (margenRealPct.signum() <= 0) {
            throw new IllegalArgumentException(
                    "No se puede configurar descuento por volumen porque el producto no tiene margen positivo");
        }
        BigDecimal maxDescuentoPct = margenRealPct.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
        for (PresentacionRequest r : requests) {
            if (r == null || !r.activo() || r.descuentoVolumenPct() == null || r.descuentoVolumenPct().signum() <= 0) continue;
            if (r.descuentoVolumenPct().compareTo(maxDescuentoPct) > 0) {
                throw new IllegalArgumentException(
                        "El descuento por volumen de '" + r.nombre().trim() + "' (" + r.descuentoVolumenPct()
                                + "%) supera la mitad del margen unitario (máximo permitido: " + maxDescuentoPct + "%)");
            }
        }
    }
    private void validarNombre(Long productoId, String nombre, Long id) {
        boolean exists = id == null ? presentaciones.existsByProducto_IdProductoAndNombre(productoId, nombre)
                : presentaciones.existsByProducto_IdProductoAndNombreAndIdPresentacionNot(productoId, nombre, id);
        if (exists) throw new IllegalArgumentException("Ya existe una presentación con ese nombre para el producto");
    }
    private Producto producto(Long id) { return productos.findById(id).orElseThrow(() -> new NoSuchElementException("No existe producto " + id)); }
    private PresentacionResponse respuesta(ProductoPresentacion p) {
        BigDecimal desc = p.getDescuentoVolumenPct() == null ? BigDecimal.ZERO : p.getDescuentoVolumenPct();
        return new PresentacionResponse(p.getIdPresentacion(), p.getNombre(), p.getMedida().getIdMedida(), p.getFactorABase(),
                desc,
                Boolean.TRUE.equals(p.getPermiteCompra()), Boolean.TRUE.equals(p.getPermiteVenta()), Boolean.TRUE.equals(p.getActivo()));
    }
}
