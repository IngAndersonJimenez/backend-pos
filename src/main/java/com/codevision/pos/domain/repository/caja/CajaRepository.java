package com.codevision.pos.domain.repository.caja;

import com.codevision.pos.domain.entity.caja.Caja;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

/**
 * Repositorio JPA para la entidad {{ @link Caja }}.
 */
@Repository
public interface CajaRepository extends JpaRepository<Caja, Long> {
    long countBySucursal_Empresa_IdEmpresa(Long empresaId);
    boolean existsBySucursal_IdSucursalAndCodigo(Long sucursalId, String codigo);
    boolean existsBySucursal_IdSucursalAndCodigoAndIdCajaNot(Long sucursalId, String codigo, Long idCaja);

    @Query("select c from Caja c join fetch c.sucursal where c.idCaja = :id")
    java.util.Optional<Caja> findWithSucursalById(@Param("id") Long id);

    @Query("select c from Caja c join fetch c.sucursal s where c.idCaja = :id " +
            "and s.empresa.idEmpresa = :empresaId")
    java.util.Optional<Caja> findWithSucursalByIdAndEmpresa(@Param("id") Long id,
                                                            @Param("empresaId") Long empresaId);

    @Query("select c from Caja c join c.sucursal s where s.empresa.idEmpresa = :empresaId " +
            "and (:termino is null or lower(c.codigo) like :termino " +
            "or lower(c.descripcion) like :termino or lower(s.nombre) like :termino)" )
    Page<Caja> buscarPorEmpresa(@Param("empresaId") Long empresaId,
                                @Param("termino") String termino,
                                Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Caja c join fetch c.sucursal where c.idCaja = :id")
    java.util.Optional<Caja> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Caja c join fetch c.sucursal s where c.idCaja = :id " +
            "and s.empresa.idEmpresa = :empresaId")
    java.util.Optional<Caja> findByIdAndEmpresaForUpdate(@Param("id") Long id,
                                                         @Param("empresaId") Long empresaId);
}
