package com.codevision.pos.domain.repository.compras;

import com.codevision.pos.domain.entity.compras.FacturaCompra;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Repositorio JPA para la entidad {{ @link FacturaCompra }}.
 */
@Repository
public interface FacturaCompraRepository extends JpaRepository<FacturaCompra, Long> {
    boolean existsByProveedor_IdProveedorAndNumeroFactura(Long proveedorId, String numeroFactura);
    boolean existsByProveedor_IdProveedorAndNumeroFacturaAndIdFacturaCompraNot(Long proveedorId, String numeroFactura, Long idFacturaCompra);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from FacturaCompra f where f.idFacturaCompra = :id")
    Optional<FacturaCompra> findByIdForUpdate(@Param("id") Long id);

    @Query(value = """
            select f from FacturaCompra f
            join fetch f.proveedor pr
            join fetch f.sucursal s
            where f.empresa.idEmpresa = :empresaId
              and (:sucursalId is null or s.idSucursal = :sucursalId)
              and (:proveedorId is null or pr.idProveedor = :proveedorId)
              and (:estado is null or f.estado = :estado)
              and (:desde is null or f.fechaEmision >= :desde)
              and (:hasta is null or f.fechaEmision <= :hasta)
              and (:q is null
                   or lower(f.numeroFactura) like lower(concat('%', :q, '%'))
                   or lower(pr.razonSocial) like lower(concat('%', :q, '%'))
                   or lower(coalesce(pr.numeroDocumento, '')) like lower(concat('%', :q, '%')))
            order by f.fechaRegistro desc, f.idFacturaCompra desc
            """,
           countQuery = """
            select count(f) from FacturaCompra f
            join f.proveedor pr
            join f.sucursal s
            where f.empresa.idEmpresa = :empresaId
              and (:sucursalId is null or s.idSucursal = :sucursalId)
              and (:proveedorId is null or pr.idProveedor = :proveedorId)
              and (:estado is null or f.estado = :estado)
              and (:desde is null or f.fechaEmision >= :desde)
              and (:hasta is null or f.fechaEmision <= :hasta)
              and (:q is null
                   or lower(f.numeroFactura) like lower(concat('%', :q, '%'))
                   or lower(pr.razonSocial) like lower(concat('%', :q, '%'))
                   or lower(coalesce(pr.numeroDocumento, '')) like lower(concat('%', :q, '%')))
            """)
    Page<FacturaCompra> buscarPorEmpresa(@Param("empresaId") Long empresaId,
                                         @Param("sucursalId") Long sucursalId,
                                         @Param("proveedorId") Long proveedorId,
                                         @Param("estado") String estado,
                                         @Param("q") String q,
                                         @Param("desde") LocalDate desde,
                                         @Param("hasta") LocalDate hasta,
                                         Pageable pageable);

    interface ResumenComprasProjection {
        java.math.BigDecimal getTotal();
        Long getCantidad();
    }

    @Query("""
            select coalesce(sum(f.total), 0) as total, count(f.idFacturaCompra) as cantidad
            from FacturaCompra f
            where f.empresa.idEmpresa = :empresaId
              and f.estado = 'CONTABILIZADA'
              and f.fechaEmision >= :desde
              and f.fechaEmision <= :hasta
            """)
    ResumenComprasProjection resumirContabilizadasEnRango(@Param("empresaId") Long empresaId,
                                                          @Param("desde") LocalDate desde,
                                                          @Param("hasta") LocalDate hasta);
}
