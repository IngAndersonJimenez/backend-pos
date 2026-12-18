package com.codevision.pos.domain.repository.pagos;

import com.codevision.pos.domain.entity.pagos.PagoCompra;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link PagoCompra }}.
 */
@Repository
public interface PagoCompraRepository extends JpaRepository<PagoCompra, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PagoCompra p join fetch p.cuentaPorPagar c join fetch c.facturaCompra join fetch p.medioPago where p.idPagoCompra = :id")
    java.util.Optional<PagoCompra> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"medioPago", "cuentaPorPagar", "cuentaPorPagar.facturaCompra", "usuario"})
    Page<PagoCompra> findAllByCuentaPorPagar_IdCuentaPorPagarOrderByFechaPagoDesc(
            Long cuentaId, Pageable pageable);
}
