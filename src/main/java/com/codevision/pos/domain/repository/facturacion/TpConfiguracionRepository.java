package com.codevision.pos.domain.repository.facturacion;

import com.codevision.pos.domain.entity.facturacion.TpConfiguracion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TpConfiguracionRepository extends JpaRepository<TpConfiguracion, Long> {

    List<TpConfiguracion> findAllByActivoTrue();

    Optional<TpConfiguracion> findByDescripcionParametro(String descripcionParametro);

    Optional<TpConfiguracion> findByDescripcionParametroAndActivoTrue(String descripcionParametro);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from TpConfiguracion c where c.descripcionParametro = :param and c.activo = true")
    Optional<TpConfiguracion> findByDescripcionParametroForUpdate(@Param("param") String descripcionParametro);
}
