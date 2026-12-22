package com.codevision.pos.domain.repository.gastos;

import com.codevision.pos.domain.entity.gastos.Gasto;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface GastoRepository extends JpaRepository<Gasto, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from Gasto g where g.idGasto = :id")
    Optional<Gasto> findByIdForUpdate(@Param("id") Long id);

    @Query(value = """
            select g from Gasto g
            join fetch g.categoriaGasto c
            join fetch g.sucursal s
            join fetch g.medioPago m
            left join fetch g.proveedor p
            left join fetch g.cajaSesion cs
            left join fetch g.usuario u
            where g.empresa.idEmpresa = :empresaId
              and (:sucursalId is null or s.idSucursal = :sucursalId)
              and (:categoriaId is null or c.idCategoriaGasto = :categoriaId)
              and (:medioPagoId is null or m.idMedioPago = :medioPagoId)
              and (:estado is null or g.estado = :estado)
              and (:desde is null or g.fechaGasto >= :desde)
              and (:hasta is null or g.fechaGasto <= :hasta)
              and (:q is null
                   or lower(g.concepto) like lower(concat('%', :q, '%'))
                   or lower(coalesce(g.beneficiario, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(g.numeroSoporte, '')) like lower(concat('%', :q, '%'))
                   or lower(c.nombre) like lower(concat('%', :q, '%')))
            order by g.fechaGasto desc, g.idGasto desc
            """,
           countQuery = """
            select count(g) from Gasto g
            join g.categoriaGasto c
            join g.sucursal s
            join g.medioPago m
            where g.empresa.idEmpresa = :empresaId
              and (:sucursalId is null or s.idSucursal = :sucursalId)
              and (:categoriaId is null or c.idCategoriaGasto = :categoriaId)
              and (:medioPagoId is null or m.idMedioPago = :medioPagoId)
              and (:estado is null or g.estado = :estado)
              and (:desde is null or g.fechaGasto >= :desde)
              and (:hasta is null or g.fechaGasto <= :hasta)
              and (:q is null
                   or lower(g.concepto) like lower(concat('%', :q, '%'))
                   or lower(coalesce(g.beneficiario, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(g.numeroSoporte, '')) like lower(concat('%', :q, '%'))
                   or lower(c.nombre) like lower(concat('%', :q, '%')))
            """)
    Page<Gasto> buscarPorEmpresa(@Param("empresaId") Long empresaId,
                                 @Param("sucursalId") Long sucursalId,
                                 @Param("categoriaId") Long categoriaId,
                                 @Param("medioPagoId") Long medioPagoId,
                                 @Param("estado") String estado,
                                 @Param("q") String q,
                                 @Param("desde") LocalDate desde,
                                 @Param("hasta") LocalDate hasta,
                                 Pageable pageable);

    interface ResumenGastosProjection {
        BigDecimal getTotal();
        Long getCantidad();
    }

    @Query("""
            select coalesce(sum(g.monto), 0) as total, count(g.idGasto) as cantidad
            from Gasto g
            where g.empresa.idEmpresa = :empresaId
              and g.estado = 'REGISTRADO'
              and (:sucursalId is null or g.sucursal.idSucursal = :sucursalId)
              and (:categoriaId is null or g.categoriaGasto.idCategoriaGasto = :categoriaId)
              and (:medioPagoId is null or g.medioPago.idMedioPago = :medioPagoId)
              and (:desde is null or g.fechaGasto >= :desde)
              and (:hasta is null or g.fechaGasto <= :hasta)
              and (:q is null
                   or lower(g.concepto) like lower(concat('%', :q, '%'))
                   or lower(coalesce(g.beneficiario, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(g.numeroSoporte, '')) like lower(concat('%', :q, '%'))
                   or lower(g.categoriaGasto.nombre) like lower(concat('%', :q, '%')))
            """)
    ResumenGastosProjection resumirRegistrados(@Param("empresaId") Long empresaId,
                                               @Param("sucursalId") Long sucursalId,
                                               @Param("categoriaId") Long categoriaId,
                                               @Param("medioPagoId") Long medioPagoId,
                                               @Param("q") String q,
                                               @Param("desde") LocalDate desde,
                                               @Param("hasta") LocalDate hasta);

    @Query("""
            select coalesce(sum(g.monto), 0) as total, count(g.idGasto) as cantidad
            from Gasto g
            where g.empresa.idEmpresa = :empresaId
              and g.estado = 'REGISTRADO'
              and g.fechaGasto >= :desde
              and g.fechaGasto <= :hasta
            """)
    ResumenGastosProjection resumirRegistradosEnRango(@Param("empresaId") Long empresaId,
                                                      @Param("desde") LocalDate desde,
                                                      @Param("hasta") LocalDate hasta);

    interface GastoPorCategoriaProjection {
        Long getCategoriaId();
        String getCategoriaNombre();
        Long getCantidad();
        BigDecimal getTotal();
    }

    @Query("""
            select g.categoriaGasto.idCategoriaGasto as categoriaId,
                   g.categoriaGasto.nombre as categoriaNombre,
                   count(g.idGasto) as cantidad,
                   coalesce(sum(g.monto), 0) as total
            from Gasto g
            where g.empresa.idEmpresa = :empresaId
              and g.estado = 'REGISTRADO'
              and (:sucursalId is null or g.sucursal.idSucursal = :sucursalId)
              and (:categoriaId is null or g.categoriaGasto.idCategoriaGasto = :categoriaId)
              and (:medioPagoId is null or g.medioPago.idMedioPago = :medioPagoId)
              and (:desde is null or g.fechaGasto >= :desde)
              and (:hasta is null or g.fechaGasto <= :hasta)
              and (:q is null
                   or lower(g.concepto) like lower(concat('%', :q, '%'))
                   or lower(coalesce(g.beneficiario, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(g.numeroSoporte, '')) like lower(concat('%', :q, '%'))
                   or lower(g.categoriaGasto.nombre) like lower(concat('%', :q, '%')))
            group by g.categoriaGasto.idCategoriaGasto, g.categoriaGasto.nombre
            order by coalesce(sum(g.monto), 0) desc, g.categoriaGasto.nombre asc
            """)
    List<GastoPorCategoriaProjection> agruparPorCategoria(@Param("empresaId") Long empresaId,
                                                          @Param("sucursalId") Long sucursalId,
                                                          @Param("categoriaId") Long categoriaId,
                                                          @Param("medioPagoId") Long medioPagoId,
                                                          @Param("q") String q,
                                                          @Param("desde") LocalDate desde,
                                                          @Param("hasta") LocalDate hasta);
}
