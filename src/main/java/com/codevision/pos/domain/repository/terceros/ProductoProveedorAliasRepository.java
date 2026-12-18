package com.codevision.pos.domain.repository.terceros;

import com.codevision.pos.domain.entity.terceros.ProductoProveedorAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductoProveedorAliasRepository extends JpaRepository<ProductoProveedorAlias, Long> {

    @Query("""
            select a
            from ProductoProveedorAlias a
            join fetch a.producto p
            left join fetch a.presentacion pres
            where a.proveedor.idProveedor = :proveedorId
              and a.activo = true
            order by a.vecesUsado desc, a.actualizadoEn desc
            """)
    List<ProductoProveedorAlias> findActivosConProductoPorProveedor(@Param("proveedorId") Long proveedorId);

    Optional<ProductoProveedorAlias> findFirstByProveedor_IdProveedorAndCodigoExternoIgnoreCaseAndActivoTrue(
            Long proveedorId, String codigoExterno);

    Optional<ProductoProveedorAlias> findFirstByProveedor_IdProveedorAndDescripcionNormalizadaAndActivoTrue(
            Long proveedorId, String descripcionNormalizada);

    Optional<ProductoProveedorAlias> findByIdAliasAndProveedor_IdProveedor(Long idAlias, Long proveedorId);
}
