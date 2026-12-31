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
                   or (:soloConStock = true and (i.unidadesDisponibles > 0 or i.unidadesReservadas > 0))
                   or (:soloConStock = false and i.unidadesDisponibles <= 0 and i.unidadesReservadas <= 0))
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
                   or (:soloConStock = true and (i.unidadesDisponibles > 0 or i.unidadesReservadas > 0))
                   or (:soloConStock = false and i.unidadesDisponibles <= 0 and i.unidadesReservadas <= 0))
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

    boolean existsByProducto_IdProductoAndUnidadesDisponiblesGreaterThan(Long productoId, java.math.BigDecimal min);

    boolean existsByProducto_IdProductoAndUnidadesReservadasGreaterThan(Long productoId, java.math.BigDecimal min);

    interface ProductoReposicionProjection {
        Long getProductoId();
        String getSku();
        String getDescripcion();
        Long getBodegaId();
        String getBodegaNombre();
        java.math.BigDecimal getStockActual();
        java.math.BigDecimal getStockMinimo();
        java.math.BigDecimal getStockMaximo();
        java.math.BigDecimal getUnidadesVendidasPeriodo();
    }

    @Query(value = """
            SELECT p.id_producto AS productoId,
                   p.sku AS sku,
                   p.descripcion AS descripcion,
                   b.id_bodega AS bodegaId,
                   b.nombre AS bodegaNombre,
                   i.unidades_disponibles AS stockActual,
                   GREATEST(COALESCE(pa.punto_reorden, 0), COALESCE(pa.stock_minimo, 0)) AS stockMinimo,
                   pa.stock_maximo AS stockMaximo,
                   COALESCE(v.vendidas, 0) AS unidadesVendidasPeriodo
            FROM inventario i
            JOIN producto p ON p.id_producto = i.id_producto
            JOIN bodega b ON b.id_bodega = i.id_bodega
            JOIN sucursal s ON s.id_sucursal = b.id_sucursal
            LEFT JOIN producto_abastecimiento pa
              ON pa.id_producto = i.id_producto AND pa.id_bodega = i.id_bodega
            LEFT JOIN (
                SELECT d.id_producto, COALESCE(SUM(d.cantidad_base), 0) AS vendidas
                FROM detalle_factura_venta d
                JOIN factura_venta f ON f.id_factura_venta = d.id_factura_venta
                JOIN sucursal s2 ON s2.id_sucursal = f.id_sucursal
                WHERE s2.id_empresa = :empresaId
                  AND f.estado = 'PAGADA'
                  AND f.fecha_venta >= :desde
                  AND f.fecha_venta <= :hasta
                GROUP BY d.id_producto
            ) v ON v.id_producto = i.id_producto
            WHERE s.id_empresa = :empresaId
              AND b.activo = 1
              AND p.activo = 1
              AND (
                    i.unidades_disponibles <= 0
                    OR (
                        GREATEST(COALESCE(pa.punto_reorden, 0), COALESCE(pa.stock_minimo, 0)) > 0
                        AND i.unidades_disponibles <= GREATEST(COALESCE(pa.punto_reorden, 0), COALESCE(pa.stock_minimo, 0))
                    )
                  )
            ORDER BY COALESCE(v.vendidas, 0) DESC,
                     CASE
                         WHEN i.unidades_disponibles <= 0
                              AND GREATEST(COALESCE(pa.punto_reorden, 0), COALESCE(pa.stock_minimo, 0)) > 0 THEN 0
                         WHEN GREATEST(COALESCE(pa.punto_reorden, 0), COALESCE(pa.stock_minimo, 0)) > 0 THEN 1
                         ELSE 2
                     END ASC,
                     (GREATEST(COALESCE(pa.punto_reorden, 0), COALESCE(pa.stock_minimo, 0)) - i.unidades_disponibles) DESC,
                     i.unidades_disponibles ASC,
                     p.descripcion ASC
            LIMIT :limite
            """, nativeQuery = true)
    java.util.List<ProductoReposicionProjection> topProductosPorReponer(@Param("empresaId") Long empresaId,
                                                                        @Param("desde") java.time.LocalDateTime desde,
                                                                        @Param("hasta") java.time.LocalDateTime hasta,
                                                                        @Param("limite") int limite);

    @Query("""
            select i from Inventario i
            join fetch i.producto p
            where i.bodega.idBodega = :bodegaId
              and p.activo = true
              and (p.esCompuesto = false or p.esCompuesto is null)
            order by p.descripcion asc
            """)
    java.util.List<Inventario> findAllActivosNoCompuestosByBodega(@Param("bodegaId") Long bodegaId);
}
