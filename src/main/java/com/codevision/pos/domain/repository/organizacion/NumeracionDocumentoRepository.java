package com.codevision.pos.domain.repository.organizacion;

import com.codevision.pos.domain.entity.organizacion.NumeracionDocumento;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NumeracionDocumentoRepository extends JpaRepository<NumeracionDocumento, Long> {

    List<NumeracionDocumento> findAllBySucursal_IdSucursalAndActivoTrue(Long idSucursal);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from NumeracionDocumento n where n.sucursal.idSucursal = :sucursalId and n.tipoDocumento = :tipoDocumento and n.activo = true order by n.idNumeracion asc")
    Optional<NumeracionDocumento> findFirstActiveForUpdate(@Param("sucursalId") Long sucursalId,
                                                         @Param("tipoDocumento") String tipoDocumento);

    boolean existsBySucursal_IdSucursalAndTipoDocumentoAndPrefijo(Long sucursalId, String tipoDocumento, String prefijo);

    boolean existsBySucursal_IdSucursalAndTipoDocumentoAndPrefijoAndIdNumeracionNot(
            Long sucursalId, String tipoDocumento, String prefijo, Long idNumeracion);

    Optional<NumeracionDocumento> findFirstBySucursal_IdSucursalAndTipoDocumentoAndActivoTrue(
            Long sucursalId, String tipoDocumento);

    Optional<NumeracionDocumento> findFirstBySucursal_IdSucursalAndTipoDocumentoAndActivoTrueAndIdNumeracionNot(
            Long sucursalId, String tipoDocumento, Long idNumeracion);

    @Query("select n from NumeracionDocumento n join fetch n.sucursal s join fetch s.empresa where n.idNumeracion = :id and s.empresa.idEmpresa = :empresaId")
    Optional<NumeracionDocumento> findByIdAndEmpresa(@Param("id") Long id, @Param("empresaId") Long empresaId);

    @EntityGraph(attributePaths = {"sucursal", "sucursal.empresa"})
    @Query("""
            select n from NumeracionDocumento n
            join n.sucursal s
            where s.empresa.idEmpresa = :empresaId
              and (:sucursalId is null or s.idSucursal = :sucursalId)
              and (:tipoDocumento is null or n.tipoDocumento = :tipoDocumento)
              and (:activo is null or n.activo = :activo)
              and (:q is null
                   or lower(n.prefijo) like lower(concat('%', :q, '%'))
                   or lower(n.tipoDocumento) like lower(concat('%', :q, '%'))
                   or lower(coalesce(n.resolucion, '')) like lower(concat('%', :q, '%'))
                   or lower(s.nombre) like lower(concat('%', :q, '%')))
            order by s.nombre asc, n.tipoDocumento asc, n.activo desc, n.idNumeracion desc
            """)
    Page<NumeracionDocumento> buscarPorEmpresa(@Param("empresaId") Long empresaId,
                                               @Param("sucursalId") Long sucursalId,
                                               @Param("tipoDocumento") String tipoDocumento,
                                               @Param("activo") Boolean activo,
                                               @Param("q") String q,
                                               Pageable pageable);
}
