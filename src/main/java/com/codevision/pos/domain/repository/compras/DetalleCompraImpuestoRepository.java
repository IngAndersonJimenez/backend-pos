package com.codevision.pos.domain.repository.compras;

import com.codevision.pos.domain.entity.compras.DetalleCompraImpuesto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link DetalleCompraImpuesto }}.
 */
@Repository
public interface DetalleCompraImpuestoRepository extends JpaRepository<DetalleCompraImpuesto, Long> {
    void deleteAllByDetalleCompra_FacturaCompra_IdFacturaCompra(Long facturaCompraId);
}
