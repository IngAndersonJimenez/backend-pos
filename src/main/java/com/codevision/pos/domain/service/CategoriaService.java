package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Categoria;
import com.codevision.pos.domain.repository.catalogo.CategoriaRepository;
import com.codevision.pos.domain.service.dto.catalogo.CategoriaRequest;
import com.codevision.pos.domain.service.dto.catalogo.CategoriaResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

@Service
@Transactional
public class CategoriaService {
    private final CategoriaRepository categorias;

    public CategoriaService(CategoriaRepository categorias) { this.categorias = categorias; }

    public CategoriaResponse crear(CategoriaRequest request) {
        validar(request);
        Categoria categoria = new Categoria();
        aplicar(categoria, request, null);
        return respuesta(categorias.save(categoria));
    }

    public CategoriaResponse actualizar(Long id, CategoriaRequest request) {
        validar(request);
        Categoria categoria = obtener(id);
        aplicar(categoria, request, id);
        return respuesta(categoria);
    }

    @Transactional(readOnly = true)
    public CategoriaResponse consultar(Long id) { return respuesta(obtener(id)); }

    @Transactional(readOnly = true)
    public Page<CategoriaResponse> listar(Pageable pageable) { return listar(null, pageable); }

    @Transactional(readOnly = true)
    public Page<CategoriaResponse> listar(String q, Pageable pageable) {
        if (q == null || q.isBlank()) {
            return categorias.findAll(pageable).map(this::respuesta);
        }
        return categorias.findByDescripcionContainingIgnoreCase(q.trim(), pageable).map(this::respuesta);
    }

    public CategoriaResponse cambiarEstado(Long id, boolean activo) {
        Categoria categoria = obtener(id);
        categoria.setActivo(activo);
        return respuesta(categoria);
    }

    Categoria exigir(Long id) { return obtener(id); }

    private void aplicar(Categoria categoria, CategoriaRequest request, Long idActual) {
        Categoria padre = request.categoriaPadreId() == null ? null : obtener(request.categoriaPadreId());
        if (idActual != null) {
            for (Categoria ancestro = padre; ancestro != null; ancestro = ancestro.getCategoriaPadre()) {
                if (idActual.equals(ancestro.getIdCategoria())) throw new IllegalArgumentException("La categoría no puede ser descendiente de sí misma");
            }
        }
        boolean duplicada = padre == null
                ? (idActual == null ? categorias.existsByCategoriaPadreIsNullAndDescripcion(request.descripcion().trim())
                    : categorias.existsByCategoriaPadreIsNullAndDescripcionAndIdCategoriaNot(request.descripcion().trim(), idActual))
                : (idActual == null ? categorias.existsByCategoriaPadre_IdCategoriaAndDescripcion(padre.getIdCategoria(), request.descripcion().trim())
                    : categorias.existsByCategoriaPadre_IdCategoriaAndDescripcionAndIdCategoriaNot(padre.getIdCategoria(), request.descripcion().trim(), idActual));
        if (duplicada) throw new IllegalArgumentException("Ya existe una categoría con esa descripción bajo el mismo padre");
        categoria.setCategoriaPadre(padre);
        categoria.setDescripcion(request.descripcion().trim());
        categoria.setActivo(request.activo() == null ? (idActual == null || Boolean.TRUE.equals(categoria.getActivo())) : request.activo());
    }

    private void validar(CategoriaRequest request) {
        if (request == null || request.descripcion() == null || request.descripcion().isBlank() || request.descripcion().trim().length() > 120)
            throw new IllegalArgumentException("La descripción es obligatoria (máximo 120 caracteres)");
    }

    private Categoria obtener(Long id) { return categorias.findById(id).orElseThrow(() -> new NoSuchElementException("No existe categoría " + id)); }
    private CategoriaResponse respuesta(Categoria c) { return new CategoriaResponse(c.getIdCategoria(), c.getCategoriaPadre() == null ? null : c.getCategoriaPadre().getIdCategoria(), c.getDescripcion(), Boolean.TRUE.equals(c.getActivo())); }
}
