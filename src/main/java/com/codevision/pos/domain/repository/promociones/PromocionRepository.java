package com.codevision.pos.domain.repository.promociones;

import com.codevision.pos.domain.entity.promociones.Promocion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repositorio JPA para la entidad {{ @link Promocion }}.
 */
@Repository
public interface PromocionRepository extends JpaRepository<Promocion, Long> {
    Page<Promocion> findAllByEmpresa_IdEmpresa(Long empresaId, Pageable pageable);

    @Query("""
            select p from Promocion p
            where p.empresa.idEmpresa = :empresaId
              and (:estado is null or p.estado = :estado)
              and (:q is null
                   or lower(p.nombre) like lower(concat('%', :q, '%'))
                   or lower(coalesce(p.descripcion, '')) like lower(concat('%', :q, '%')))
            order by
              case p.estado when 'ACTIVA' then 0 when 'BORRADOR' then 1 when 'FINALIZADA' then 2 else 3 end asc,
              p.fechaInicio desc,
              p.idPromocion desc
            """)
    Page<Promocion> buscarPorEmpresa(@Param("empresaId") Long empresaId,
                                     @Param("estado") String estado,
                                     @Param("q") String q,
                                     Pageable pageable);

    @Query("""
            select p from Promocion p
            join PromocionProducto pp on pp.idPromocion = p.idPromocion
            where p.empresa.idEmpresa = :empresaId
              and pp.idProducto = :productoId
              and p.estado = 'ACTIVA'
              and p.fechaInicio <= :ahora
              and p.fechaFin >= :ahora
            """)
    List<Promocion> findVigentesParaProducto(@Param("empresaId") Long empresaId,
                                             @Param("productoId") Long productoId,
                                             @Param("ahora") LocalDateTime ahora);
}
