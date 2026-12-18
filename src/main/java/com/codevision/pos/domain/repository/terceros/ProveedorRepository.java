package com.codevision.pos.domain.repository.terceros;

import com.codevision.pos.domain.entity.terceros.Proveedor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositorio JPA para la entidad {{ @link Proveedor }}.
 */
@Repository
public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    @Query("""
            select p from Proveedor p
            where (:activo is null or p.activo = :activo)
              and (:q is null
                   or lower(p.razonSocial) like lower(concat('%', :q, '%'))
                   or lower(coalesce(p.nombreComercial, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(p.numeroDocumento, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(p.correo, '')) like lower(concat('%', :q, '%')))
            order by p.razonSocial asc
            """)
    Page<Proveedor> buscarFiltrado(@Param("q") String q,
                                   @Param("activo") Boolean activo,
                                   Pageable pageable);

    List<Proveedor> findByNumeroDocumentoContainingIgnoreCase(String numeroDocumento);
}
