package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.gastos.CategoriaGasto;
import com.codevision.pos.domain.repository.gastos.CategoriaGastoRepository;
import com.codevision.pos.domain.service.dto.gastos.CategoriaGastoRequest;
import com.codevision.pos.domain.service.dto.gastos.CategoriaGastoResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional
public class CategoriaGastoService {

    private final CategoriaGastoRepository categorias;

    public CategoriaGastoService(CategoriaGastoRepository categorias) {
        this.categorias = categorias;
    }

    @Transactional(readOnly = true)
    public List<CategoriaGastoResponse> listar(Boolean soloActivas) {
        List<CategoriaGasto> items = Boolean.TRUE.equals(soloActivas)
                ? categorias.findAllByActivoTrueOrderByNombreAsc()
                : categorias.findAllByOrderByNombreAsc();
        return items.stream().map(this::respuesta).toList();
    }

    public CategoriaGastoResponse crear(CategoriaGastoRequest request) {
        if (request == null) throw new IllegalArgumentException("La categoría de gasto es obligatoria");
        String codigo = normalizarCodigo(request.codigo());
        String nombre = textoObligatorio(request.nombre(), "nombre", 120);
        String descripcion = textoOpcional(request.descripcion(), "descripción", 250);

        if (categorias.existsByCodigoIgnoreCase(codigo)) {
            throw new IllegalArgumentException("Ya existe una categoría de gasto con el código " + codigo);
        }
        if (categorias.existsByNombreIgnoreCase(nombre)) {
            throw new IllegalArgumentException("Ya existe una categoría de gasto con el nombre " + nombre);
        }

        CategoriaGasto entity = new CategoriaGasto();
        entity.setCodigo(codigo);
        entity.setNombre(nombre);
        entity.setDescripcion(descripcion);
        entity.setActivo(request.activo() == null ? Boolean.TRUE : request.activo());
        entity.setCreadoEn(LocalDateTime.now());
        return respuesta(categorias.save(entity));
    }

    public CategoriaGastoResponse actualizar(Long id, CategoriaGastoRequest request) {
        if (request == null) throw new IllegalArgumentException("La categoría de gasto es obligatoria");
        CategoriaGasto entity = categorias.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No existe la categoría de gasto " + id));
        String codigo = normalizarCodigo(request.codigo());
        String nombre = textoObligatorio(request.nombre(), "nombre", 120);
        String descripcion = textoOpcional(request.descripcion(), "descripción", 250);

        if (categorias.existsByCodigoIgnoreCaseAndIdCategoriaGastoNot(codigo, id)) {
            throw new IllegalArgumentException("Ya existe otra categoría de gasto con el código " + codigo);
        }
        if (categorias.existsByNombreIgnoreCaseAndIdCategoriaGastoNot(nombre, id)) {
            throw new IllegalArgumentException("Ya existe otra categoría de gasto con el nombre " + nombre);
        }

        entity.setCodigo(codigo);
        entity.setNombre(nombre);
        entity.setDescripcion(descripcion);
        if (request.activo() != null) {
            entity.setActivo(request.activo());
        }
        return respuesta(categorias.save(entity));
    }

    private String normalizarCodigo(String valor) {
        String limpio = textoObligatorio(valor, "código", 30).toUpperCase().replaceAll("\\s+", "_");
        if (!limpio.matches("^[A-Z0-9_-]{2,30}$")) {
            throw new IllegalArgumentException("El código debe tener entre 2 y 30 caracteres alfanuméricos");
        }
        return limpio;
    }

    private String textoObligatorio(String valor, String campo, int max) {
        if (valor == null || valor.isBlank()) throw new IllegalArgumentException("El campo " + campo + " es obligatorio");
        String limpio = valor.trim();
        if (limpio.length() > max) throw new IllegalArgumentException("El campo " + campo + " supera " + max + " caracteres");
        return limpio;
    }

    private String textoOpcional(String valor, String campo, int max) {
        if (valor == null || valor.isBlank()) return null;
        String limpio = valor.trim();
        if (limpio.length() > max) throw new IllegalArgumentException("El campo " + campo + " supera " + max + " caracteres");
        return limpio;
    }

    private CategoriaGastoResponse respuesta(CategoriaGasto c) {
        return new CategoriaGastoResponse(
                c.getIdCategoriaGasto(),
                c.getCodigo(),
                c.getNombre(),
                c.getDescripcion(),
                c.getActivo(),
                c.getCreadoEn()
        );
    }
}
