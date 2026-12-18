package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.pagos.MedioPago;
import com.codevision.pos.domain.repository.pagos.MedioPagoRepository;
import com.codevision.pos.domain.service.dto.pago.MedioPagoRequest;
import com.codevision.pos.domain.service.dto.pago.MedioPagoResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.NoSuchElementException;

@Service
@Transactional
public class MedioPagoService {
    private final MedioPagoRepository medios;
    public MedioPagoService(MedioPagoRepository medios) { this.medios = medios; }

    public MedioPagoResponse crear(MedioPagoRequest request) {
        validar(request);
        String codigo = request.codigo().trim().toUpperCase(Locale.ROOT);
        if (medios.existsByCodigoIgnoreCase(codigo)) throw new IllegalArgumentException("Ya existe un medio de pago con código " + codigo);
        MedioPago medio = new MedioPago(); aplicar(medio, request, codigo);
        if (request.activo() == null) medio.setActivo(true);
        return respuesta(medios.save(medio));
    }

    public MedioPagoResponse actualizar(Long id, MedioPagoRequest request) {
        validar(request);
        MedioPago medio = medios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe medio de pago " + id));
        String codigo = request.codigo().trim().toUpperCase(Locale.ROOT);
        if (medios.existsByCodigoIgnoreCaseAndIdMedioPagoNot(codigo, id)) throw new IllegalArgumentException("Ya existe un medio de pago con código " + codigo);
        aplicar(medio, request, codigo);
        return respuesta(medio);
    }

    public MedioPagoResponse desactivar(Long id) {
        return cambiarEstado(id, false);
    }

    public MedioPagoResponse cambiarEstado(Long id, boolean activo) {
        MedioPago medio = medios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe medio de pago " + id));
        medio.setActivo(activo);
        return respuesta(medio);
    }

    @Transactional(readOnly = true)
    public MedioPagoResponse consultar(Long id) {
        return medios.findById(id).map(this::respuesta).orElseThrow(() -> new NoSuchElementException("No existe medio de pago " + id));
    }

    @Transactional(readOnly = true)
    public Page<MedioPagoResponse> listarActivos(Pageable pageable) {
        return medios.findAllByActivoTrue(pageable).map(this::respuesta);
    }

    @Transactional(readOnly = true)
    public Page<MedioPagoResponse> listar(String q, Boolean activo, boolean incluirInactivos, Pageable pageable) {
        String queryNorm = (q == null || q.isBlank()) ? null : q.trim();
        if (queryNorm == null && activo == null && !incluirInactivos) {
            return medios.findAllByActivoTrue(pageable).map(this::respuesta);
        }
        Boolean activoFiltro = activo != null ? activo : (incluirInactivos ? null : Boolean.TRUE);
        return medios.buscarFiltrado(queryNorm, activoFiltro, pageable).map(this::respuesta);
    }

    private void validar(MedioPagoRequest r) {
        if (r == null || r.codigo() == null || r.codigo().isBlank() || r.codigo().trim().length() > 30)
            throw new IllegalArgumentException("El código es obligatorio (máximo 30 caracteres)");
        if (r.descripcion() == null || r.descripcion().isBlank() || r.descripcion().trim().length() > 80)
            throw new IllegalArgumentException("La descripción es obligatoria (máximo 80 caracteres)");
        if (r.requiereReferencia() == null) throw new IllegalArgumentException("Indica si el medio requiere referencia");
    }
    private void aplicar(MedioPago m, MedioPagoRequest r, String codigo) {
        m.setCodigo(codigo); m.setDescripcion(r.descripcion().trim());
        m.setRequiereReferencia(r.requiereReferencia());
        if (r.activo() != null) m.setActivo(r.activo());
    }
    private MedioPagoResponse respuesta(MedioPago m) {
        return new MedioPagoResponse(m.getIdMedioPago(), m.getCodigo(), m.getDescripcion(),
                Boolean.TRUE.equals(m.getRequiereReferencia()), Boolean.TRUE.equals(m.getActivo()));
    }
}
