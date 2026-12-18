package com.codevision.pos.domain.repository.catalogo;

import com.codevision.pos.domain.entity.catalogo.ProductoCodigoBarras;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link ProductoCodigoBarras }}.
 */
@Repository
public interface ProductoCodigoBarrasRepository extends JpaRepository<ProductoCodigoBarras, Long> {
    java.util.Optional<ProductoCodigoBarras> findByCodigoBarrasIgnoreCaseAndActivoTrue(String codigoBarras);
    java.util.Optional<ProductoCodigoBarras> findByCodigoBarrasIgnoreCase(String codigoBarras);
    java.util.List<ProductoCodigoBarras> findAllByProducto_IdProducto(Long productoId);
    java.util.List<ProductoCodigoBarras> findAllByProducto_IdProductoIn(java.util.Collection<Long> productoIds);
    boolean existsByCodigoBarrasIgnoreCase(String codigoBarras);
}
