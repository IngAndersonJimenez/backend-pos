package com.codevision.pos.domain.repository.catalogo;

import com.codevision.pos.domain.entity.catalogo.ProductoImpuesto;
import com.codevision.pos.domain.entity.catalogo.ProductoImpuestoId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link ProductoImpuesto }}.
 */
@Repository
public interface ProductoImpuestoRepository extends JpaRepository<ProductoImpuesto, ProductoImpuestoId> {
    java.util.List<ProductoImpuesto> findAllByIdProductoAndActivoTrue(Long idProducto);
    java.util.List<ProductoImpuesto> findAllByIdProducto(Long idProducto);
    java.util.List<ProductoImpuesto> findAllByIdProductoIn(java.util.Collection<Long> idProductos);
}
