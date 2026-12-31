package com.codevision.pos.domain.repository.compras;

import com.codevision.pos.domain.entity.compras.DetalleOrdenCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface DetalleOrdenCompraRepository extends JpaRepository<DetalleOrdenCompra, Long> {

    @Query("""
            select d from DetalleOrdenCompra d
            join fetch d.producto p
            left join fetch d.presentacion pres
            where d.ordenCompra.idOrdenCompra = :ordenId
            order by d.idDetalleOrdenCompra asc
            """)
    List<DetalleOrdenCompra> findAllByOrdenCompraId(@Param("ordenId") Long ordenId);

    interface StockEnTransitoProjection {
        Long getProductoId();
        BigDecimal getCantidadBasePendiente();
    }

    /**
     * Calcula unidades base pendientes de recibir por producto para una bodega,
     * considerando órdenes en estado APROBADA, ENVIADA o RECIBIDA_PARCIAL.
     */
    @Query(value = """
            SELECT d.id_producto AS productoId,
                   COALESCE(SUM(GREATEST(d.cantidad_ordenada - d.cantidad_recibida, 0) * d.factor_a_base), 0) AS cantidadBasePendiente
            FROM detalle_orden_compra d
            JOIN orden_compra oc ON oc.id_orden_compra = d.id_orden_compra
            WHERE oc.id_empresa = :empresaId
              AND oc.id_bodega = :bodegaId
              AND oc.estado IN ('APROBADA', 'ENVIADA', 'RECIBIDA_PARCIAL')
            GROUP BY d.id_producto
            """, nativeQuery = true)
    List<StockEnTransitoProjection> stockEnTransitoPorBodega(@Param("empresaId") Long empresaId,
                                                             @Param("bodegaId") Long bodegaId);
}
