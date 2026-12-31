package com.codevision.pos.domain.repository.compras;

import com.codevision.pos.domain.entity.compras.OrdenCompra;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OrdenCompraRepository extends JpaRepository<OrdenCompra, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select oc from OrdenCompra oc
            where oc.idOrdenCompra = :id
            """)
    Optional<OrdenCompra> findByIdForUpdate(@Param("id") Long id);

    @Query(value = """
            select oc from OrdenCompra oc
            join fetch oc.bodega b
            join fetch oc.sucursal s
            join fetch oc.proveedor p
            where oc.empresa.idEmpresa = :empresaId
              and (:bodegaId is null or b.idBodega = :bodegaId)
              and (:proveedorId is null or p.idProveedor = :proveedorId)
              and (:estado is null or oc.estado = :estado)
              and (:q is null
                   or lower(oc.numeroOrden) like lower(concat('%', :q, '%'))
                   or lower(p.razonSocial) like lower(concat('%', :q, '%')))
            order by oc.creadoEn desc, oc.idOrdenCompra desc
            """,
           countQuery = """
            select count(oc) from OrdenCompra oc
            join oc.bodega b
            join oc.proveedor p
            where oc.empresa.idEmpresa = :empresaId
              and (:bodegaId is null or b.idBodega = :bodegaId)
              and (:proveedorId is null or p.idProveedor = :proveedorId)
              and (:estado is null or oc.estado = :estado)
              and (:q is null
                   or lower(oc.numeroOrden) like lower(concat('%', :q, '%'))
                   or lower(p.razonSocial) like lower(concat('%', :q, '%')))
            """)
    Page<OrdenCompra> buscar(@Param("empresaId") Long empresaId,
                             @Param("bodegaId") Long bodegaId,
                             @Param("proveedorId") Long proveedorId,
                             @Param("estado") String estado,
                             @Param("q") String q,
                             Pageable pageable);
}
