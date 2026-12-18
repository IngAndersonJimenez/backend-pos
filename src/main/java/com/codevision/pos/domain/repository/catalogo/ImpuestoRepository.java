package com.codevision.pos.domain.repository.catalogo;

import com.codevision.pos.domain.entity.catalogo.Impuesto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link Impuesto }}.
 */
@Repository
public interface ImpuestoRepository extends JpaRepository<Impuesto, Long> {
    boolean existsByCodigo(String codigo);
    boolean existsByCodigoAndIdImpuestoNot(String codigo, Long idImpuesto);
}
