package com.codevision.pos.domain.repository.caja;

import com.codevision.pos.domain.entity.caja.CajaSesion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

/**
 * Repositorio JPA para la entidad {{ @link CajaSesion }}.
 */
@Repository
public interface CajaSesionRepository extends JpaRepository<CajaSesion, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from CajaSesion s join fetch s.caja where s.idCajaSesion = :id")
    java.util.Optional<CajaSesion> findByIdForUpdate(@Param("id") Long id);
    boolean existsByCaja_IdCajaAndEstado(Long cajaId, String estado);
    java.util.Optional<CajaSesion> findFirstByCaja_IdCajaAndEstadoOrderByFechaAperturaDesc(Long cajaId, String estado);
    @Query("select s from CajaSesion s join fetch s.caja c join fetch c.sucursal where s.usuarioApertura.idUsuario = :usuarioId and s.estado = :estado order by s.fechaApertura desc")
    java.util.List<CajaSesion> findAbiertasPorUsuario(@Param("usuarioId") Long usuarioId, @Param("estado") String estado);
    @Query("select s from CajaSesion s join fetch s.caja c join fetch c.sucursal su where su.empresa.idEmpresa = :empresaId and s.estado = :estado order by s.fechaApertura desc")
    java.util.List<CajaSesion> findAbiertasPorEmpresa(@Param("empresaId") Long empresaId, @Param("estado") String estado);
    org.springframework.data.domain.Page<CajaSesion> findAllByCaja_IdCajaOrderByFechaAperturaDesc(Long cajaId, org.springframework.data.domain.Pageable pageable);
}
