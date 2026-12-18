package com.codevision.pos.domain.repository.pagos;

import com.codevision.pos.domain.entity.pagos.CuentaPorPagar;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

/**
 * Repositorio JPA para la entidad {{ @link CuentaPorPagar }}.
 */
@Repository
public interface CuentaPorPagarRepository extends JpaRepository<CuentaPorPagar, Long> {
    boolean existsByFacturaCompra_IdFacturaCompra(Long idFacturaCompra);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CuentaPorPagar c join fetch c.facturaCompra where c.idCuentaPorPagar = :id")
    java.util.Optional<CuentaPorPagar> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CuentaPorPagar c join fetch c.facturaCompra where c.facturaCompra.idFacturaCompra = :facturaCompraId")
    java.util.Optional<CuentaPorPagar> findByFacturaCompraForUpdate(@Param("facturaCompraId") Long facturaCompraId);

    @EntityGraph(attributePaths = {"facturaCompra", "facturaCompra.proveedor", "facturaCompra.empresa"})
    Page<CuentaPorPagar> findAllByFacturaCompra_Empresa_IdEmpresaOrderByFechaVencimientoAsc(
            Long empresaId, Pageable pageable);

    @EntityGraph(attributePaths = {"facturaCompra", "facturaCompra.proveedor", "facturaCompra.empresa"})
    Page<CuentaPorPagar> findAllByFacturaCompra_Empresa_IdEmpresaAndFacturaCompra_Proveedor_IdProveedorOrderByFechaVencimientoAsc(
            Long empresaId, Long proveedorId, Pageable pageable);

    @EntityGraph(attributePaths = {"facturaCompra", "facturaCompra.proveedor", "facturaCompra.empresa"})
    @Query("""
            select c from CuentaPorPagar c
            join c.facturaCompra f
            join f.proveedor p
            where f.empresa.idEmpresa = :empresaId
              and (:proveedorId is null or p.idProveedor = :proveedorId)
              and (:q is null
                   or lower(f.numeroFactura) like lower(concat('%', :q, '%'))
                   or lower(p.razonSocial) like lower(concat('%', :q, '%'))
                   or lower(coalesce(p.numeroDocumento, '')) like lower(concat('%', :q, '%')))
              and (:estado is null
                   or (:estado = 'ABIERTAS' and c.estado in ('PENDIENTE', 'VENCIDA') and c.saldoPendiente > 0)
                   or (:estado = 'VENCIDA' and (c.estado = 'VENCIDA' or (c.estado = 'PENDIENTE' and c.saldoPendiente > 0 and c.fechaVencimiento < :hoy)))
                   or (:estado = 'PENDIENTE' and c.estado = 'PENDIENTE' and c.saldoPendiente > 0 and c.fechaVencimiento >= :hoy)
                   or (:estado in ('PAGADA', 'ANULADA') and c.estado = :estado))
            order by
              case when c.estado in ('PENDIENTE', 'VENCIDA') and c.saldoPendiente > 0 then 0 else 1 end asc,
              c.fechaVencimiento asc,
              c.idCuentaPorPagar desc
            """)
    Page<CuentaPorPagar> buscarFiltrado(@Param("empresaId") Long empresaId,
                                        @Param("proveedorId") Long proveedorId,
                                        @Param("estado") String estado,
                                        @Param("q") String q,
                                        @Param("hoy") LocalDate hoy,
                                        Pageable pageable);

    interface ResumenProjection {
        java.math.BigDecimal getTotalPendiente();
        java.math.BigDecimal getTotalVencido();
        Long getCuentasAbiertas();
        Long getCuentasVencidas();
        Long getProximasAVencer7Dias();
    }

    @Query("""
            select
              coalesce(sum(case when c.estado in ('PENDIENTE', 'VENCIDA') and c.saldoPendiente > 0 then c.saldoPendiente else 0 end), 0) as totalPendiente,
              coalesce(sum(case when c.estado in ('PENDIENTE', 'VENCIDA') and c.saldoPendiente > 0 and c.fechaVencimiento < :hoy then c.saldoPendiente else 0 end), 0) as totalVencido,
              coalesce(sum(case when c.estado in ('PENDIENTE', 'VENCIDA') and c.saldoPendiente > 0 then 1 else 0 end), 0) as cuentasAbiertas,
              coalesce(sum(case when c.estado in ('PENDIENTE', 'VENCIDA') and c.saldoPendiente > 0 and c.fechaVencimiento < :hoy then 1 else 0 end), 0) as cuentasVencidas,
              coalesce(sum(case when c.estado in ('PENDIENTE', 'VENCIDA') and c.saldoPendiente > 0 and c.fechaVencimiento >= :hoy and c.fechaVencimiento <= :hasta then 1 else 0 end), 0) as proximasAVencer7Dias
            from CuentaPorPagar c
            where c.facturaCompra.empresa.idEmpresa = :empresaId
            """)
    ResumenProjection resumenPorEmpresa(@Param("empresaId") Long empresaId,
                                        @Param("hoy") LocalDate hoy,
                                        @Param("hasta") LocalDate hasta);
}
