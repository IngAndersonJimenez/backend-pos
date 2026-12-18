package com.codevision.pos.domain.repository.catalogo;

import com.codevision.pos.domain.entity.catalogo.ProductoPresentacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link ProductoPresentacion }}.
 */
@Repository
public interface ProductoPresentacionRepository extends JpaRepository<ProductoPresentacion, Long> {
    java.util.Optional<ProductoPresentacion> findByIdPresentacionAndProducto_IdProducto(Long idPresentacion, Long idProducto);
    java.util.List<ProductoPresentacion> findAllByProducto_IdProducto(Long productoId);
    java.util.List<ProductoPresentacion> findAllByProducto_IdProductoIn(java.util.Collection<Long> productoIds);
    java.util.Optional<ProductoPresentacion> findByProducto_IdProductoAndNombreIgnoreCase(Long productoId, String nombre);
    boolean existsByProducto_IdProductoAndNombre(Long productoId, String nombre);
    boolean existsByProducto_IdProductoAndNombreAndIdPresentacionNot(Long productoId, String nombre, Long idPresentacion);
}
