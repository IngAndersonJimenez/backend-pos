package com.codevision.pos.domain.repository.catalogo;

import com.codevision.pos.domain.entity.catalogo.ProductoComponente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ProductoComponenteRepository extends JpaRepository<ProductoComponente, Long> {

    @Query("""
            select pc from ProductoComponente pc
            join fetch pc.productoHijo h
            where pc.productoPadre.idProducto = :padreId
              and pc.activo = true
            order by h.idProducto asc
            """)
    List<ProductoComponente> findAllActivosPorPadre(@Param("padreId") Long padreId);

    @Query("""
            select pc from ProductoComponente pc
            join fetch pc.productoHijo h
            where pc.productoPadre.idProducto in :padreIds
              and pc.activo = true
            order by h.idProducto asc
            """)
    List<ProductoComponente> findAllActivosPorPadres(@Param("padreIds") Collection<Long> padreIds);

    boolean existsByProductoHijo_IdProductoAndActivoTrueAndProductoPadre_ActivoTrue(Long productoHijoId);
}
