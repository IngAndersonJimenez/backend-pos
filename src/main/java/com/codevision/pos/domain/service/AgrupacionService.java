package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Agrupacion;
import com.codevision.pos.domain.repository.catalogo.AgrupacionRepository;
import com.codevision.pos.domain.service.dto.catalogo.AgrupacionRequest;
import com.codevision.pos.domain.service.dto.catalogo.AgrupacionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

@Service
@Transactional
public class AgrupacionService {
    private final AgrupacionRepository agrupaciones;

    public AgrupacionService(AgrupacionRepository agrupaciones) {
        this.agrupaciones = agrupaciones;
    }

    public AgrupacionResponse crear(AgrupacionRequest request) {
        validar(request);
        String descripcion = request.descripcion().trim();
        validarUnica(descripcion, null);
        Agrupacion agrupacion = new Agrupacion();
        aplicar(agrupacion, request, true);
        return respuesta(agrupaciones.save(agrupacion));
    }

    public AgrupacionResponse actualizar(Long id, AgrupacionRequest request) {
        validar(request);
        Agrupacion agrupacion = obtener(id);
        validarUnica(request.descripcion().trim(), id);
        aplicar(agrupacion, request, false);
        return respuesta(agrupacion);
    }

    @Transactional(readOnly = true)
    public AgrupacionResponse consultar(Long id) {
        return respuesta(obtener(id));
    }

    @Transactional(readOnly = true)
    public Page<AgrupacionResponse> listar(Pageable pageable) {
        return agrupaciones.findAll(pageable).map(this::respuesta);
    }

    public AgrupacionResponse cambiarEstado(Long id, boolean activo) {
        Agrupacion agrupacion = obtener(id);
        agrupacion.setActivo(activo);
        return respuesta(agrupacion);
    }

    private void validar(AgrupacionRequest r) {
        if (r == null || r.descripcion() == null || r.descripcion().isBlank() || r.descripcion().trim().length() > 120) {
            throw new IllegalArgumentException("La descripción es obligatoria (máximo 120 caracteres)");
        }
        if (r.abreviatura() != null && r.abreviatura().length() > 40) {
            throw new IllegalArgumentException("La abreviatura supera 40 caracteres");
        }
    }

    private void validarUnica(String descripcion, Long id) {
        boolean existe = id == null
                ? agrupaciones.existsByDescripcion(descripcion)
                : agrupaciones.existsByDescripcionAndIdAgrupacionNot(descripcion, id);
        if (existe) {
            throw new IllegalArgumentException("Ya existe una agrupación con esa descripción");
        }
    }

    private void aplicar(Agrupacion a, AgrupacionRequest r, boolean nueva) {
        a.setDescripcion(r.descripcion().trim());
        a.setAbreviatura(r.abreviatura() == null || r.abreviatura().isBlank() ? null : r.abreviatura().trim());
        a.setActivo(r.activo() == null ? (nueva || Boolean.TRUE.equals(a.getActivo())) : r.activo());
    }

    private Agrupacion obtener(Long id) {
        return agrupaciones.findById(id).orElseThrow(() -> new NoSuchElementException("No existe agrupación " + id));
    }

    private AgrupacionResponse respuesta(Agrupacion a) {
        return new AgrupacionResponse(a.getIdAgrupacion(), a.getDescripcion(), a.getAbreviatura(), Boolean.TRUE.equals(a.getActivo()));
    }
}
