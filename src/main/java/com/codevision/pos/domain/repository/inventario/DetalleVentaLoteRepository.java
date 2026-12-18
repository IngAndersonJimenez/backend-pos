package com.codevision.pos.domain.repository.inventario;

import com.codevision.pos.domain.entity.inventario.DetalleVentaLote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link DetalleVentaLote }}.
 */
@Repository
public interface DetalleVentaLoteRepository extends JpaRepository<DetalleVentaLote, Long> {
    java.util.List<DetalleVentaLote> findAllByDetalleVenta_IdDetalleVenta(Long detalleVentaId);
}
