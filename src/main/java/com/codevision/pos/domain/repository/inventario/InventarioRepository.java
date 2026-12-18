package com.codevision.pos.domain.repository.inventario;

import com.codevision.pos.domain.entity.inventario.Inventario;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositorio JPA para la entidad {{ @link Inventario }}.
 */
@Repository
public interface InventarioRepository extends JpaRepository<Inventario, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventario i where i.producto.idProducto = :productoId and i.bodega.idBodega = :bodegaId")
    Optional<Inventario> findForUpdate(@Param("productoId") Long productoId, @Param("bodegaId") Long bodegaId);

    @Query("select i from Inventario i join fetch i.producto where i.producto.idProducto = :productoId and i.bodega.idBodega = :bodegaId")
    Optional<Inventario> findByProducto_IdProductoAndBodega_IdBodega(@Param("productoId") Long productoId,
                                                                     @Param("bodegaId") Long bodegaId);

    Page<Inventario> findAllByBodega_IdBodega(Long bodegaId, Pageable pageable);

    @Query(value = """
            select i from Inventario i
            join fetch i.producto p
            where i.bodega.idBodega = :bodegaId
              and (:q is null
                   or lower(p.sku) like lower(concat('%', :q, '%'))
                   or lower(p.descripcion) like lower(concat('%', :q, '%'))
                   or lower(coalesce(p.nombreFactura, '')) like lower(concat('%', :q, '%')))
              and (:soloConStock is null
                   or (:soloConStock = true and i.unidadesDisponibles > 0)
                   or (:soloConStock = false and i.unidadesDisponibles <= 0))
            order by p.descripcion asc
            """,
           countQuery = """
            select count(i) from Inventario i
            join i.producto p
            where i.bodega.idBodega = :bodegaId
              and (:q is null
                   or lower(p.sku) like lower(concat('%', :q, '%'))
                   or lower(p.descripcion) like lower(concat('%', :q, '%'))
                   or lower(coalesce(p.nombreFactura, '')) like lower(concat('%', :q, '%')))
              and (:soloConStock is null
                   or (:soloConStock = true and i.unidadesDisponibles > 0)
                   or (:soloConStock = false and i.unidadesDisponibles <= 0))
            """)
    Page<Inventario> buscarPorBodega(@Param("bodegaId") Long bodegaId,
                                     @Param("q") String q,
                                     @Param("soloConStock") Boolean soloConStock,
                                     Pageable pageable);

    @Query("""
            select count(i)
            from Inventario i
            where i.bodega.sucursal.empresa.idEmpresa = :empresaId
              and i.bodega.activo = true
              and i.producto.activo = true
              and i.unidadesDisponibles <= 0
            """)
    long contarSinStockPorEmpresa(@Param("empresaId") Long empresaId);
}
