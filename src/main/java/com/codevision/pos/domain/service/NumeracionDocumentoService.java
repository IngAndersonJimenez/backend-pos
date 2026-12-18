package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.NumeracionDocumento;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.organizacion.NumeracionDocumentoRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.dto.organizacion.NumeracionDocumentoRequest;
import com.codevision.pos.domain.service.dto.organizacion.NumeracionDocumentoResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;

@Service
@Transactional
public class NumeracionDocumentoService {
    private static final String DEFAULT_TIPO = "POS";

    private final NumeracionDocumentoRepository numeraciones;
    private final SucursalRepository sucursales;
    private final UsuarioRepository usuarios;

    public NumeracionDocumentoService(NumeracionDocumentoRepository numeraciones,
                                      SucursalRepository sucursales,
                                      UsuarioRepository usuarios) {
        this.numeraciones = numeraciones;
        this.sucursales = sucursales;
        this.usuarios = usuarios;
    }

    public String siguienteConsecutivo(Sucursal sucursal, String tipoDocumento) {
        if (sucursal == null || sucursal.getIdSucursal() == null) {
            throw new IllegalArgumentException("La sucursal es obligatoria para generar consecutivos");
        }
        String tipo = (tipoDocumento == null || tipoDocumento.isBlank())
                ? DEFAULT_TIPO
                : tipoDocumento.trim().toUpperCase(Locale.ROOT);
        if (tipo.length() > 30) {
            throw new IllegalArgumentException("El tipo de documento supera 30 caracteres");
        }

        NumeracionDocumento numeracion = obtenerOBloquear(sucursal, tipo);
        LocalDate hoy = LocalDate.now();
        if (numeracion.getFechaInicioVigencia() != null && hoy.isBefore(numeracion.getFechaInicioVigencia())) {
            throw new IllegalStateException("La resolución de numeración aún no está vigente para " + tipo);
        }
        if (numeracion.getFechaFinVigencia() != null && hoy.isAfter(numeracion.getFechaFinVigencia())) {
            throw new IllegalStateException("La resolución de numeración expiró para " + tipo);
        }

        long actual = numeracion.getConsecutivoActual() == null ? 0L : numeracion.getConsecutivoActual();
        long minimo = numeracion.getNumeroInicial() == null ? 1L : numeracion.getNumeroInicial();
        long siguiente = Math.max(actual + 1L, minimo);
        if (numeracion.getNumeroFinal() != null && siguiente > numeracion.getNumeroFinal()) {
            throw new IllegalStateException("Se agotó el rango autorizado de numeración para " + tipo);
        }

        numeracion.setConsecutivoActual(siguiente);
        numeracion.setActualizadoEn(LocalDateTime.now());
        numeraciones.save(numeracion);

        String prefijo = numeracion.getPrefijo() == null ? "" : numeracion.getPrefijo().trim();
        String consecutivo = prefijo.isEmpty() ? tipo + "-" + siguiente : prefijo + siguiente;
        if (consecutivo.length() > 80) {
            throw new IllegalStateException("El consecutivo generado supera los 80 caracteres permitidos");
        }
        return consecutivo;
    }

    @Transactional(readOnly = true)
    public Page<NumeracionDocumentoResponse> listar(Long sucursalId, String tipoDocumento, Boolean activo,
                                                    String q, Pageable pageable, Long actorId) {
        Usuario actor = usuario(actorId);
        Long empresaId = actor.getEmpresa().getIdEmpresa();
        String tipoNorm = (tipoDocumento == null || tipoDocumento.isBlank())
                ? null
                : tipoDocumento.trim().toUpperCase(Locale.ROOT);
        String qNorm = (q == null || q.isBlank()) ? null : q.trim();
        return numeraciones.buscarPorEmpresa(empresaId, sucursalId, tipoNorm, activo, qNorm, pageable)
                .map(this::respuesta);
    }

    @Transactional(readOnly = true)
    public NumeracionDocumentoResponse consultar(Long id, Long actorId) {
        Usuario actor = usuario(actorId);
        NumeracionDocumento n = numeraciones.findByIdAndEmpresa(id, actor.getEmpresa().getIdEmpresa())
                .orElseThrow(() -> new NoSuchElementException("No existe numeración " + id));
        return respuesta(n);
    }

