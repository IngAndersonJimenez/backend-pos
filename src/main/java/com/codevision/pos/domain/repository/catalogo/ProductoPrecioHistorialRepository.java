package com.codevision.pos.domain.repository.catalogo;

import com.codevision.pos.domain.entity.catalogo.ProductoPrecioHistorial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Repositorio JPA para la entidad {{ @link ProductoPrecioHistorial }}.
 */
@Repository
public interface ProductoPrecioHistorialRepository extends JpaRepository<ProductoPrecioHistorial, Long> {
    java.util.List<ProductoPrecioHistorial> findAllByProducto_IdProductoOrderByFechaInicioDesc(Long productoId);
    java.util.List<ProductoPrecioHistorial> findByProducto_IdProductoAndFechaFinIsNull(Long productoId);
    @Query("select p from ProductoPrecioHistorial p where p.producto.idProducto = :productoId " +
            "and p.fechaInicio <= :fecha and (p.fechaFin is null or p.fechaFin > :fecha) " +
            "order by p.fechaInicio desc")
    java.util.List<ProductoPrecioHistorial> findVigentes(@Param("productoId") Long productoId,
                                                         @Param("fecha") LocalDateTime fecha);

    @Query("select p from ProductoPrecioHistorial p where p.producto.idProducto in :productoIds " +
            "and p.fechaInicio <= :fecha and (p.fechaFin is null or p.fechaFin > :fecha) " +
            "order by p.fechaInicio desc")
    java.util.List<ProductoPrecioHistorial> findVigentesPorProductos(@Param("productoIds") java.util.Collection<Long> productoIds,
                                                                     @Param("fecha") LocalDateTime fecha);
}
