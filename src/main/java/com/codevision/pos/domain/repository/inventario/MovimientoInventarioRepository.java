package com.codevision.pos.domain.repository.inventario;

import com.codevision.pos.domain.entity.inventario.MovimientoInventario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link MovimientoInventario }}.
 */
@Repository
public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Long> {
    @Query(value = """
            select m from MovimientoInventario m
            join fetch m.tipoMovimiento
            join fetch m.inventario inv
            left join fetch m.lote
            where inv.producto.idProducto = :productoId
              and inv.bodega.idBodega = :bodegaId
            order by m.fechaMovimiento desc, m.idMovimiento desc
            """,
           countQuery = """
            select count(m) from MovimientoInventario m
            where m.inventario.producto.idProducto = :productoId
              and m.inventario.bodega.idBodega = :bodegaId
            """)
    Page<MovimientoInventario> findAllByInventario_Producto_IdProductoAndInventario_Bodega_IdBodegaOrderByFechaMovimientoDesc(
            @Param("productoId") Long productoId,
            @Param("bodegaId") Long bodegaId,
            Pageable pageable);

    @Query("""
            select m from MovimientoInventario m
            join fetch m.tipoMovimiento tm
            join fetch m.inventario inv
            join fetch inv.producto
            left join fetch m.lote
            where m.documentoTipo = :documentoTipo
              and m.documentoId = :documentoId
              and tm.codigo = :codigoTipo
            order by m.idMovimiento asc
            """)
    java.util.List<MovimientoInventario> findByDocumentoYTipo(@Param("documentoTipo") String documentoTipo,
                                                              @Param("documentoId") Long documentoId,
                                                              @Param("codigoTipo") String codigoTipo);
}