    public NumeracionDocumentoResponse crear(NumeracionDocumentoRequest request, Long actorId) {
        Usuario actor = usuario(actorId);
        validar(request, null);
        Sucursal sucursal = sucursalDeEmpresa(request.sucursalId(), actor.getEmpresa().getIdEmpresa());
        String tipo = normalizarTipo(request.tipoDocumento());
        String prefijo = normalizarPrefijo(request.prefijo());

        if (numeraciones.existsBySucursal_IdSucursalAndTipoDocumentoAndPrefijo(sucursal.getIdSucursal(), tipo, prefijo)) {
            throw new IllegalArgumentException("Ya existe una numeración con prefijo '" + prefijo + "' para " + tipo + " en esta sucursal");
        }
        boolean activar = request.activo() == null || Boolean.TRUE.equals(request.activo());
        if (activar) {
            validarSinOtraActiva(sucursal.getIdSucursal(), tipo, null);
        }

        LocalDateTime ahora = LocalDateTime.now();
        NumeracionDocumento entity = new NumeracionDocumento();
        entity.setSucursal(sucursal);
        entity.setTipoDocumento(tipo);
        entity.setPrefijo(prefijo);
        entity.setNumeroInicial(request.numeroInicial());
        entity.setNumeroFinal(request.numeroFinal());
        entity.setConsecutivoActual(request.consecutivoActual() == null ? 0L : request.consecutivoActual());
        entity.setResolucion(limpiar(request.resolucion()));
        entity.setFechaInicioVigencia(request.fechaInicioVigencia());
        entity.setFechaFinVigencia(request.fechaFinVigencia());
        entity.setActivo(activar);
        entity.setCreadoEn(ahora);
        entity.setActualizadoEn(ahora);

        return respuesta(numeraciones.save(entity));
    }

    public NumeracionDocumentoResponse actualizar(Long id, NumeracionDocumentoRequest request, Long actorId) {
        Usuario actor = usuario(actorId);
        NumeracionDocumento entity = numeraciones.findByIdAndEmpresa(id, actor.getEmpresa().getIdEmpresa())
                .orElseThrow(() -> new NoSuchElementException("No existe numeración " + id));
        validar(request, entity);

        Sucursal sucursal = sucursalDeEmpresa(request.sucursalId(), actor.getEmpresa().getIdEmpresa());
        String tipo = normalizarTipo(request.tipoDocumento());
        String prefijo = normalizarPrefijo(request.prefijo());

        if (numeraciones.existsBySucursal_IdSucursalAndTipoDocumentoAndPrefijoAndIdNumeracionNot(
                sucursal.getIdSucursal(), tipo, prefijo, id)) {
            throw new IllegalArgumentException("Ya existe otra numeración con prefijo '" + prefijo + "' para " + tipo + " en esta sucursal");
        }
        boolean activar = request.activo() == null ? Boolean.TRUE.equals(entity.getActivo()) : Boolean.TRUE.equals(request.activo());
        if (activar) {
            validarSinOtraActiva(sucursal.getIdSucursal(), tipo, id);
        }

        entity.setSucursal(sucursal);
        entity.setTipoDocumento(tipo);
        entity.setPrefijo(prefijo);
        entity.setNumeroInicial(request.numeroInicial());
        entity.setNumeroFinal(request.numeroFinal());
        if (request.consecutivoActual() != null) {
            entity.setConsecutivoActual(request.consecutivoActual());
        }
        entity.setResolucion(limpiar(request.resolucion()));
        entity.setFechaInicioVigencia(request.fechaInicioVigencia());
        entity.setFechaFinVigencia(request.fechaFinVigencia());
        entity.setActivo(activar);
        entity.setActualizadoEn(LocalDateTime.now());

        return respuesta(numeraciones.save(entity));
    }

    public NumeracionDocumentoResponse cambiarEstado(Long id, boolean activo, Long actorId) {
        Usuario actor = usuario(actorId);
        NumeracionDocumento entity = numeraciones.findByIdAndEmpresa(id, actor.getEmpresa().getIdEmpresa())
                .orElseThrow(() -> new NoSuchElementException("No existe numeración " + id));
        if (activo) {
            validarSinOtraActiva(entity.getSucursal().getIdSucursal(), entity.getTipoDocumento(), id);
        }
        entity.setActivo(activo);
        entity.setActualizadoEn(LocalDateTime.now());
        return respuesta(numeraciones.save(entity));
    }

    private void validar(NumeracionDocumentoRequest r, NumeracionDocumento existente) {
        if (r == null) throw new IllegalArgumentException("Los datos de numeración son obligatorios");
        if (r.sucursalId() == null) throw new IllegalArgumentException("La sucursal es obligatoria");
        String tipo = normalizarTipo(r.tipoDocumento());
        if (tipo.length() > 30) throw new IllegalArgumentException("El tipo de documento supera 30 caracteres");
        String prefijo = normalizarPrefijo(r.prefijo());
        if (prefijo.length() > 20) throw new IllegalArgumentException("El prefijo supera 20 caracteres");
        if (r.numeroInicial() == null || r.numeroInicial() < 1L)
            throw new IllegalArgumentException("El número inicial debe ser mayor o igual a 1");
        if (r.numeroFinal() != null && r.numeroFinal() < r.numeroInicial())
            throw new IllegalArgumentException("El número final debe ser mayor o igual al número inicial");
        if (r.consecutivoActual() != null) {
            if (r.consecutivoActual() < 0L)
                throw new IllegalArgumentException("El consecutivo actual no puede ser negativo");
            if (r.numeroFinal() != null && r.consecutivoActual() > r.numeroFinal())
                throw new IllegalArgumentException("El consecutivo actual no puede superar el número final");
            if (existente != null && existente.getConsecutivoActual() != null
                    && r.consecutivoActual() < existente.getConsecutivoActual()) {
                throw new IllegalArgumentException("No se permite retroceder el consecutivo actual por debajo de "
                        + existente.getConsecutivoActual());
            }
        }
        if (r.resolucion() != null && r.resolucion().trim().length() > 100)
            throw new IllegalArgumentException("El número de resolución supera 100 caracteres");
        if (r.fechaInicioVigencia() != null && r.fechaFinVigencia() != null
                && r.fechaFinVigencia().isBefore(r.fechaInicioVigencia())) {
            throw new IllegalArgumentException("La fecha fin de vigencia no puede ser anterior a la fecha de inicio");
        }
    }

