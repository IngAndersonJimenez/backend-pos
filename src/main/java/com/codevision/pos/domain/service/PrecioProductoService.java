package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoPrecioHistorial;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.catalogo.ProductoPrecioHistorialRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.dto.producto.PrecioProductoRequest;
import com.codevision.pos.domain.service.dto.producto.PrecioProductoResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

@Service
@Transactional
public class PrecioProductoService {
    private final ProductoPrecioHistorialRepository precios;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;

    public PrecioProductoService(ProductoPrecioHistorialRepository precios, ProductoRepository productos, UsuarioRepository usuarios) {
        this.precios = precios; this.productos = productos; this.usuarios = usuarios;
    }

    public PrecioProductoResponse registrar(Long productoId, PrecioProductoRequest request, Long usuarioId) {
        validar(request);
        Producto producto = productos.findById(productoId).orElseThrow(() -> new NoSuchElementException("No existe producto " + productoId));
        LocalDateTime ahora = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        List<ProductoPrecioHistorial> abiertos = precios.findByProducto_IdProductoAndFechaFinIsNull(productoId);
        List<ProductoPrecioHistorial> vigentes = precios.findVigentes(productoId, ahora);
        java.util.Set<ProductoPrecioHistorial> aCerrar = new java.util.LinkedHashSet<>();
        if (abiertos != null) aCerrar.addAll(abiertos);
        if (vigentes != null) aCerrar.addAll(vigentes);
        for (ProductoPrecioHistorial anterior : aCerrar) {
            LocalDateTime cierre = anterior.getFechaInicio() != null && anterior.getFechaInicio().isAfter(ahora)
                    ? anterior.getFechaInicio()
                    : ahora;
            anterior.setFechaFin(cierre);
            precios.save(anterior);
        }
        if (!aCerrar.isEmpty()) {
            // Fuerza el UPDATE (fecha_fin != NULL) antes del INSERT para respetar uk_producto_precio_vigente en MySQL
            precios.flush();
        }
        ProductoPrecioHistorial precio = new ProductoPrecioHistorial();
        precio.setProducto(producto); precio.setPrecioVenta(request.precioVenta());
        precio.setPrecioCompraReferencia(request.precioCompraReferencia());
        if (request.precioVenta() != null && request.precioVenta().signum() > 0
                && request.precioCompraReferencia() != null && request.precioCompraReferencia().signum() > 0) {
            BigDecimal margen = request.precioVenta().subtract(request.precioCompraReferencia())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(request.precioVenta(), 4, RoundingMode.HALF_UP);
            if (margen.compareTo(BigDecimal.valueOf(-1000)) >= 0 && margen.compareTo(BigDecimal.valueOf(100)) < 0) {
                precio.setMargenPorcentaje(margen);
            }
        }
        precio.setFechaInicio(ahora);
        precio.setMotivo(limpiar(request.motivo()));
        if (usuarioId != null) precio.setUsuario(usuarios.findById(usuarioId).orElseThrow(() -> new NoSuchElementException("No existe usuario " + usuarioId)));
        return respuesta(precios.save(precio));
    }

    @Transactional(readOnly = true)
    public Optional<PrecioProductoResponse> precioVigente(Long productoId, LocalDateTime fecha) {
        if (!productos.existsById(productoId)) throw new NoSuchElementException("No existe producto " + productoId);
        return precios.findVigentes(productoId, fecha).stream().findFirst().map(this::respuesta);
    }

    @Transactional(readOnly = true)
    public List<PrecioProductoResponse> historial(Long productoId) {
        if (!productos.existsById(productoId)) throw new NoSuchElementException("No existe producto " + productoId);
        return precios.findAllByProducto_IdProductoOrderByFechaInicioDesc(productoId).stream().map(this::respuesta).toList();
    }

    private void validar(PrecioProductoRequest r) {
        if (r == null || r.precioVenta() == null || r.precioVenta().signum() < 0) throw new IllegalArgumentException("El precio de venta es obligatorio y no puede ser negativo");
        if (r.motivo() != null && r.motivo().length() > 180) throw new IllegalArgumentException("El motivo supera 180 caracteres");
    }
    private String limpiar(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private PrecioProductoResponse respuesta(ProductoPrecioHistorial p) {
        return new PrecioProductoResponse(p.getIdProductoPrecio(), p.getProducto().getIdProducto(), p.getPrecioVenta(),
                p.getPrecioCompraReferencia(), p.getFechaInicio(), p.getFechaFin(), p.getMotivo(),
                p.getUsuario() == null ? null : p.getUsuario().getIdUsuario());
    }
}
