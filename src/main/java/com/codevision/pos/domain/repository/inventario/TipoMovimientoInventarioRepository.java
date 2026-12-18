package com.codevision.pos.domain.repository.inventario;

import com.codevision.pos.domain.entity.inventario.TipoMovimientoInventario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link TipoMovimientoInventario }}.
 */
@Repository
public interface TipoMovimientoInventarioRepository extends JpaRepository<TipoMovimientoInventario, Long> {
    java.util.Optional<TipoMovimientoInventario> findByCodigoAndActivoTrue(String codigo);
}
