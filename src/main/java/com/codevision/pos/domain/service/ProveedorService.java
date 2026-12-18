package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoPresentacion;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.ProductoProveedor;
import com.codevision.pos.domain.entity.terceros.ProductoProveedorId;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.catalogo.ProductoPresentacionRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ProductoProveedorRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.proveedor.AsociarProductoProveedorRequest;
import com.codevision.pos.domain.service.dto.proveedor.ProveedorRequest;
import com.codevision.pos.domain.service.dto.proveedor.ProveedorResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

@Service
@Transactional
public class ProveedorService {
    private final ProveedorRepository proveedores;
    private final UsuarioRepository usuarios;
    private final ProductoRepository productos;
    private final ProductoPresentacionRepository presentaciones;
    private final ProductoProveedorRepository asociaciones;

    public ProveedorService(ProveedorRepository proveedores, UsuarioRepository usuarios, ProductoRepository productos,
                           ProductoPresentacionRepository presentaciones, ProductoProveedorRepository asociaciones) {
        this.proveedores = proveedores;
        this.usuarios = usuarios;
        this.productos = productos;
        this.presentaciones = presentaciones;
        this.asociaciones = asociaciones;
    }

    public ProveedorResponse crear(ProveedorRequest request, Long usuarioId) {
        validar(request);
        usuarioActivo(usuarioId);
        Proveedor proveedor = new Proveedor();
        aplicar(proveedor, request);
        return respuesta(proveedores.save(proveedor));
    }

    public ProveedorResponse actualizar(Long id, ProveedorRequest request, Long usuarioId) {
        validar(request);
        usuarioActivo(usuarioId);
        Proveedor proveedor = obtener(id);
        aplicar(proveedor, request);
        return respuesta(proveedor);
    }

    @Transactional(readOnly = true)
    public ProveedorResponse buscar(Long id, Long usuarioId) {
        usuarioActivo(usuarioId);
        Proveedor proveedor = obtener(id);
        return respuesta(proveedor);
    }

    @Transactional(readOnly = true)
    public Page<ProveedorResponse> listar(Pageable pageable, Long usuarioId) {
        return listar(null, null, pageable, usuarioId);
    }

    @Transactional(readOnly = true)
    public Page<ProveedorResponse> listar(String q, Boolean activo, Pageable pageable, Long usuarioId) {
        usuarioActivo(usuarioId);
        String filtro = (q == null || q.isBlank()) ? null : q.trim();
        if (filtro == null && activo == null) {
            return proveedores.findAll(pageable).map(this::respuesta);
        }
        return proveedores.buscarFiltrado(filtro, activo, pageable).map(this::respuesta);
    }

    public ProveedorResponse cambiarEstado(Long id, boolean activo, Long usuarioId) {
        usuarioActivo(usuarioId);
        Proveedor proveedor = obtener(id);
        proveedor.setActivo(activo);
        return respuesta(proveedor);
    }

    public void asociarProducto(Long proveedorId, AsociarProductoProveedorRequest request, Long usuarioId) {
        usuarioActivo(usuarioId);
        Proveedor proveedor = obtener(proveedorId);
        Producto producto = productos.findById(request.productoId()).orElseThrow(() -> new NoSuchElementException("No existe producto " + request.productoId()));
        if (!Boolean.TRUE.equals(proveedor.getActivo()) || !Boolean.TRUE.equals(producto.getActivo())) throw new IllegalArgumentException("Proveedor y producto deben estar activos");
        if (request.diasReposicion() != null && request.diasReposicion() < 0) throw new IllegalArgumentException("Los días de reposición no pueden ser negativos");
        if (request.costoReferencia() != null && request.costoReferencia().signum() < 0) throw new IllegalArgumentException("El costo de referencia no puede ser negativo");
        ProductoPresentacion presentacion = null;
        if (request.presentacionId() != null) {
            presentacion = presentaciones.findByIdPresentacionAndProducto_IdProducto(request.presentacionId(), producto.getIdProducto())
                    .orElseThrow(() -> new IllegalArgumentException("La presentación no pertenece al producto"));
        }
        ProductoProveedorId id = new ProductoProveedorId();
        id.setIdProducto(producto.getIdProducto());
        id.setIdProveedor(proveedor.getIdProveedor());
        ProductoProveedor asociacion = asociaciones.findById(id).orElseGet(ProductoProveedor::new);
        asociacion.setIdProducto(producto.getIdProducto());
        asociacion.setIdProveedor(proveedor.getIdProveedor());
        asociacion.setCodigoProductoProveedor(request.codigoProductoProveedor());
        asociacion.setPresentacion(presentacion);
        asociacion.setCostoReferencia(request.costoReferencia());
        asociacion.setDiasReposicion(request.diasReposicion() == null ? 0 : request.diasReposicion());
        asociacion.setProveedorPreferido(request.proveedorPreferido());
        asociacion.setActivo(request.activo());
        asociaciones.save(asociacion);
    }

    private void validar(ProveedorRequest r) {
        if (r == null || r.razonSocial() == null || r.razonSocial().isBlank() || r.razonSocial().length() > 180) throw new IllegalArgumentException("La razón social es obligatoria");
        if (r.plazoPagoDias() < 0) throw new IllegalArgumentException("El plazo de pago no puede ser negativo");
    }
    private void aplicar(Proveedor p, ProveedorRequest r) {
        p.setTipoDocumento(r.tipoDocumento()); p.setNumeroDocumento(r.numeroDocumento());
        p.setRazonSocial(r.razonSocial().trim()); p.setNombreComercial(r.nombreComercial()); p.setContacto(r.contacto());
        p.setCorreo(r.correo()); p.setTelefono(r.telefono()); p.setDireccion(r.direccion());
        p.setPlazoPagoDias(r.plazoPagoDias()); p.setActivo(r.activo());
    }
    private Proveedor obtener(Long id) { return proveedores.findById(id).orElseThrow(() -> new NoSuchElementException("No existe proveedor " + id)); }
    private void usuarioActivo(Long usuarioId) {
        if (usuarioId == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario usuario = usuarios.findById(usuarioId).orElseThrow(() -> new NoSuchElementException("No existe usuario " + usuarioId));
        if (!Boolean.TRUE.equals(usuario.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
    }
    private ProveedorResponse respuesta(Proveedor p) {
        return new ProveedorResponse(p.getIdProveedor(), p.getTipoDocumento(), p.getNumeroDocumento(),
                p.getRazonSocial(), p.getNombreComercial(), p.getContacto(), p.getCorreo(), p.getTelefono(), p.getDireccion(),
                p.getPlazoPagoDias(), Boolean.TRUE.equals(p.getActivo()));
    }
}
