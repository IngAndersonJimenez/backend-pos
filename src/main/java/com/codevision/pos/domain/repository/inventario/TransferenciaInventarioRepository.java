package com.codevision.pos.domain.repository.inventario;

import com.codevision.pos.domain.entity.inventario.TransferenciaInventario;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositorio JPA para la entidad {{ @link TransferenciaInventario }}.
 */
@Repository
public interface TransferenciaInventarioRepository extends JpaRepository<TransferenciaInventario, Long> {
    Optional<TransferenciaInventario> findByIdTransferenciaAndBodegaOrigen_Sucursal_Empresa_IdEmpresa(Long id, Long empresaId);

    @EntityGraph(attributePaths = {"bodegaOrigen", "bodegaDestino", "bodegaOrigen.sucursal", "bodegaDestino.sucursal"})
    Page<TransferenciaInventario> findAllByBodegaOrigen_Sucursal_Empresa_IdEmpresaOrderByFechaSolicitudDescIdTransferenciaDesc(
            Long empresaId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select t from TransferenciaInventario t
            join fetch t.bodegaOrigen bo
            join fetch bo.sucursal so
            join fetch so.empresa
            join fetch t.bodegaDestino bd
            join fetch bd.sucursal sd
            join fetch sd.empresa
            where t.idTransferencia = :id
            """)
    Optional<TransferenciaInventario> findByIdForUpdate(@Param("id") Long id);
}
