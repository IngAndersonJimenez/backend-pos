package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Impuesto;
import com.codevision.pos.domain.repository.catalogo.ImpuestoRepository;
import com.codevision.pos.domain.service.dto.catalogo.ImpuestoRequest;
import com.codevision.pos.domain.service.dto.catalogo.ImpuestoResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
@Transactional
public class ImpuestoService {
    private static final BigDecimal MAX_PORCENTAJE = new BigDecimal("100");
    private static final Set<String> TIPOS = Set.of("PORCENTAJE", "VALOR_FIJO");
    private final ImpuestoRepository impuestos;
    public ImpuestoService(ImpuestoRepository impuestos) { this.impuestos = impuestos; }
    public ImpuestoResponse crear(ImpuestoRequest request) { validar(request); validarCodigo(request.codigo().trim(), null); Impuesto impuesto = new Impuesto(); aplicar(impuesto, request, true); return respuesta(impuestos.save(impuesto)); }
    public ImpuestoResponse actualizar(Long id, ImpuestoRequest request) { validar(request); Impuesto impuesto = obtener(id); validarCodigo(request.codigo().trim(), id); aplicar(impuesto, request, false); return respuesta(impuesto); }
    @Transactional(readOnly = true) public ImpuestoResponse consultar(Long id) { return respuesta(obtener(id)); }
    @Transactional(readOnly = true) public Page<ImpuestoResponse> listar(Pageable pageable) { return impuestos.findAll(pageable).map(this::respuesta); }
    public ImpuestoResponse cambiarEstado(Long id, boolean activo) { Impuesto impuesto = obtener(id); impuesto.setActivo(activo); return respuesta(impuesto); }
    Impuesto exigir(Long id) { return obtener(id); }
    @Transactional(readOnly = true)
    public Map<Long, Impuesto> buscarPorIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        Map<Long, Impuesto> result = new LinkedHashMap<>();
        for (Impuesto impuesto : impuestos.findAllById(ids)) {
            result.put(impuesto.getIdImpuesto(), impuesto);
        }
        return result;
    }
    private void validar(ImpuestoRequest r) {
        if (r == null || r.codigo() == null || r.codigo().isBlank() || r.codigo().trim().length() > 30) throw new IllegalArgumentException("El código es obligatorio (máximo 30 caracteres)");
        if (r.descripcion() == null || r.descripcion().isBlank() || r.descripcion().trim().length() > 120) throw new IllegalArgumentException("La descripción es obligatoria (máximo 120 caracteres)");
        if (r.porcentaje() == null || r.porcentaje().signum() < 0) throw new IllegalArgumentException("El porcentaje/valor no puede ser nulo ni negativo");
        if (r.tipo() == null || !TIPOS.contains(r.tipo().trim().toUpperCase())) throw new IllegalArgumentException("Tipo permitido: PORCENTAJE o VALOR_FIJO");
        if ("PORCENTAJE".equalsIgnoreCase(r.tipo().trim()) && r.porcentaje().compareTo(MAX_PORCENTAJE) > 0) {
            throw new IllegalArgumentException("Para tipo PORCENTAJE la tarifa debe estar entre 0 y 100 (ej. 19 para 19%)");
        }
    }
    private void validarCodigo(String value, Long id) { boolean exists = id == null ? impuestos.existsByCodigo(value) : impuestos.existsByCodigoAndIdImpuestoNot(value, id); if (exists) throw new IllegalArgumentException("Ya existe un impuesto con ese código"); }
    private void aplicar(Impuesto i, ImpuestoRequest r, boolean nuevo) { i.setCodigo(r.codigo().trim()); i.setDescripcion(r.descripcion().trim()); i.setPorcentaje(r.porcentaje()); i.setTipo(r.tipo().trim().toUpperCase()); i.setActivo(r.activo() == null ? (nuevo || Boolean.TRUE.equals(i.getActivo())) : r.activo()); }
    private Impuesto obtener(Long id) { return impuestos.findById(id).orElseThrow(() -> new NoSuchElementException("No existe impuesto " + id)); }
    private ImpuestoResponse respuesta(Impuesto i) { return new ImpuestoResponse(i.getIdImpuesto(), i.getCodigo(), i.getDescripcion(), i.getPorcentaje(), i.getTipo(), Boolean.TRUE.equals(i.getActivo())); }
}
