package com.codevision.pos.domain.repository.devoluciones;

import com.codevision.pos.domain.entity.devoluciones.DetalleDevolucionVenta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * Repositorio JPA para la entidad {{ @link DetalleDevolucionVenta }}.
 */
@Repository
public interface DetalleDevolucionVentaRepository extends JpaRepository<DetalleDevolucionVenta, Long> {
    List<DetalleDevolucionVenta> findAllByDevolucionVenta_IdDevolucionVenta(Long devolucionId);

    @Query("""
            select coalesce(sum(d.cantidad), 0)
            from DetalleDevolucionVenta d
            where d.detalleVenta.idDetalleVenta = :detalleVentaId
              and d.devolucionVenta.estado <> 'ANULADA'
              and (:excluirDevolucionId is null or d.devolucionVenta.idDevolucionVenta <> :excluirDevolucionId)
            """)
    BigDecimal sumarCantidadDevueltaActiva(@Param("detalleVentaId") Long detalleVentaId,
                                           @Param("excluirDevolucionId") Long excluirDevolucionId);
}
