package com.codevision.pos.domain.repository.ventas;

import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Repositorio JPA para la entidad {{ @link FacturaVenta }}.
 */
@Repository
public interface FacturaVentaRepository extends JpaRepository<FacturaVenta, Long> {
    boolean existsBySucursal_IdSucursalAndConsecutivo(Long idSucursal, String consecutivo);

    Optional<FacturaVenta> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from FacturaVenta f where f.idFacturaVenta = :id")
    Optional<FacturaVenta> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select f from FacturaVenta f
            where f.sucursal.empresa.idEmpresa = :empresaId
              and (:sucursalId is null or f.sucursal.idSucursal = :sucursalId)
              and (:estado is null or f.estado = :estado)
              and (:desde is null or f.fechaVenta >= :desde)
              and (:hasta is null or f.fechaVenta <= :hasta)
              and (:q is null or lower(f.consecutivo) like lower(concat('%', :q, '%'))
                   or lower(coalesce(f.nombreClienteSnapshot, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(f.numeroDocumentoCliente, '')) like lower(concat('%', :q, '%')))
            order by f.fechaVenta desc, f.idFacturaVenta desc
            """)
    Page<FacturaVenta> buscarPorEmpresa(@Param("empresaId") Long empresaId,
                                        @Param("sucursalId") Long sucursalId,
                                        @Param("estado") String estado,
                                        @Param("q") String q,
                                        @Param("desde") LocalDateTime desde,
                                        @Param("hasta") LocalDateTime hasta,
                                        Pageable pageable);

    interface ResumenVentasProjection {
        java.math.BigDecimal getTotal();
        Long getTransacciones();
    }

    interface VentaDiariaProjection {
        String getFecha();
        java.math.BigDecimal getTotal();
        Long getTransacciones();
    }

    @Query("""
            select coalesce(sum(f.total), 0) as total, count(f.idFacturaVenta) as transacciones
            from FacturaVenta f
            where f.sucursal.empresa.idEmpresa = :empresaId
              and f.estado = 'PAGADA'
              and f.fechaVenta >= :desde
              and f.fechaVenta < :hastaExclusiva
            """)
    ResumenVentasProjection resumirPagadasEnRango(@Param("empresaId") Long empresaId,
                                                  @Param("desde") LocalDateTime desde,
                                                  @Param("hastaExclusiva") LocalDateTime hastaExclusiva);

    @Query(value = """
            SELECT DATE_FORMAT(f.fecha_venta, '%Y-%m-%d') AS fecha,
                   COALESCE(SUM(f.total), 0) AS total,
                   COUNT(f.id_factura_venta) AS transacciones
            FROM factura_venta f
            JOIN sucursal s ON s.id_sucursal = f.id_sucursal
            WHERE s.id_empresa = :empresaId
              AND f.estado = 'PAGADA'
              AND f.fecha_venta >= :desde
              AND f.fecha_venta < :hastaExclusiva
            GROUP BY DATE_FORMAT(f.fecha_venta, '%Y-%m-%d')
            ORDER BY fecha ASC
            """, nativeQuery = true)
    java.util.List<VentaDiariaProjection> ventasDiariasPagadas(@Param("empresaId") Long empresaId,
                                                               @Param("desde") LocalDateTime desde,
                                                               @Param("hastaExclusiva") LocalDateTime hastaExclusiva);
}
