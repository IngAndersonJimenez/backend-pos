package com.codevision.pos.domain.repository.inventario;

import com.codevision.pos.domain.entity.inventario.EnsambleCompuesto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EnsambleCompuestoRepository extends JpaRepository<EnsambleCompuesto, Long> {
    Page<EnsambleCompuesto> findAllByProductoCompuesto_IdProductoAndBodega_IdBodegaOrderByFechaOperacionDesc(
            Long productoId, Long bodegaId, Pageable pageable);
}
