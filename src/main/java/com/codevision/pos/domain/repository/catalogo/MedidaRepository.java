package com.codevision.pos.domain.repository.catalogo;

import com.codevision.pos.domain.entity.catalogo.Medida;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link Medida }}.
 */
@Repository
public interface MedidaRepository extends JpaRepository<Medida, Long> {
    boolean existsByAbreviatura(String abreviatura);
    boolean existsByAbreviaturaAndIdMedidaNot(String abreviatura, Long idMedida);
}
