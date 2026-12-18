package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Marca;
import com.codevision.pos.domain.repository.catalogo.MarcaRepository;
import com.codevision.pos.domain.service.dto.catalogo.MarcaRequest;
import com.codevision.pos.domain.service.dto.catalogo.MarcaResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.NoSuchElementException;

@Service
@Transactional
public class MarcaService {
    private final MarcaRepository marcas;
    public MarcaService(MarcaRepository marcas) { this.marcas = marcas; }

    public MarcaResponse crear(MarcaRequest request) { validar(request); Marca marca = new Marca(); aplicar(marca, request, true); validarUnica(request.descripcion().trim(), null); return respuesta(marcas.save(marca)); }
    public MarcaResponse actualizar(Long id, MarcaRequest request) { validar(request); Marca marca = obtener(id); validarUnica(request.descripcion().trim(), id); aplicar(marca, request, false); return respuesta(marca); }
    @Transactional(readOnly = true) public MarcaResponse consultar(Long id) { return respuesta(obtener(id)); }
    @Transactional(readOnly = true) public Page<MarcaResponse> listar(Pageable pageable) { return marcas.findAll(pageable).map(this::respuesta); }
    public MarcaResponse cambiarEstado(Long id, boolean activo) { Marca marca = obtener(id); marca.setActivo(activo); return respuesta(marca); }
    Marca exigir(Long id) { return obtener(id); }

    private void validar(MarcaRequest r) {
        if (r == null || r.descripcion() == null || r.descripcion().isBlank() || r.descripcion().trim().length() > 120) throw new IllegalArgumentException("La descripción es obligatoria (máximo 120 caracteres)");
        if (r.abreviatura() != null && r.abreviatura().length() > 40) throw new IllegalArgumentException("La abreviatura supera 40 caracteres");
    }
    private void validarUnica(String descripcion, Long id) {
        boolean existe = id == null ? marcas.existsByDescripcion(descripcion) : marcas.existsByDescripcionAndIdMarcaNot(descripcion, id);
        if (existe) throw new IllegalArgumentException("Ya existe una marca con esa descripción");
    }
    private void aplicar(Marca m, MarcaRequest r, boolean nueva) { m.setDescripcion(r.descripcion().trim()); m.setAbreviatura(limpiar(r.abreviatura())); m.setActivo(r.activo() == null ? (nueva || Boolean.TRUE.equals(m.getActivo())) : r.activo()); }
    private String limpiar(String s) { return s == null || s.isBlank() ? null : s.trim(); }
    private Marca obtener(Long id) { return marcas.findById(id).orElseThrow(() -> new NoSuchElementException("No existe marca " + id)); }
    private MarcaResponse respuesta(Marca m) { return new MarcaResponse(m.getIdMarca(), m.getDescripcion(), m.getAbreviatura(), Boolean.TRUE.equals(m.getActivo())); }
}
