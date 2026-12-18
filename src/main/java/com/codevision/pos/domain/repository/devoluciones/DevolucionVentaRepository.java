package com.codevision.pos.domain.repository.devoluciones;

import com.codevision.pos.domain.entity.devoluciones.DevolucionVenta;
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
 * Repositorio JPA para la entidad {{ @link DevolucionVenta }}.
 */
@Repository
public interface DevolucionVentaRepository extends JpaRepository<DevolucionVenta, Long> {
    Optional<DevolucionVenta> findByIdDevolucionVentaAndFacturaVenta_Bodega_Sucursal_Empresa_IdEmpresa(Long id, Long empresaId);
    Page<DevolucionVenta> findAllByFacturaVenta_Bodega_Sucursal_Empresa_IdEmpresaOrderByFechaDevolucionDescIdDevolucionVentaDesc(Long empresaId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DevolucionVenta d join fetch d.facturaVenta f join fetch f.bodega b join fetch b.sucursal s join fetch s.empresa where d.idDevolucionVenta = :id")
    Optional<DevolucionVenta> findByIdForUpdate(@Param("id") Long id);
}
