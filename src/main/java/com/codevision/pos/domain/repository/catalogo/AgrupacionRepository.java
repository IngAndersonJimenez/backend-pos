package com.codevision.pos.domain.repository.catalogo;

import com.codevision.pos.domain.entity.catalogo.Agrupacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link Agrupacion }}.
 */
@Repository
public interface AgrupacionRepository extends JpaRepository<Agrupacion, Long> {
    boolean existsByDescripcion(String descripcion);
    boolean existsByDescripcionAndIdAgrupacionNot(String descripcion, Long idAgrupacion);
}
