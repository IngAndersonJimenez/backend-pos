package com.codevision.pos.domain.repository.gastos;

import com.codevision.pos.domain.entity.gastos.CategoriaGasto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CategoriaGastoRepository extends JpaRepository<CategoriaGasto, Long> {
    boolean existsByCodigoIgnoreCase(String codigo);
    boolean existsByCodigoIgnoreCaseAndIdCategoriaGastoNot(String codigo, Long id);
    boolean existsByNombreIgnoreCase(String nombre);
    boolean existsByNombreIgnoreCaseAndIdCategoriaGastoNot(String nombre, Long id);
    List<CategoriaGasto> findAllByOrderByNombreAsc();
    List<CategoriaGasto> findAllByActivoTrueOrderByNombreAsc();
}
