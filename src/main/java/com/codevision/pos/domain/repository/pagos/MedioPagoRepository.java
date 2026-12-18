package com.codevision.pos.domain.repository.pagos;

import com.codevision.pos.domain.entity.pagos.MedioPago;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link MedioPago }}.
 */
@Repository
public interface MedioPagoRepository extends JpaRepository<MedioPago, Long> {
    java.util.Optional<MedioPago> findByCodigoAndActivoTrue(String codigo);
    boolean existsByCodigoIgnoreCase(String codigo);
    boolean existsByCodigoIgnoreCaseAndIdMedioPagoNot(String codigo, Long idMedioPago);
    Page<MedioPago> findAllByActivoTrue(Pageable pageable);

    @Query("""
            select m from MedioPago m
            where (:activo is null or m.activo = :activo)
              and (:q is null or lower(m.codigo) like lower(concat('%', :q, '%'))
                   or lower(m.descripcion) like lower(concat('%', :q, '%')))
            """)
    Page<MedioPago> buscarFiltrado(@Param("q") String q,
                                   @Param("activo") Boolean activo,
                                   Pageable pageable);
}
