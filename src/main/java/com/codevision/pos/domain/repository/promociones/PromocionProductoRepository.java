package com.codevision.pos.domain.repository.promociones;

import com.codevision.pos.domain.entity.promociones.PromocionProducto;
import com.codevision.pos.domain.entity.promociones.PromocionProductoId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositorio JPA para la entidad {{ @link PromocionProducto }}.
 */
@Repository
public interface PromocionProductoRepository extends JpaRepository<PromocionProducto, PromocionProductoId> {
    List<PromocionProducto> findAllByIdPromocion(Long promocionId);
    void deleteAllByIdPromocion(Long promocionId);
}
