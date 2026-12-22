package com.codevision.pos.domain.repository.ventas;

import com.codevision.pos.domain.entity.ventas.DetalleVentaComponente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DetalleVentaComponenteRepository extends JpaRepository<DetalleVentaComponente, Long> {

    @Query("""
            select c from DetalleVentaComponente c
            join fetch c.productoHijo h
            where c.detalleVenta.idDetalleVenta = :detalleVentaId
            order by h.idProducto asc
            """)
    List<DetalleVentaComponente> findAllByDetalleVentaId(@Param("detalleVentaId") Long detalleVentaId);
}
