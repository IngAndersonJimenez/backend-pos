package com.codevision.pos.domain.repository.compras;

import com.codevision.pos.domain.entity.compras.DetalleFacturaCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link DetalleFacturaCompra }}.
 */
@Repository
public interface DetalleFacturaCompraRepository extends JpaRepository<DetalleFacturaCompra, Long> {
    java.util.List<DetalleFacturaCompra> findAllByFacturaCompra_IdFacturaCompra(Long facturaCompraId);
    void deleteAllByFacturaCompra_IdFacturaCompra(Long facturaCompraId);
}
