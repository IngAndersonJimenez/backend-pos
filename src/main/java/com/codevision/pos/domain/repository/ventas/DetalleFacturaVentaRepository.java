package com.codevision.pos.domain.repository.ventas;

import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repositorio JPA para la entidad {{ @link DetalleFacturaVenta }}.
 */
@Repository
public interface DetalleFacturaVentaRepository extends JpaRepository<DetalleFacturaVenta, Long> {
    List<DetalleFacturaVenta> findAllByFacturaVenta_IdFacturaVenta(Long facturaVentaId);

    @Query("""
            select d.producto.idProducto, d.producto.sku, d.producto.descripcion,
                   coalesce(sum(d.cantidadBase), 0), coalesce(sum(d.total), 0)
            from DetalleFacturaVenta d
            where d.facturaVenta.sucursal.empresa.idEmpresa = :empresaId
              and d.facturaVenta.estado = 'PAGADA'
              and d.facturaVenta.fechaVenta >= :desde
              and d.facturaVenta.fechaVenta <= :hasta
            group by d.producto.idProducto, d.producto.sku, d.producto.descripcion
            order by coalesce(sum(d.total), 0) desc
            """)
    List<Object[]> topProductosVendidos(@Param("empresaId") Long empresaId,
                                        @Param("desde") LocalDateTime desde,
                                        @Param("hasta") LocalDateTime hasta,
                                        Pageable pageable);
}
