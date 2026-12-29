package com.codevision.pos.domain.repository.organizacion;

import com.codevision.pos.domain.entity.organizacion.Bodega;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link Bodega }}.
 */
@Repository
public interface BodegaRepository extends JpaRepository<Bodega, Long> {
    java.util.List<Bodega> findAllBySucursal_IdSucursalOrderByNombreAsc(Long sucursalId);
    long countBySucursal_Empresa_IdEmpresa(Long empresaId);
    boolean existsBySucursal_IdSucursalAndCodigo(Long sucursalId, String codigo);
    boolean existsBySucursal_IdSucursalAndCodigoAndIdBodegaNot(Long sucursalId, String codigo, Long idBodega);
}
