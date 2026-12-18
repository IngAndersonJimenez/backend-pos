package com.codevision.pos.domain.repository.analitica;

import com.codevision.pos.domain.entity.analitica.RotacionProducto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link RotacionProducto }}.
 */
@Repository
public interface RotacionProductoRepository extends JpaRepository<RotacionProducto, Long> {
}
