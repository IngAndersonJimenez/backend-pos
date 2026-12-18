package com.codevision.pos.domain.repository.ventas;

import com.codevision.pos.domain.entity.ventas.DetalleVentaImpuesto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link DetalleVentaImpuesto }}.
 */
@Repository
public interface DetalleVentaImpuestoRepository extends JpaRepository<DetalleVentaImpuesto, Long> {
    java.util.List<DetalleVentaImpuesto> findAllByDetalleVenta_IdDetalleVentaIn(java.util.Collection<Long> detalleVentaIds);
}
