package com.codevision.pos.domain.repository.terceros;

import com.codevision.pos.domain.entity.terceros.Cliente;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link Cliente }}.
 */
@Repository
public interface ClienteRepository extends JpaRepository<Cliente, Long> {
    Page<Cliente> findAllByEmpresa_IdEmpresa(Long empresaId, Pageable pageable);

    @Query("""
            select c from Cliente c
            where c.empresa.idEmpresa = :empresaId
              and (:activo is null or c.activo = :activo)
              and (:q is null or lower(c.nombre) like lower(concat('%', :q, '%'))
                   or lower(coalesce(c.numeroDocumento, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(c.correo, '')) like lower(concat('%', :q, '%')))
            """)
    Page<Cliente> buscarPorEmpresaFiltrado(@Param("empresaId") Long empresaId,
                                           @Param("q") String q,
                                           @Param("activo") Boolean activo,
                                           Pageable pageable);

    boolean existsByEmpresa_IdEmpresaAndTipoDocumentoAndNumeroDocumento(Long empresaId, String tipoDocumento, String numeroDocumento);
    boolean existsByEmpresa_IdEmpresaAndTipoDocumentoAndNumeroDocumentoAndIdClienteNot(Long empresaId, String tipoDocumento, String numeroDocumento, Long idCliente);
}
