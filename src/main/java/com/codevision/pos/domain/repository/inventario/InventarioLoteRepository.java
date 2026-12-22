package com.codevision.pos.domain.repository.inventario;

import com.codevision.pos.domain.entity.inventario.InventarioLote;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * Repositorio JPA para la entidad {{ @link InventarioLote }}.
 */
@Repository
public interface InventarioLoteRepository extends JpaRepository<InventarioLote, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from InventarioLote l where l.producto.idProducto = :productoId " +
            "and l.bodega.idBodega = :bodegaId and l.cantidadDisponible > 0 " +
            "and l.fechaVencimiento is not null and l.fechaVencimiento >= :hoy " +
            "order by l.fechaVencimiento asc, l.creadoEn asc")
    List<InventarioLote> findAvailableFefoForUpdate(@Param("productoId") Long productoId,
                                                    @Param("bodegaId") Long bodegaId,
                                                    @Param("hoy") LocalDate hoy);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from InventarioLote l where l.producto.idProducto = :productoId " +
            "and l.bodega.idBodega = :bodegaId and l.cantidadReservada > 0 " +
            "order by case when l.fechaVencimiento is null then 1 else 0 end asc, " +
            "l.fechaVencimiento asc, l.creadoEn asc")
    List<InventarioLote> findReservedFefoForUpdate(@Param("productoId") Long productoId,
                                                   @Param("bodegaId") Long bodegaId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from InventarioLote l where l.producto.idProducto = :productoId " +
            "and l.bodega.idBodega = :bodegaId and l.cantidadReservada > 0 " +
            "order by case when l.fechaVencimiento is null then 0 else 1 end asc, " +
            "l.fechaVencimiento desc, l.creadoEn desc")
    List<InventarioLote> findReservedForReleaseForUpdate(@Param("productoId") Long productoId,
                                                         @Param("bodegaId") Long bodegaId);

    @Query(value = """
            select l from InventarioLote l
            join fetch l.producto p
            where l.bodega.idBodega = :bodegaId
              and (:productoId is null or p.idProducto = :productoId)
              and (:soloDisponibles = false or l.cantidadDisponible > 0 or l.cantidadReservada > 0)
              and (:fechaLimite is null or (l.fechaVencimiento is not null and l.fechaVencimiento <= :fechaLimite))
            order by case when l.fechaVencimiento is null then 1 else 0 end asc,
                     l.fechaVencimiento asc,
                     l.creadoEn asc
            """,
           countQuery = """
            select count(l) from InventarioLote l
            join l.producto p
            where l.bodega.idBodega = :bodegaId
              and (:productoId is null or p.idProducto = :productoId)
              and (:soloDisponibles = false or l.cantidadDisponible > 0 or l.cantidadReservada > 0)
              and (:fechaLimite is null or (l.fechaVencimiento is not null and l.fechaVencimiento <= :fechaLimite))
            """)
    Page<InventarioLote> buscarPorBodega(@Param("bodegaId") Long bodegaId,
                                         @Param("productoId") Long productoId,
                                         @Param("soloDisponibles") boolean soloDisponibles,
                                         @Param("fechaLimite") LocalDate fechaLimite,
                                         Pageable pageable);

    @Query("""
            select count(l)
            from InventarioLote l
            where l.bodega.sucursal.empresa.idEmpresa = :empresaId
              and l.bodega.activo = true
              and (l.cantidadDisponible > 0 or l.cantidadReservada > 0)
              and l.fechaVencimiento is not null
              and l.fechaVencimiento <= :fechaLimite
            """)
    long contarPorVencerPorEmpresa(@Param("empresaId") Long empresaId,
                                   @Param("fechaLimite") LocalDate fechaLimite);
}
