package com.codevision.pos.domain.repository.terceros;

import com.codevision.pos.domain.entity.terceros.ProductoProveedor;
import com.codevision.pos.domain.entity.terceros.ProductoProveedorId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio JPA para la entidad {{ @link ProductoProveedor }}.
 */
@Repository
public interface ProductoProveedorRepository extends JpaRepository<ProductoProveedor, ProductoProveedorId> {
    Optional<ProductoProveedor> findFirstByIdProveedorAndCodigoProductoProveedorIgnoreCaseAndActivoTrue(
            Long idProveedor, String codigoProductoProveedor);
    List<ProductoProveedor> findAllByIdProveedor(Long idProveedor);
    List<ProductoProveedor> findAllByActivoTrue();

    @Query("""
            select pp from ProductoProveedor pp
            left join fetch pp.presentacion pres
            where pp.activo = true
            """)
    List<ProductoProveedor> findAllActivosConPresentacion();
}
