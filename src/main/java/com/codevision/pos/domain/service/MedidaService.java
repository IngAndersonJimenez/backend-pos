package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Medida;
import com.codevision.pos.domain.repository.catalogo.MedidaRepository;
import com.codevision.pos.domain.service.dto.catalogo.MedidaRequest;
import com.codevision.pos.domain.service.dto.catalogo.MedidaResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
@Transactional
public class MedidaService {
    private static final Set<String> TIPOS_MEDIDA = Set.of("UNIDAD", "MASA", "VOLUMEN", "LONGITUD", "OTRA");
    private final MedidaRepository medidas;
    public MedidaService(MedidaRepository medidas) { this.medidas = medidas; }
    public MedidaResponse crear(MedidaRequest request) { validar(request); validarAbreviatura(request.abreviatura().trim(), null); Medida m = new Medida(); aplicar(m, request, true); return respuesta(medidas.save(m)); }
    public MedidaResponse actualizar(Long id, MedidaRequest request) { validar(request); Medida m = obtener(id); validarAbreviatura(request.abreviatura().trim(), id); aplicar(m, request, false); return respuesta(m); }
    @Transactional(readOnly = true) public MedidaResponse consultar(Long id) { return respuesta(obtener(id)); }
    @Transactional(readOnly = true) public Page<MedidaResponse> listar(Pageable pageable) { return medidas.findAll(pageable).map(this::respuesta); }
    public MedidaResponse cambiarEstado(Long id, boolean activo) { Medida m = obtener(id); m.setActivo(activo); return respuesta(m); }
    Medida exigir(Long id) { return obtener(id); }
    private void validar(MedidaRequest r) {
        if (r == null || r.descripcion() == null || r.descripcion().isBlank() || r.descripcion().trim().length() > 100) throw new IllegalArgumentException("La descripción es obligatoria (máximo 100 caracteres)");
        if (r.abreviatura() == null || r.abreviatura().isBlank() || r.abreviatura().trim().length() > 20) throw new IllegalArgumentException("La abreviatura es obligatoria (máximo 20 caracteres)");
        if (r.tipoMedida() == null || !TIPOS_MEDIDA.contains(r.tipoMedida().trim().toUpperCase())) {
            throw new IllegalArgumentException("Tipo de medida inválido. Valores permitidos: UNIDAD, MASA, VOLUMEN, LONGITUD u OTRA");
        }
    }
    private void validarAbreviatura(String value, Long id) { boolean exists = id == null ? medidas.existsByAbreviatura(value) : medidas.existsByAbreviaturaAndIdMedidaNot(value, id); if (exists) throw new IllegalArgumentException("Ya existe una medida con esa abreviatura"); }
    private void aplicar(Medida m, MedidaRequest r, boolean nueva) { m.setDescripcion(r.descripcion().trim()); m.setAbreviatura(r.abreviatura().trim()); m.setTipoMedida(r.tipoMedida().trim().toUpperCase()); m.setActivo(r.activo() == null ? (nueva || Boolean.TRUE.equals(m.getActivo())) : r.activo()); }
    private Medida obtener(Long id) { return medidas.findById(id).orElseThrow(() -> new NoSuchElementException("No existe medida " + id)); }
    private MedidaResponse respuesta(Medida m) { return new MedidaResponse(m.getIdMedida(), m.getDescripcion(), m.getAbreviatura(), m.getTipoMedida(), Boolean.TRUE.equals(m.getActivo())); }
}
