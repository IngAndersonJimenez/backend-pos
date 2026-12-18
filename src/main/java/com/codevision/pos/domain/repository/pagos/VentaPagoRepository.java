package com.codevision.pos.domain.repository.pagos;

import com.codevision.pos.domain.entity.pagos.VentaPago;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link VentaPago }}.
 */
@Repository
public interface VentaPagoRepository extends JpaRepository<VentaPago, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from VentaPago p join fetch p.facturaVenta join fetch p.medioPago where p.idVentaPago = :id")
    java.util.Optional<VentaPago> findByIdForUpdate(@Param("id") Long id);

    org.springframework.data.domain.Page<VentaPago> findAllByFacturaVenta_IdFacturaVentaOrderByFechaPagoDesc(
            Long facturaVentaId, org.springframework.data.domain.Pageable pageable);

    java.util.List<VentaPago> findAllByFacturaVenta_IdFacturaVenta(Long facturaVentaId);

    @Query("select coalesce(sum(p.valor), 0) from VentaPago p where p.facturaVenta.idFacturaVenta = :ventaId and p.estado = 'CONFIRMADO'")
    java.math.BigDecimal sumarConfirmados(@Param("ventaId") Long ventaId);

    @Query("select coalesce(sum(p.valor), 0) from VentaPago p where p.facturaVenta.idFacturaVenta = :ventaId and p.estado in ('REGISTRADO', 'CONFIRMADO')")
    java.math.BigDecimal sumarVigentes(@Param("ventaId") Long ventaId);

    @Query("""
            select p.medioPago.codigo, p.medioPago.descripcion, count(p.idVentaPago), coalesce(sum(p.valor), 0)
            from VentaPago p
            where p.facturaVenta.cajaSesion.idCajaSesion = :sesionId
              and p.facturaVenta.estado = 'PAGADA'
              and p.estado = 'CONFIRMADO'
            group by p.medioPago.codigo, p.medioPago.descripcion
            order by p.medioPago.descripcion asc
            """)
    java.util.List<Object[]> resumirConfirmadosPorSesion(@Param("sesionId") Long sesionId);

    @Query("""
            select count(distinct p.facturaVenta.idFacturaVenta)
            from VentaPago p
            where p.facturaVenta.cajaSesion.idCajaSesion = :sesionId
              and p.facturaVenta.estado = 'PAGADA'
              and p.estado = 'CONFIRMADO'
            """)
    long contarVentasPagadasPorSesion(@Param("sesionId") Long sesionId);

    @Query("""
            select p.medioPago.codigo, p.medioPago.descripcion, count(p.idVentaPago), coalesce(sum(p.valor), 0)
            from VentaPago p
            where p.facturaVenta.sucursal.empresa.idEmpresa = :empresaId
              and p.facturaVenta.estado = 'PAGADA'
              and p.estado = 'CONFIRMADO'
              and p.facturaVenta.fechaVenta >= :desde
              and p.facturaVenta.fechaVenta <= :hasta
            group by p.medioPago.codigo, p.medioPago.descripcion
            order by coalesce(sum(p.valor), 0) desc
            """)
    java.util.List<Object[]> resumirConfirmadosPorEmpresaYRango(@Param("empresaId") Long empresaId,
                                                                @Param("desde") java.time.LocalDateTime desde,
                                                                @Param("hasta") java.time.LocalDateTime hasta);
}
