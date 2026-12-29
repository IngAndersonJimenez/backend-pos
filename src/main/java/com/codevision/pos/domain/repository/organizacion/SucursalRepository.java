package com.codevision.pos.domain.repository.organizacion;

import com.codevision.pos.domain.entity.organizacion.Sucursal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

/**
 * Repositorio JPA para la entidad {{ @link Sucursal }}.
 */
@Repository
public interface SucursalRepository extends JpaRepository<Sucursal, Long> {
    boolean existsByEmpresa_IdEmpresa(Long empresaId);
    long countByEmpresa_IdEmpresa(Long empresaId);
    boolean existsByEmpresa_IdEmpresaAndCodigo(Long empresaId, String codigo);
    boolean existsByEmpresa_IdEmpresaAndCodigoAndIdSucursalNot(Long empresaId, String codigo, Long idSucursal);

    @Query("select s from Sucursal s join fetch s.empresa where s.idSucursal = :id")
    java.util.Optional<Sucursal> findWithEmpresaById(@Param("id") Long id);

    java.util.Optional<Sucursal> findByIdSucursalAndEmpresa_IdEmpresa(Long idSucursal, Long empresaId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sucursal s where s.idSucursal = :id and s.empresa.idEmpresa = :empresaId")
    java.util.Optional<Sucursal> findByIdAndEmpresaForUpdate(@Param("id") Long id,
                                                              @Param("empresaId") Long empresaId);

    @Query("select s from Sucursal s join s.empresa e where e.idEmpresa = :empresaId " +
            "and (:termino is null or lower(s.codigo) like :termino or lower(s.nombre) like :termino " +
            "or lower(coalesce(s.ciudad, '')) like :termino or lower(coalesce(s.direccion, '')) like :termino)")
    Page<Sucursal> buscarPorEmpresa(@Param("empresaId") Long empresaId,
                                    @Param("termino") String termino,
                                    Pageable pageable);

    @Query("select s from Sucursal s join s.empresa e where e.idEmpresa = :empresaId " +
            "and s.activo = true and e.activo = true " +
            "and (:termino is null or lower(s.codigo) like :termino or lower(s.nombre) like :termino)" )
    Page<Sucursal> buscarActivasPorEmpresa(@Param("empresaId") Long empresaId,
                                          @Param("termino") String termino,
                                          Pageable pageable);
}
