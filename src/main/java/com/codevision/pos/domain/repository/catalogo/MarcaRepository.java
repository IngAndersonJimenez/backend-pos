package com.codevision.pos.domain.repository.catalogo;

import com.codevision.pos.domain.entity.catalogo.Marca;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link Marca }}.
 */
@Repository
public interface MarcaRepository extends JpaRepository<Marca, Long> {
    boolean existsByDescripcion(String descripcion);
    boolean existsByDescripcionAndIdMarcaNot(String descripcion, Long idMarca);
}
