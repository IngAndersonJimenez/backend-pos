package com.codevision.pos.domain.repository.catalogo;

import com.codevision.pos.domain.entity.catalogo.Categoria;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link Categoria }}.
 */
@Repository
public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
    boolean existsByCategoriaPadreIsNullAndDescripcion(String descripcion);
    boolean existsByCategoriaPadreIsNullAndDescripcionAndIdCategoriaNot(String descripcion, Long idCategoria);
    boolean existsByCategoriaPadre_IdCategoriaAndDescripcion(Long padreId, String descripcion);
    boolean existsByCategoriaPadre_IdCategoriaAndDescripcionAndIdCategoriaNot(Long padreId, String descripcion, Long idCategoria);
    Page<Categoria> findByDescripcionContainingIgnoreCase(String descripcion, Pageable pageable);
}
