package com.codevision.pos.domain.repository.inventario;

import com.codevision.pos.domain.entity.inventario.DetalleTransferenciaInventario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link DetalleTransferenciaInventario }}.
 */
@Repository
public interface DetalleTransferenciaInventarioRepository extends JpaRepository<DetalleTransferenciaInventario, Long> {
    java.util.List<DetalleTransferenciaInventario> findAllByTransferencia_IdTransferencia(Long transferenciaId);
}
