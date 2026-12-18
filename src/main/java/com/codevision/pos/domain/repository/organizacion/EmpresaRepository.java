package com.codevision.pos.domain.repository.organizacion;

import com.codevision.pos.domain.entity.organizacion.Empresa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link Empresa }}.
 */
@Repository
public interface EmpresaRepository extends JpaRepository<Empresa, Long> {
    boolean existsByTipoDocumentoAndNumeroDocumentoAndIdEmpresaNot(String tipoDocumento, String numeroDocumento, Long idEmpresa);
}
