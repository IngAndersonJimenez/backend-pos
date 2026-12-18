package com.codevision.pos.domain.repository.caja;

import com.codevision.pos.domain.entity.caja.CajaMovimiento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link CajaMovimiento }}.
 */
@Repository
public interface CajaMovimientoRepository extends JpaRepository<CajaMovimiento, Long> {
    org.springframework.data.domain.Page<CajaMovimiento> findAllByCajaSesion_IdCajaSesionOrderByFechaMovimientoDesc(
            Long sesionId, org.springframework.data.domain.Pageable pageable);

    @Query("select coalesce(sum(case when m.naturaleza = 'ENTRADA' then m.valor else -m.valor end), 0) " +
            "from CajaMovimiento m where m.cajaSesion.idCajaSesion = :sesionId and m.tipo not in ('APERTURA', 'CIERRE')")
    java.math.BigDecimal calcularNetoSesion(@Param("sesionId") Long sesionId);
}
