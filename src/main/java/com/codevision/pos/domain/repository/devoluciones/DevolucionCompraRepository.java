package com.codevision.pos.domain.repository.devoluciones;

import com.codevision.pos.domain.entity.devoluciones.DevolucionCompra;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositorio JPA para la entidad {{ @link DevolucionCompra }}.
 */
@Repository
public interface DevolucionCompraRepository extends JpaRepository<DevolucionCompra, Long> {
    Optional<DevolucionCompra> findByIdDevolucionCompraAndFacturaCompra_Empresa_IdEmpresa(Long id, Long empresaId);
    Page<DevolucionCompra> findAllByFacturaCompra_Empresa_IdEmpresaOrderByFechaDevolucionDescIdDevolucionCompraDesc(Long empresaId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DevolucionCompra d join fetch d.facturaCompra f join fetch f.empresa join fetch f.proveedor where d.idDevolucionCompra = :id")
    Optional<DevolucionCompra> findByIdForUpdate(@Param("id") Long id);
}
