package com.codevision.pos.domain.repository.catalogo;

import com.codevision.pos.domain.entity.catalogo.Producto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link Producto }}.
 */
@Repository
public interface ProductoRepository extends JpaRepository<Producto, Long> {
    boolean existsBySkuIgnoreCase(String sku);
    boolean existsBySkuIgnoreCaseAndIdProductoNot(String sku, Long idProducto);
    java.util.Optional<Producto> findBySkuIgnoreCase(String sku);
    Page<Producto> findByActivoTrueAndDescripcionContainingIgnoreCaseOrActivoTrueAndNombreFacturaContainingIgnoreCase(
            String descripcion, String nombreFactura, Pageable pageable);

    @Query("""
            select p from Producto p
            left join p.categoria c
            left join c.categoriaPadre cp
            left join p.marca m
            where (:activo is null or p.activo = :activo)
              and (:categoriaId is null or c.idCategoria = :categoriaId or cp.idCategoria = :categoriaId)
              and (:marcaId is null or m.idMarca = :marcaId)
              and (:q is null or lower(p.sku) like lower(concat('%', :q, '%'))
                   or lower(p.descripcion) like lower(concat('%', :q, '%'))
                   or lower(coalesce(p.nombreFactura, '')) like lower(concat('%', :q, '%')))
            """)
    Page<Producto> buscarFiltrado(@Param("q") String q,
                                  @Param("activo") Boolean activo,
                                  @Param("categoriaId") Long categoriaId,
                                  @Param("marcaId") Long marcaId,
                                  Pageable pageable);
}
