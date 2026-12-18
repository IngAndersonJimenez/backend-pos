package com.codevision.pos.domain.repository.devoluciones;

import com.codevision.pos.domain.entity.devoluciones.DetalleDevolucionCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * Repositorio JPA para la entidad {{ @link DetalleDevolucionCompra }}.
 */
@Repository
public interface DetalleDevolucionCompraRepository extends JpaRepository<DetalleDevolucionCompra, Long> {
    List<DetalleDevolucionCompra> findAllByDevolucionCompra_IdDevolucionCompra(Long devolucionId);

    @Query("""
            select coalesce(sum(d.cantidad), 0)
            from DetalleDevolucionCompra d
            where d.detalleCompra.idDetalleCompra = :detalleCompraId
              and d.devolucionCompra.estado <> 'ANULADA'
              and (:excluirDevolucionId is null or d.devolucionCompra.idDevolucionCompra <> :excluirDevolucionId)
            """)
    BigDecimal sumarCantidadDevueltaActiva(@Param("detalleCompraId") Long detalleCompraId,
                                           @Param("excluirDevolucionId") Long excluirDevolucionId);
}
