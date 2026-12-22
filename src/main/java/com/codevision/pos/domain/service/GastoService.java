package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.caja.CajaMovimiento;
import com.codevision.pos.domain.entity.caja.CajaSesion;
import com.codevision.pos.domain.entity.gastos.CategoriaGasto;
import com.codevision.pos.domain.entity.gastos.Gasto;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.MedioPago;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.caja.CajaMovimientoRepository;
import com.codevision.pos.domain.repository.caja.CajaSesionRepository;
import com.codevision.pos.domain.repository.gastos.CategoriaGastoRepository;
import com.codevision.pos.domain.repository.gastos.GastoRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.MedioPagoRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.caja.MovimientoCajaResponse;
import com.codevision.pos.domain.service.dto.gastos.AnularGastoRequest;
import com.codevision.pos.domain.service.dto.gastos.GastoPorCategoriaResponse;
import com.codevision.pos.domain.service.dto.gastos.GastoRequest;
import com.codevision.pos.domain.service.dto.gastos.GastoResponse;
import com.codevision.pos.domain.service.dto.gastos.GastoResumenResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

@Service
@Transactional
public class GastoService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal CIEN = new BigDecimal("100");
    private static final String ORIGEN_EXTERNO = "EXTERNO";
    private static final String ORIGEN_CAJA = "CAJA_SESION";
    private static final String ESTADO_REGISTRADO = "REGISTRADO";
    private static final String ESTADO_ANULADO = "ANULADO";

    private final GastoRepository gastos;
    private final CategoriaGastoRepository categorias;
    private final SucursalRepository sucursales;
    private final MedioPagoRepository mediosPago;
    private final ProveedorRepository proveedores;
    private final CajaSesionRepository cajaSesiones;
    private final CajaMovimientoRepository cajaMovimientos;
    private final UsuarioRepository usuarios;
    private final CajaService cajaService;

    public GastoService(GastoRepository gastos,
                        CategoriaGastoRepository categorias,
                        SucursalRepository sucursales,
                        MedioPagoRepository mediosPago,
                        ProveedorRepository proveedores,
                        CajaSesionRepository cajaSesiones,
                        CajaMovimientoRepository cajaMovimientos,
                        UsuarioRepository usuarios,
                        CajaService cajaService) {
        this.gastos = gastos;
        this.categorias = categorias;
        this.sucursales = sucursales;
        this.mediosPago = mediosPago;
        this.proveedores = proveedores;
        this.cajaSesiones = cajaSesiones;
        this.cajaMovimientos = cajaMovimientos;
        this.usuarios = usuarios;
        this.cajaService = cajaService;
    }

    @Transactional(readOnly = true)
    public Page<GastoResponse> listar(Long sucursalId,
                                      Long categoriaId,
                                      Long medioPagoId,
                                      String estado,
                                      String q,
                                      LocalDate desde,
                                      LocalDate hasta,
                                      Pageable pageable,
                                      Long actorId) {
        Usuario actor = actor(actorId);
        validarRangoFechas(desde, hasta);
        String estadoNorm = normalizarEstadoFiltro(estado);
        String queryNorm = textoOpcional(q, "búsqueda", 120);
        return gastos.buscarPorEmpresa(
                actor.getEmpresa().getIdEmpresa(),
                sucursalId,
                categoriaId,
                medioPagoId,
                estadoNorm,
                queryNorm,
                desde,
                hasta,
                pageable
        ).map(this::respuesta);
    }

    @Transactional(readOnly = true)
    public GastoResumenResponse resumen(Long sucursalId,
                                        Long categoriaId,
                                        Long medioPagoId,
                                        String q,
                                        LocalDate desde,
                                        LocalDate hasta,
                                        Long actorId) {
        Usuario actor = actor(actorId);
        validarRangoFechas(desde, hasta);
        Long empresaId = actor.getEmpresa().getIdEmpresa();
        String queryNorm = textoOpcional(q, "búsqueda", 120);

        GastoRepository.ResumenGastosProjection totales =
                gastos.resumirRegistrados(empresaId, sucursalId, categoriaId, medioPagoId, queryNorm, desde, hasta);
        BigDecimal total = dinero(totales == null ? null : totales.getTotal());
        long cantidad = totales == null || totales.getCantidad() == null ? 0L : totales.getCantidad();
        BigDecimal promedio = cantidad > 0
                ? total.divide(BigDecimal.valueOf(cantidad), 2, RoundingMode.HALF_UP)
                : ZERO;

        List<GastoRepository.GastoPorCategoriaProjection> filas =
                gastos.agruparPorCategoria(empresaId, sucursalId, categoriaId, medioPagoId, queryNorm, desde, hasta);
        List<GastoPorCategoriaResponse> porCategoria = filas == null ? List.of() : filas.stream()
                .map(f -> {
                    BigDecimal catTotal = dinero(f.getTotal());
                    BigDecimal pct = total.compareTo(ZERO) > 0
                            ? catTotal.multiply(CIEN).divide(total, 2, RoundingMode.HALF_UP)
                            : ZERO;
                    return new GastoPorCategoriaResponse(
                            f.getCategoriaId(),
                            f.getCategoriaNombre(),
                            f.getCantidad() == null ? 0L : f.getCantidad(),
                            catTotal,
                            pct
                    );
                })
                .toList();

        return new GastoResumenResponse(total, cantidad, promedio, porCategoria);
    }

    @Transactional(readOnly = true)
    public GastoResponse buscarPorId(Long id, Long actorId) {
        Usuario actor = actor(actorId);
        Gasto gasto = gastos.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No existe el gasto " + id));
        autorizarEmpresa(actor, gasto.getEmpresa().getIdEmpresa());
        return respuesta(gasto);
    }

    public GastoResponse crear(GastoRequest request, Long actorId) {
        if (request == null) throw new IllegalArgumentException("El gasto es obligatorio");
        Usuario actor = actor(actorId);
        Long empresaId = actor.getEmpresa().getIdEmpresa();

        Sucursal sucursal = sucursalActiva(request.sucursalId(), empresaId);
        CategoriaGasto categoria = categoriaActiva(request.categoriaGastoId());
        MedioPago medioPago = medioPagoActivo(request.medioPagoId());
        Proveedor proveedor = proveedorOpcional(request.proveedorId(), empresaId);

        LocalDate fechaGasto = request.fechaGasto() == null ? LocalDate.now() : request.fechaGasto();
        String concepto = textoObligatorio(request.concepto(), "concepto", 180);
        String beneficiario = resolverBeneficiario(request.beneficiario(), proveedor);
        String numeroSoporte = textoOpcional(request.numeroSoporte(), "número de soporte", 80);
        String observacion = textoOpcional(request.observacion(), "observación", 300);
        BigDecimal monto = validarMonto(request.monto());
        String origenFondos = normalizarOrigenFondos(request.origenFondos());

        if (ORIGEN_CAJA.equals(origenFondos) && request.cajaSesionId() == null) {
            throw new IllegalArgumentException("Debe indicar una sesión de caja abierta cuando el gasto sale de caja");
        }

        Gasto gasto = new Gasto();
        gasto.setEmpresa(actor.getEmpresa());
        gasto.setSucursal(sucursal);
        gasto.setCategoriaGasto(categoria);
        gasto.setMedioPago(medioPago);
        gasto.setProveedor(proveedor);
        gasto.setFechaGasto(fechaGasto);
        gasto.setConcepto(concepto);
        gasto.setBeneficiario(beneficiario);
        gasto.setNumeroSoporte(numeroSoporte);
        gasto.setMonto(monto);
        gasto.setOrigenFondos(origenFondos);
        gasto.setEstado(ESTADO_REGISTRADO);
        gasto.setObservacion(observacion);
        gasto.setUsuario(actor);
        gasto.setCreadoEn(LocalDateTime.now());

        Gasto guardado = gastos.save(gasto);

        if (ORIGEN_CAJA.equals(origenFondos)) {
            MovimientoCajaResponse mov = cajaService.registrarMovimientoVinculado(
                    request.cajaSesionId(),
                    "EGRESO",
                    acortarConceptoCaja("Gasto: " + concepto),
                    monto,
                    "GASTO",
                    guardado.getIdGasto(),
                    numeroSoporte,
                    actorId
            );
            guardado.setCajaSesion(cajaSesion(request.cajaSesionId()));
            guardado.setCajaMovimiento(cajaMovimiento(mov.id()));
            guardado = gastos.save(guardado);
        }

        return respuesta(guardado);
    }

    public GastoResponse actualizar(Long id, GastoRequest request, Long actorId) {
        if (request == null) throw new IllegalArgumentException("El gasto es obligatorio");
        Usuario actor = actor(actorId);
        Long empresaId = actor.getEmpresa().getIdEmpresa();

        Gasto gasto = gastos.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("No existe el gasto " + id));
        autorizarEmpresa(actor, gasto.getEmpresa().getIdEmpresa());
        if (!ESTADO_REGISTRADO.equals(gasto.getEstado())) {
            throw new IllegalStateException("No se puede actualizar un gasto anulado");
        }

        Sucursal sucursal = sucursalActiva(request.sucursalId(), empresaId);
        CategoriaGasto categoria = gasto.getCategoriaGasto().getIdCategoriaGasto().equals(request.categoriaGastoId())
                ? gasto.getCategoriaGasto()
                : categoriaActiva(request.categoriaGastoId());
        MedioPago medioPago = gasto.getMedioPago().getIdMedioPago().equals(request.medioPagoId())
                ? gasto.getMedioPago()
                : medioPagoActivo(request.medioPagoId());
        Proveedor proveedor = proveedorOpcional(request.proveedorId(), empresaId);

        LocalDate fechaGasto = request.fechaGasto() == null ? gasto.getFechaGasto() : request.fechaGasto();
        String concepto = textoObligatorio(request.concepto(), "concepto", 180);
        String beneficiario = resolverBeneficiario(request.beneficiario(), proveedor);
        String numeroSoporte = textoOpcional(request.numeroSoporte(), "número de soporte", 80);
        String observacion = textoOpcional(request.observacion(), "observación", 300);
        BigDecimal nuevoMonto = validarMonto(request.monto());
        String nuevoOrigen = normalizarOrigenFondos(request.origenFondos());
        Long nuevaSesionId = ORIGEN_CAJA.equals(nuevoOrigen) ? request.cajaSesionId() : null;

        if (ORIGEN_CAJA.equals(nuevoOrigen) && nuevaSesionId == null) {
            throw new IllegalArgumentException("Debe indicar una sesión de caja abierta cuando el gasto sale de caja");
        }

        String origenAnterior = gasto.getOrigenFondos();
        Long sesionAnteriorId = gasto.getCajaSesion() == null ? null : gasto.getCajaSesion().getIdCajaSesion();
        BigDecimal montoAnterior = dinero(gasto.getMonto());

        boolean cambiaOrigen = !Objects.equals(origenAnterior, nuevoOrigen);
        boolean cambiaSesion = !Objects.equals(sesionAnteriorId, nuevaSesionId);
        boolean cambiaMonto = montoAnterior.compareTo(nuevoMonto) != 0;

        if (ORIGEN_CAJA.equals(origenAnterior) && (cambiaOrigen || cambiaSesion || cambiaMonto)) {
            asegurarSesionAbiertaParaAjuste(gasto.getCajaSesion(), "modificar el monto u origen de caja");
        }

        if (ORIGEN_EXTERNO.equals(origenAnterior) && ORIGEN_CAJA.equals(nuevoOrigen)) {
            MovimientoCajaResponse mov = cajaService.registrarMovimientoVinculado(
                    nuevaSesionId,
                    "EGRESO",
                    acortarConceptoCaja("Gasto #" + gasto.getIdGasto() + ": " + concepto),
                    nuevoMonto,
                    "GASTO",
                    gasto.getIdGasto(),
                    numeroSoporte,
                    actorId
            );
            gasto.setCajaSesion(cajaSesion(nuevaSesionId));
            gasto.setCajaMovimiento(cajaMovimiento(mov.id()));
        } else if (ORIGEN_CAJA.equals(origenAnterior) && ORIGEN_EXTERNO.equals(nuevoOrigen)) {
            cajaService.registrarMovimientoVinculado(
                    sesionAnteriorId,
                    "INGRESO",
                    acortarConceptoCaja("Reverso gasto #" + gasto.getIdGasto() + " a origen externo"),
                    montoAnterior,
                    "AJUSTE_GASTO",
                    gasto.getIdGasto(),
                    numeroSoporte,
                    actorId
            );
            gasto.setCajaSesion(null);
            gasto.setCajaMovimiento(null);
        } else if (ORIGEN_CAJA.equals(origenAnterior) && ORIGEN_CAJA.equals(nuevoOrigen)) {
            if (cambiaSesion) {
                cajaService.registrarMovimientoVinculado(
                        sesionAnteriorId,
                        "INGRESO",
                        acortarConceptoCaja("Traslado gasto #" + gasto.getIdGasto()),
                        montoAnterior,
                        "AJUSTE_GASTO",
                        gasto.getIdGasto(),
                        numeroSoporte,
                        actorId
                );
                MovimientoCajaResponse nuevoMov = cajaService.registrarMovimientoVinculado(
                        nuevaSesionId,
                        "EGRESO",
                        acortarConceptoCaja("Gasto #" + gasto.getIdGasto() + ": " + concepto),
                        nuevoMonto,
                        "GASTO",
                        gasto.getIdGasto(),
                        numeroSoporte,
                        actorId
                );
                gasto.setCajaSesion(cajaSesion(nuevaSesionId));
                gasto.setCajaMovimiento(cajaMovimiento(nuevoMov.id()));
            } else if (cambiaMonto) {
                BigDecimal diferencia = nuevoMonto.subtract(montoAnterior);
                if (diferencia.signum() > 0) {
                    cajaService.registrarMovimientoVinculado(
                            sesionAnteriorId,
                            "EGRESO",
                            acortarConceptoCaja("Ajuste gasto #" + gasto.getIdGasto() + " (+)"),
                            diferencia,
                            "AJUSTE_GASTO",
                            gasto.getIdGasto(),
                            numeroSoporte,
                            actorId
                    );
                } else {
                    cajaService.registrarMovimientoVinculado(
                            sesionAnteriorId,
                            "INGRESO",
                            acortarConceptoCaja("Ajuste gasto #" + gasto.getIdGasto() + " (-)"),
                            diferencia.abs(),
                            "AJUSTE_GASTO",
                            gasto.getIdGasto(),
                            numeroSoporte,
                            actorId
                    );
                }
            }
        }

        gasto.setSucursal(sucursal);
        gasto.setCategoriaGasto(categoria);
        gasto.setMedioPago(medioPago);
        gasto.setProveedor(proveedor);
        gasto.setFechaGasto(fechaGasto);
        gasto.setConcepto(concepto);
        gasto.setBeneficiario(beneficiario);
        gasto.setNumeroSoporte(numeroSoporte);
        gasto.setMonto(nuevoMonto);
        gasto.setOrigenFondos(nuevoOrigen);
        gasto.setObservacion(observacion);
        gasto.setActualizadoEn(LocalDateTime.now());

        return respuesta(gastos.save(gasto));
    }

    public GastoResponse anular(Long id, AnularGastoRequest request, Long actorId) {
        Usuario actor = actor(actorId);
        String motivo = textoObligatorio(request == null ? null : request.motivo(), "motivo de anulación", 250);

        Gasto gasto = gastos.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("No existe el gasto " + id));
        autorizarEmpresa(actor, gasto.getEmpresa().getIdEmpresa());
        if (!ESTADO_REGISTRADO.equals(gasto.getEstado())) {
            throw new IllegalStateException("El gasto ya se encuentra anulado");
        }

        if (ORIGEN_CAJA.equals(gasto.getOrigenFondos()) && gasto.getCajaSesion() != null) {
            asegurarSesionAbiertaParaAjuste(gasto.getCajaSesion(), "anular el gasto");
            cajaService.registrarMovimientoVinculado(
                    gasto.getCajaSesion().getIdCajaSesion(),
                    "INGRESO",
                    acortarConceptoCaja("Anulación gasto #" + gasto.getIdGasto() + ": " + gasto.getConcepto()),
                    gasto.getMonto(),
                    "ANULACION_GASTO",
                    gasto.getIdGasto(),
                    gasto.getNumeroSoporte(),
                    actorId
            );
        }

        gasto.setEstado(ESTADO_ANULADO);
        gasto.setMotivoAnulacion(motivo);
        gasto.setUsuarioAnulacion(actor);
        gasto.setAnuladoEn(LocalDateTime.now());
        gasto.setActualizadoEn(LocalDateTime.now());

        return respuesta(gastos.save(gasto));
    }

    private void asegurarSesionAbiertaParaAjuste(CajaSesion sesion, String accion) {
        if (sesion == null || !"ABIERTA".equalsIgnoreCase(sesion.getEstado())) {
            throw new IllegalStateException(
                    "No es posible " + accion + " porque la sesión de caja asociada ya fue cerrada");
        }
    }

    private Sucursal sucursalActiva(Long sucursalId, Long empresaId) {
        if (sucursalId == null) throw new IllegalArgumentException("La sucursal es obligatoria");
        Sucursal s = sucursales.findById(sucursalId)
                .orElseThrow(() -> new NoSuchElementException("No existe la sucursal " + sucursalId));
        if (!s.getEmpresa().getIdEmpresa().equals(empresaId)) {
            throw new AccessDeniedException("La sucursal no pertenece a la empresa autenticada");
        }
        if (!Boolean.TRUE.equals(s.getActivo())) {
            throw new IllegalArgumentException("La sucursal seleccionada está inactiva");
        }
        return s;
    }

    private CategoriaGasto categoriaActiva(Long categoriaId) {
        if (categoriaId == null) throw new IllegalArgumentException("La categoría de gasto es obligatoria");
        CategoriaGasto c = categorias.findById(categoriaId)
                .orElseThrow(() -> new NoSuchElementException("No existe la categoría de gasto " + categoriaId));
        if (!Boolean.TRUE.equals(c.getActivo())) {
            throw new IllegalArgumentException("La categoría de gasto está inactiva");
        }
        return c;
    }

    private MedioPago medioPagoActivo(Long medioPagoId) {
        if (medioPagoId == null) throw new IllegalArgumentException("El medio de pago es obligatorio");
        MedioPago m = mediosPago.findById(medioPagoId)
                .orElseThrow(() -> new NoSuchElementException("No existe el medio de pago " + medioPagoId));
        if (!Boolean.TRUE.equals(m.getActivo())) {
            throw new IllegalArgumentException("El medio de pago está inactivo");
        }
        return m;
    }

    private Proveedor proveedorOpcional(Long proveedorId, Long empresaId) {
        if (proveedorId == null) return null;
        // El proveedor vive en el esquema del tenant (ADR-014): el aislamiento lo garantiza el catálogo activo.
        Proveedor p = proveedores.findById(proveedorId)
                .orElseThrow(() -> new NoSuchElementException("No existe el proveedor " + proveedorId));
        if (!Boolean.TRUE.equals(p.getActivo())) {
            throw new IllegalArgumentException("El proveedor seleccionado está inactivo");
        }
        return p;
    }

    private CajaSesion cajaSesion(Long sesionId) {
        return cajaSesiones.findById(sesionId)
                .orElseThrow(() -> new NoSuchElementException("No existe la sesión de caja " + sesionId));
    }

    private CajaMovimiento cajaMovimiento(Long movimientoId) {
        return cajaMovimientos.findById(movimientoId)
                .orElseThrow(() -> new NoSuchElementException("No existe el movimiento de caja " + movimientoId));
    }

    private Usuario actor(Long actorId) {
        if (actorId == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario u = usuarios.findById(actorId)
                .orElseThrow(() -> new NoSuchElementException("No existe usuario " + actorId));
        if (!Boolean.TRUE.equals(u.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return u;
    }

    private void autorizarEmpresa(Usuario actor, Long empresaId) {
        if (!actor.getEmpresa().getIdEmpresa().equals(empresaId)) {
            throw new AccessDeniedException("No tiene permisos sobre los gastos de otra empresa");
        }
    }

    private String resolverBeneficiario(String beneficiario, Proveedor proveedor) {
        String limpio = textoOpcional(beneficiario, "beneficiario", 180);
        if (limpio != null) return limpio;
        return proveedor == null ? null : proveedor.getRazonSocial();
    }

    private String normalizarOrigenFondos(String origen) {
        if (origen == null || origen.isBlank()) return ORIGEN_EXTERNO;
        String norm = origen.trim().toUpperCase();
        if (!ORIGEN_EXTERNO.equals(norm) && !ORIGEN_CAJA.equals(norm)) {
            throw new IllegalArgumentException("Origen de fondos permitido: EXTERNO o CAJA_SESION");
        }
        return norm;
    }

    private String normalizarEstadoFiltro(String estado) {
        if (estado == null || estado.isBlank()) return null;
        String norm = estado.trim().toUpperCase();
        if (!ESTADO_REGISTRADO.equals(norm) && !ESTADO_ANULADO.equals(norm)) {
            throw new IllegalArgumentException("Estado permitido: REGISTRADO o ANULADO");
        }
        return norm;
    }

    private void validarRangoFechas(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la fecha final");
        }
    }

    private BigDecimal validarMonto(BigDecimal valor) {
        if (valor == null) throw new IllegalArgumentException("El monto es obligatorio");
        BigDecimal monto = valor.setScale(2, RoundingMode.HALF_UP);
        if (monto.signum() <= 0) throw new IllegalArgumentException("El monto debe ser mayor que cero");
        return monto;
    }

    private BigDecimal dinero(BigDecimal valor) {
        return valor == null ? ZERO : valor.setScale(2, RoundingMode.HALF_UP);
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

    private String acortarConceptoCaja(String texto) {
        return texto.length() <= 150 ? texto : texto.substring(0, 150);
    }

    private GastoResponse respuesta(Gasto g) {
        return new GastoResponse(
                g.getIdGasto(),
                g.getEmpresa().getIdEmpresa(),
                g.getSucursal().getIdSucursal(),
                g.getSucursal().getNombre(),
                g.getCategoriaGasto().getIdCategoriaGasto(),
                g.getCategoriaGasto().getCodigo(),
                g.getCategoriaGasto().getNombre(),
                g.getMedioPago().getIdMedioPago(),
                g.getMedioPago().getDescripcion(),
                g.getProveedor() == null ? null : g.getProveedor().getIdProveedor(),
                g.getProveedor() == null ? null : g.getProveedor().getRazonSocial(),
                g.getCajaSesion() == null ? null : g.getCajaSesion().getIdCajaSesion(),
                g.getCajaSesion() == null ? null : g.getCajaSesion().getEstado(),
                g.getCajaMovimiento() == null ? null : g.getCajaMovimiento().getIdCajaMovimiento(),
                g.getFechaGasto(),
                g.getConcepto(),
                g.getBeneficiario(),
                g.getNumeroSoporte(),
                dinero(g.getMonto()),
                g.getOrigenFondos(),
                g.getEstado(),
                g.getObservacion(),
                g.getMotivoAnulacion(),
                g.getUsuario() == null ? null : g.getUsuario().getIdUsuario(),
                g.getUsuario() == null ? null : g.getUsuario().getNombre(),
                g.getCreadoEn(),
                g.getActualizadoEn(),
                g.getAnuladoEn()
        );
    }
}