    private void validarSinOtraActiva(Long sucursalId, String tipo, Long excluirId) {
        var otra = excluirId == null
                ? numeraciones.findFirstBySucursal_IdSucursalAndTipoDocumentoAndActivoTrue(sucursalId, tipo)
                : numeraciones.findFirstBySucursal_IdSucursalAndTipoDocumentoAndActivoTrueAndIdNumeracionNot(sucursalId, tipo, excluirId);
        if (otra.isPresent()) {
            throw new IllegalStateException("Ya existe una numeración activa para " + tipo
                    + " en esta sucursal (prefijo '" + otra.get().getPrefijo()
                    + "'). Inactívala primero antes de activar otra.");
        }
    }

    private Sucursal sucursalDeEmpresa(Long sucursalId, Long empresaId) {
        Sucursal s = sucursales.findById(sucursalId)
                .orElseThrow(() -> new NoSuchElementException("No existe sucursal " + sucursalId));
        if (!Objects.equals(s.getEmpresa().getIdEmpresa(), empresaId)) {
            throw new AccessDeniedException("La sucursal no pertenece a la empresa del usuario");
        }
        return s;
    }

    private Usuario usuario(Long id) {
        if (id == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario u = usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id));
        if (!Boolean.TRUE.equals(u.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return u;
    }

    private NumeracionDocumento obtenerOBloquear(Sucursal sucursal, String tipo) {
        return numeraciones.findFirstActiveForUpdate(sucursal.getIdSucursal(), tipo).orElseGet(() -> {
            NumeracionDocumento nueva = new NumeracionDocumento();
            nueva.setSucursal(sucursal);
            nueva.setTipoDocumento(tipo);
            nueva.setPrefijo(construirPrefijoPorDefecto(sucursal, tipo));
            nueva.setNumeroInicial(1L);
            nueva.setConsecutivoActual(0L);
            nueva.setActivo(true);
            LocalDateTime ahora = LocalDateTime.now();
            nueva.setCreadoEn(ahora);
            nueva.setActualizadoEn(ahora);
            try {
                return numeraciones.saveAndFlush(nueva);
            } catch (DataIntegrityViolationException concurrentInsert) {
                return numeraciones.findFirstActiveForUpdate(sucursal.getIdSucursal(), tipo)
                        .orElseThrow(() -> concurrentInsert);
            }
        });
    }

    private String construirPrefijoPorDefecto(Sucursal sucursal, String tipo) {
        String codigo = sucursal.getCodigo() == null ? "" : sucursal.getCodigo().trim().toUpperCase(Locale.ROOT);
        String base = codigo.isEmpty() ? tipo + "-" : codigo + "-";
        return base.length() > 20 ? base.substring(0, 20) : base;
    }

    private String normalizarTipo(String tipo) {
        if (tipo == null || tipo.isBlank()) throw new IllegalArgumentException("El tipo de documento es obligatorio");
        return tipo.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizarPrefijo(String prefijo) {
        return prefijo == null ? "" : prefijo.trim().toUpperCase(Locale.ROOT);
    }

    private String limpiar(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private NumeracionDocumentoResponse respuesta(NumeracionDocumento n) {
        long actual = n.getConsecutivoActual() == null ? 0L : n.getConsecutivoActual();
        long inicial = n.getNumeroInicial() == null ? 1L : n.getNumeroInicial();
        long proximo = Math.max(actual + 1L, inicial);
        Long disponibles = n.getNumeroFinal() == null ? null : Math.max(0L, n.getNumeroFinal() - proximo + 1L);
        LocalDate hoy = LocalDate.now();
        boolean dentroFechas = (n.getFechaInicioVigencia() == null || !hoy.isBefore(n.getFechaInicioVigencia()))
                && (n.getFechaFinVigencia() == null || !hoy.isAfter(n.getFechaFinVigencia()));
        boolean conCupo = n.getNumeroFinal() == null || proximo <= n.getNumeroFinal();
        boolean vigente = Boolean.TRUE.equals(n.getActivo()) && dentroFechas && conCupo;

        return new NumeracionDocumentoResponse(
                n.getIdNumeracion(),
                n.getSucursal().getIdSucursal(),
                n.getSucursal().getCodigo(),
                n.getSucursal().getNombre(),
                n.getTipoDocumento(),
                n.getPrefijo(),
                inicial,
                n.getNumeroFinal(),
                actual,
                proximo,
                disponibles,
                n.getResolucion(),
                n.getFechaInicioVigencia(),
                n.getFechaFinVigencia(),
                vigente,
                Boolean.TRUE.equals(n.getActivo())
        );
    }
}
