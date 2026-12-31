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

    interface VentaCategoriaProjection {
        Long getCategoriaId();
        String getCategoria();
        java.math.BigDecimal getUnidades();
        java.math.BigDecimal getTotal();
    }

    @Query(value = """
            SELECT COALESCE(cp.id_categoria, c.id_categoria, 0) AS categoriaId,
                   COALESCE(cp.descripcion, c.descripcion, 'Sin categoría') AS categoria,
                   COALESCE(SUM(d.cantidad_base), 0) AS unidades,
                   COALESCE(SUM(d.total), 0) AS total
            FROM detalle_factura_venta d
            JOIN factura_venta f ON f.id_factura_venta = d.id_factura_venta
            JOIN sucursal s ON s.id_sucursal = f.id_sucursal
            JOIN producto p ON p.id_producto = d.id_producto
            LEFT JOIN categoria c ON c.id_categoria = p.id_categoria
            LEFT JOIN categoria cp ON cp.id_categoria = c.id_categoria_padre
            WHERE s.id_empresa = :empresaId
              AND f.estado = 'PAGADA'
              AND f.fecha_venta >= :desde
              AND f.fecha_venta <= :hasta
            GROUP BY COALESCE(cp.id_categoria, c.id_categoria, 0),
                     COALESCE(cp.descripcion, c.descripcion, 'Sin categoría')
            ORDER BY total DESC, categoria ASC
            LIMIT :limite
            """, nativeQuery = true)
    List<VentaCategoriaProjection> ventasPorCategoria(@Param("empresaId") Long empresaId,
                                                      @Param("desde") LocalDateTime desde,
                                                      @Param("hasta") LocalDateTime hasta,
                                                      @Param("limite") int limite);

    interface RentabilidadVentasProjection {
        java.math.BigDecimal getVentasNetas();
        java.math.BigDecimal getCostoEstimado();
        java.math.BigDecimal getVentasNetasConCosto();
    }

    @Query(value = """
            SELECT COALESCE(SUM(GREATEST(d.subtotal - d.descuento, 0)), 0) AS ventasNetas,
                   COALESCE(SUM(d.cantidad_base * COALESCE(i.costo_promedio, 0)), 0) AS costoEstimado,
                   COALESCE(SUM(CASE
                       WHEN COALESCE(i.costo_promedio, 0) > 0 THEN GREATEST(d.subtotal - d.descuento, 0)
                       ELSE 0
                   END), 0) AS ventasNetasConCosto
            FROM detalle_factura_venta d
            JOIN factura_venta f ON f.id_factura_venta = d.id_factura_venta
            JOIN sucursal s ON s.id_sucursal = f.id_sucursal
            LEFT JOIN inventario i ON i.id_producto = d.id_producto AND i.id_bodega = f.id_bodega
            WHERE s.id_empresa = :empresaId
              AND f.estado = 'PAGADA'
              AND f.fecha_venta >= :desde
              AND f.fecha_venta <= :hasta
            """, nativeQuery = true)
    RentabilidadVentasProjection resumirRentabilidadVentas(@Param("empresaId") Long empresaId,
                                                           @Param("desde") LocalDateTime desde,
                                                           @Param("hasta") LocalDateTime hasta);

    interface VentaMensualProductoProjection {
        Long getProductoId();
        Integer getAnio();
        Integer getMes();
        java.math.BigDecimal getCantidadVendida();
        java.math.BigDecimal getValorVendido();
    }

    @Query(value = """
            SELECT d.id_producto AS productoId,
                   YEAR(f.fecha_venta) AS anio,
                   MONTH(f.fecha_venta) AS mes,
                   COALESCE(SUM(d.cantidad_base), 0) AS cantidadVendida,
                   COALESCE(SUM(d.total), 0) AS valorVendido
            FROM detalle_factura_venta d
            JOIN factura_venta f ON f.id_factura_venta = d.id_factura_venta
            JOIN sucursal s ON s.id_sucursal = f.id_sucursal
            WHERE s.id_empresa = :empresaId
              AND f.id_bodega = :bodegaId
              AND f.estado = 'PAGADA'
              AND f.fecha_venta >= :desde
              AND f.fecha_venta < :hastaExclusiva
            GROUP BY d.id_producto, YEAR(f.fecha_venta), MONTH(f.fecha_venta)
            ORDER BY d.id_producto ASC, anio ASC, mes ASC
            """, nativeQuery = true)
    List<VentaMensualProductoProjection> ventasMensualesPorBodega(@Param("empresaId") Long empresaId,
                                                                  @Param("bodegaId") Long bodegaId,
                                                                  @Param("desde") LocalDateTime desde,
                                                                  @Param("hastaExclusiva") LocalDateTime hastaExclusiva);

    interface VentaMesActualProjection {
        Long getProductoId();
        java.math.BigDecimal getCantidadVendida();
        java.math.BigDecimal getValorVendido();
    }

    @Query(value = """
            SELECT d.id_producto AS productoId,
                   COALESCE(SUM(d.cantidad_base), 0) AS cantidadVendida,
                   COALESCE(SUM(d.total), 0) AS valorVendido
            FROM detalle_factura_venta d
            JOIN factura_venta f ON f.id_factura_venta = d.id_factura_venta
            JOIN sucursal s ON s.id_sucursal = f.id_sucursal
            WHERE s.id_empresa = :empresaId
              AND f.id_bodega = :bodegaId
              AND f.estado = 'PAGADA'
              AND f.fecha_venta >= :desde
              AND f.fecha_venta < :hastaExclusiva
            GROUP BY d.id_producto
            """, nativeQuery = true)
    List<VentaMesActualProjection> ventasMesActualPorBodega(@Param("empresaId") Long empresaId,
                                                            @Param("bodegaId") Long bodegaId,
                                                            @Param("desde") LocalDateTime desde,
                                                            @Param("hastaExclusiva") LocalDateTime hastaExclusiva);
}
