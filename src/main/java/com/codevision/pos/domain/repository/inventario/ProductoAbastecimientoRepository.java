package com.codevision.pos.domain.repository.inventario;

import com.codevision.pos.domain.entity.inventario.ProductoAbastecimiento;
import com.codevision.pos.domain.entity.inventario.ProductoAbastecimientoId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositorio JPA para la entidad {{ @link ProductoAbastecimiento }}.
 */
@Repository
public interface ProductoAbastecimientoRepository extends JpaRepository<ProductoAbastecimiento, ProductoAbastecimientoId> {
    List<ProductoAbastecimiento> findAllByIdBodega(Long idBodega);
}
