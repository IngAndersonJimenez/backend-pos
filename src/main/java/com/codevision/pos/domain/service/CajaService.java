package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.caja.*;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.caja.*;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.VentaPagoRepository;
import com.codevision.pos.domain.service.dto.caja.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

@Service
@Transactional
public class CajaService {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private final CajaRepository cajas;
    private final CajaSesionRepository sesiones;
    private final CajaMovimientoRepository movimientos;
    private final UsuarioRepository usuarios;
    private final SucursalRepository sucursales;
    private final VentaPagoRepository pagosVenta;

    public CajaService(CajaRepository cajas, CajaSesionRepository sesiones,
                       CajaMovimientoRepository movimientos, UsuarioRepository usuarios,
                       SucursalRepository sucursales, VentaPagoRepository pagosVenta) {
        this.cajas = cajas;
        this.sesiones = sesiones;
        this.movimientos = movimientos;
        this.usuarios = usuarios;
        this.sucursales = sucursales;
        this.pagosVenta = pagosVenta;
    }

    public CajaResponse crearCaja(CajaRequest request, Long empresaId) {
        if (request == null || request.sucursalId() == null) throw new IllegalArgumentException("La sucursal es obligatoria");
        validarEmpresaId(empresaId);
        String codigo = texto(request.codigo(), "código", 30);
        String descripcion = texto(request.descripcion(), "descripción", 100);
        Sucursal sucursal = sucursales.findById(request.sucursalId())
                .orElseThrow(() -> new NoSuchElementException("No existe sucursal " + request.sucursalId()));
        validarSucursalEmpresa(sucursal, empresaId);
        if (!Boolean.TRUE.equals(sucursal.getActivo()) || !Boolean.TRUE.equals(sucursal.getEmpresa().getActivo()))
            throw new IllegalArgumentException("La sucursal y su empresa deben estar activas");
        if (cajas.existsBySucursal_IdSucursalAndCodigo(sucursal.getIdSucursal(), codigo))
            throw new IllegalArgumentException("Ya existe una caja con ese código en la sucursal");

        Caja caja = new Caja();
        caja.setSucursal(sucursal);
        caja.setCodigo(codigo);
        caja.setDescripcion(descripcion);
        caja.setActiva(true);
        Caja guardada = cajas.save(caja);
        return new CajaResponse(guardada.getIdCaja(), sucursal.getIdSucursal(), sucursal.getCodigo(), sucursal.getNombre(),
                Boolean.TRUE.equals(sucursal.getActivo()), guardada.getCodigo(),
                guardada.getDescripcion(), Boolean.TRUE.equals(guardada.getActiva()));
    }

    public CajaResponse actualizarCaja(Long cajaId, Long empresaId, CajaRequest request) {
        if (request == null || request.sucursalId() == null) throw new IllegalArgumentException("La sucursal es obligatoria");
        validarEmpresaId(empresaId);
        String codigo = texto(request.codigo(), "código", 30);
        String descripcion = texto(request.descripcion(), "descripción", 100);
        Caja caja = cajas.findByIdAndEmpresaForUpdate(cajaId, empresaId)
                .orElseThrow(() -> new NoSuchElementException("No existe caja " + cajaId));
        Sucursal sucursal = sucursales.findById(request.sucursalId())
                .orElseThrow(() -> new NoSuchElementException("No existe sucursal " + request.sucursalId()));
        validarSucursalEmpresa(sucursal, empresaId);
        boolean mismaSucursal = Objects.equals(sucursal.getIdSucursal(), caja.getSucursal().getIdSucursal());
        if ((!Boolean.TRUE.equals(sucursal.getActivo()) || !Boolean.TRUE.equals(sucursal.getEmpresa().getActivo())) && !mismaSucursal)
            throw new IllegalArgumentException("La nueva sucursal y su empresa deben estar activas");
        if (cajas.existsBySucursal_IdSucursalAndCodigoAndIdCajaNot(sucursal.getIdSucursal(), codigo, cajaId))
            throw new IllegalArgumentException("Ya existe una caja con ese código en la sucursal");

        caja.setSucursal(sucursal);
        caja.setCodigo(codigo);
        caja.setDescripcion(descripcion);
        return respuesta(cajas.save(caja));
    }

    public CajaResponse cambiarEstadoCaja(Long cajaId, Long empresaId, boolean activa) {
        validarEmpresaId(empresaId);
        Caja caja = cajas.findByIdAndEmpresaForUpdate(cajaId, empresaId)
                .orElseThrow(() -> new NoSuchElementException("No existe caja " + cajaId));
        if (!activa && sesiones.existsByCaja_IdCajaAndEstado(cajaId, "ABIERTA")) {
            throw new IllegalStateException("No se puede inactivar una caja con una sesión abierta");
        }
        caja.setActiva(activa);
        return respuesta(cajas.save(caja));
    }

    @Transactional(readOnly = true)
    public CajaResponse consultarCaja(Long cajaId) {
        Caja caja = cajas.findWithSucursalById(cajaId)
                .orElseThrow(() -> new NoSuchElementException("No existe caja " + cajaId));
        return respuesta(caja);
    }

    @Transactional(readOnly = true)
    public Page<CajaResponse> listarCajas(Pageable pageable, String termino, Long empresaId) {
        validarEmpresaId(empresaId);
        String filtro = termino == null || termino.isBlank() ? null : "%" + termino.trim().toLowerCase() + "%";
        return cajas.buscarPorEmpresa(empresaId, filtro, pageable).map(this::respuesta);
    }

    public CajaSesionResponse abrirSesion(AperturaCajaRequest request, Long actorId) {
        if (request == null || request.cajaId() == null) throw new IllegalArgumentException("La caja es obligatoria");
        BigDecimal inicial = dinero(request.saldoInicial());
        if (inicial.signum() < 0) throw new IllegalArgumentException("El saldo inicial no puede ser negativo");
        Usuario actor = usuario(actorId);
        Caja caja = cajas.findByIdForUpdate(request.cajaId())
                .orElseThrow(() -> new NoSuchElementException("No existe caja " + request.cajaId()));
        autorizar(actor, caja.getSucursal().getEmpresa().getIdEmpresa());
        if (!Boolean.TRUE.equals(caja.getActiva())) throw new IllegalArgumentException("La caja está inactiva");

        Optional<CajaSesion> abiertaCaja = sesiones.findFirstByCaja_IdCajaAndEstadoOrderByFechaAperturaDesc(caja.getIdCaja(), "ABIERTA");
        if (abiertaCaja.isPresent()) {
            CajaSesion previa = abiertaCaja.get();
            if (esPendienteCierreDiaAnterior(previa)) {
                throw new IllegalStateException("La caja " + caja.getCodigo() + " tiene una sesión abierta del "
                        + previa.getFechaApertura().toLocalDate()
                        + " pendiente de cierre. Debes reportar el cierre del día anterior antes de abrir una nueva sesión.");
            }
            throw new IllegalStateException("La caja ya tiene una sesión abierta");
        }

        List<CajaSesion> abiertasUsuario = sesiones.findAbiertasPorUsuario(actor.getIdUsuario(), "ABIERTA");
        for (CajaSesion abiertaUsuario : abiertasUsuario) {
            if (esPendienteCierreDiaAnterior(abiertaUsuario)) {
                throw new IllegalStateException("Tienes una sesión abierta en la caja " + abiertaUsuario.getCaja().getCodigo()
                        + " del " + abiertaUsuario.getFechaApertura().toLocalDate()
                        + " pendiente de cierre. Debes reportar el cierre del día anterior antes de abrir una nueva caja.");
            }
            throw new IllegalStateException("Ya tienes una sesión de caja abierta en la caja "
                    + abiertaUsuario.getCaja().getCodigo()
                    + ". Debes cerrarla antes de abrir otra caja.");
        }

        CajaSesion sesion = new CajaSesion();
        sesion.setCaja(caja); sesion.setUsuarioApertura(actor); sesion.setFechaApertura(LocalDateTime.now());
        sesion.setSaldoInicial(inicial); sesion.setEstado("ABIERTA");
        sesiones.saveAndFlush(sesion);
        if (inicial.signum() > 0) crearMovimiento(sesion, "APERTURA", "Saldo inicial de caja", inicial,
                "ENTRADA", null, null, null, actor);
        return respuesta(sesion);
    }

    @Transactional(readOnly = true)
    public CajaSesionResponse consultarSesionAbiertaActual(Long actorId) {
        Usuario actor = usuario(actorId);
        List<CajaSesion> delUsuario = sesiones.findAbiertasPorUsuario(actor.getIdUsuario(), "ABIERTA");
        if (!delUsuario.isEmpty()) {
            return respuesta(delUsuario.get(0));
        }
        throw new NoSuchElementException("No hay una sesión de caja abierta actualmente");
    }

    public static boolean esPendienteCierreDiaAnterior(CajaSesion sesion) {
        return sesion != null
                && "ABIERTA".equals(sesion.getEstado())
                && sesion.getFechaApertura() != null
                && sesion.getFechaApertura().toLocalDate().isBefore(LocalDate.now());
    }

    @Transactional(readOnly = true)
    public CajaSesionResponse consultarSesionAbiertaCaja(Long cajaId, Long actorId) {
        Usuario actor = usuario(actorId);
        Caja caja = cajas.findById(cajaId)
                .orElseThrow(() -> new NoSuchElementException("No existe caja " + cajaId));
        autorizar(actor, caja.getSucursal().getEmpresa().getIdEmpresa());
        CajaSesion sesion = sesiones.findFirstByCaja_IdCajaAndEstadoOrderByFechaAperturaDesc(cajaId, "ABIERTA")
                .orElseThrow(() -> new NoSuchElementException("La caja no tiene una sesión abierta"));
        if (!Objects.equals(sesion.getUsuarioApertura().getIdUsuario(), actor.getIdUsuario())) {
            throw new IllegalStateException("La caja tiene una sesión abierta por otro usuario");
        }
        return respuesta(sesion);
    }

    public CajaSesionResponse cerrarSesion(Long sesionId, CierreCajaRequest request, Long actorId) {
        if (request == null || request.efectivoContado() == null) throw new IllegalArgumentException("El efectivo contado es obligatorio");
        BigDecimal contado = dinero(request.efectivoContado());
        if (contado.signum() < 0) throw new IllegalArgumentException("El efectivo contado no puede ser negativo");
        Usuario actor = usuario(actorId);
        CajaSesion sesion = sesionBloqueada(sesionId);
        autorizar(actor, sesion.getCaja().getSucursal().getEmpresa().getIdEmpresa());
        validarAbierta(sesion);
        BigDecimal esperado = dinero(sesion.getSaldoInicial().add(movimientos.calcularNetoSesion(sesionId)));
        sesion.setEfectivoEsperado(esperado); sesion.setEfectivoContado(contado);
        sesion.setDiferencia(dinero(contado.subtract(esperado))); sesion.setUsuarioCierre(actor);
        sesion.setFechaCierre(LocalDateTime.now()); sesion.setEstado("CERRADA");
        sesiones.saveAndFlush(sesion);
        if (contado.signum() > 0) {
            crearMovimiento(sesion, "CIERRE", "Cierre y arqueo de caja", contado,
                    "SALIDA", null, null, null, actor);
        }
        return respuesta(sesion);
    }

    public MovimientoCajaResponse registrarMovimiento(Long sesionId, MovimientoCajaRequest request, Long actorId) {
        if (request == null) throw new IllegalArgumentException("El movimiento es obligatorio");
        String tipo = texto(request.tipo(), "tipo", 30).toUpperCase();
        if (!tipo.equals("INGRESO") && !tipo.equals("EGRESO") && !tipo.equals("RETIRO"))
            throw new IllegalArgumentException("Tipo permitido: INGRESO, EGRESO o RETIRO");
        String concepto = texto(request.concepto(), "concepto", 150);
        if (request.referencia() != null && request.referencia().length() > 120) throw new IllegalArgumentException("La referencia supera 120 caracteres");
        BigDecimal valor = dinero(request.valor());
        if (valor.signum() <= 0) throw new IllegalArgumentException("El valor debe ser positivo");
        Usuario actor = usuario(actorId);
        CajaSesion sesion = sesionBloqueada(sesionId);
        autorizar(actor, sesion.getCaja().getSucursal().getEmpresa().getIdEmpresa());
        validarAbierta(sesion);
        validarNoRequiereCierreAnterior(sesion);
        String naturaleza = tipo.equals("INGRESO") ? "ENTRADA" : "SALIDA";
        if (naturaleza.equals("SALIDA")) validarEfectivoDisponible(sesion, valor);
        return respuesta(crearMovimiento(sesion, tipo, concepto, valor, naturaleza, null, null, request.referencia(), actor));
    }

    /** Registra los movimientos de efectivo creados por otros flujos de dominio, como pagos, devoluciones o gastos. */
    public MovimientoCajaResponse registrarMovimientoVinculado(Long sesionId, String tipo, String concepto,
                                                                BigDecimal valor, String documentoTipo,
                                                                Long documentoId, String referencia, Long actorId) {
        if (!"VENTA_EFECTIVO".equals(tipo) && !"DEVOLUCION".equals(tipo)
                && !"EGRESO".equals(tipo) && !"INGRESO".equals(tipo))
            throw new IllegalArgumentException("Tipo de movimiento vinculado no permitido");
        if (documentoTipo == null || documentoTipo.isBlank() || documentoTipo.length() > 40)
            throw new IllegalArgumentException("El tipo de documento es obligatorio");
        if (referencia != null && referencia.length() > 120) throw new IllegalArgumentException("La referencia supera 120 caracteres");
        BigDecimal monto = dinero(valor);
        if (monto.signum() <= 0) throw new IllegalArgumentException("El valor debe ser positivo");
        Usuario actor = usuario(actorId);
        CajaSesion sesion = sesionBloqueada(sesionId);
        autorizar(actor, sesion.getCaja().getSucursal().getEmpresa().getIdEmpresa());
        validarAbierta(sesion);
        validarNoRequiereCierreAnterior(sesion);
        String naturaleza = ("VENTA_EFECTIVO".equals(tipo) || "INGRESO".equals(tipo)) ? "ENTRADA" : "SALIDA";
        if (naturaleza.equals("SALIDA")) validarEfectivoDisponible(sesion, monto);
        return respuesta(crearMovimiento(sesion, tipo, texto(concepto, "concepto", 150), monto,
                naturaleza, documentoTipo, documentoId, referencia, actor));
    }

    @Transactional(readOnly = true)
    public Page<CajaSesionResponse> listarSesiones(Long cajaId, Pageable pageable, Long actorId) {
        Usuario actor = usuario(actorId);
        Caja caja = cajas.findById(cajaId).orElseThrow(() -> new NoSuchElementException("No existe caja " + cajaId));
        autorizar(actor, caja.getSucursal().getEmpresa().getIdEmpresa());
        return sesiones.findAllByCaja_IdCajaOrderByFechaAperturaDesc(cajaId, pageable).map(this::respuesta);
    }

    @Transactional(readOnly = true)
    public Page<MovimientoCajaResponse> listarMovimientos(Long sesionId, Pageable pageable, Long actorId) {
        Usuario actor = usuario(actorId);
        CajaSesion sesion = sesiones.findById(sesionId).orElseThrow(() -> new NoSuchElementException("No existe sesión " + sesionId));
        autorizar(actor, sesion.getCaja().getSucursal().getEmpresa().getIdEmpresa());
        return movimientos.findAllByCajaSesion_IdCajaSesionOrderByFechaMovimientoDesc(sesionId, pageable).map(this::respuesta);
    }

    @Transactional(readOnly = true)
    public CajaSesionResponse consultarSesion(Long sesionId, Long actorId) {
        Usuario actor = usuario(actorId);
        CajaSesion sesion = sesiones.findById(sesionId).orElseThrow(() -> new NoSuchElementException("No existe sesión " + sesionId));
        autorizar(actor, sesion.getCaja().getSucursal().getEmpresa().getIdEmpresa());
        return respuesta(sesion);
    }

    @Transactional(readOnly = true)
    public ResumenSesionCajaResponse resumirSesion(Long sesionId, Long actorId) {
        Usuario actor = usuario(actorId);
        CajaSesion sesion = sesiones.findById(sesionId)
                .orElseThrow(() -> new NoSuchElementException("No existe sesión " + sesionId));
        autorizar(actor, sesion.getCaja().getSucursal().getEmpresa().getIdEmpresa());

        BigDecimal saldoInicial = dinero(sesion.getSaldoInicial());
        BigDecimal neto = dinero(movimientos.calcularNetoSesion(sesionId));
        BigDecimal efectivoEsperado = "CERRADA".equals(sesion.getEstado()) && sesion.getEfectivoEsperado() != null
                ? dinero(sesion.getEfectivoEsperado())
                : dinero(saldoInicial.add(neto));

        List<Object[]> filas = pagosVenta.resumirConfirmadosPorSesion(sesionId);
        List<ResumenMedioPagoResponse> desglose = filas.stream()
                .map(row -> new ResumenMedioPagoResponse(
                        String.valueOf(row[0]),
                        String.valueOf(row[1]),
                        ((Number) row[2]).longValue(),
                        dinero((BigDecimal) row[3])))
                .toList();
        BigDecimal totalVentas = dinero(desglose.stream()
                .map(ResumenMedioPagoResponse::total)
                .reduce(ZERO, BigDecimal::add));
        long cantidadVentas = pagosVenta.contarVentasPagadasPorSesion(sesionId);

        return new ResumenSesionCajaResponse(
                sesionId,
                saldoInicial,
                efectivoEsperado,
                totalVentas,
                cantidadVentas,
                desglose);
    }

    private CajaMovimiento crearMovimiento(CajaSesion sesion, String tipo, String concepto, BigDecimal valor,
                                           String naturaleza, String documentoTipo, Long documentoId,
                                           String referencia, Usuario actor) {
        CajaMovimiento movimiento = new CajaMovimiento(); movimiento.setCajaSesion(sesion); movimiento.setTipo(tipo);
        movimiento.setConcepto(concepto); movimiento.setValor(dinero(valor)); movimiento.setNaturaleza(naturaleza);
        movimiento.setDocumentoTipo(documentoTipo); movimiento.setDocumentoId(documentoId);
        movimiento.setReferencia(referencia); movimiento.setUsuario(actor); movimiento.setFechaMovimiento(LocalDateTime.now());
        return movimientos.save(movimiento);
    }

    private void validarEfectivoDisponible(CajaSesion sesion, BigDecimal monto) {
        BigDecimal disponible = dinero(sesion.getSaldoInicial().add(movimientos.calcularNetoSesion(sesion.getIdCajaSesion())));
        if (disponible.compareTo(monto) < 0) throw new IllegalArgumentException("El egreso supera el efectivo disponible (" + disponible + ")");
    }
    private CajaSesion sesionBloqueada(Long id) {
        return sesiones.findByIdForUpdate(id).orElseThrow(() -> new NoSuchElementException("No existe sesión " + id));
    }
    private void validarAbierta(CajaSesion sesion) {
        if (!"ABIERTA".equals(sesion.getEstado())) throw new IllegalStateException("La sesión de caja no está abierta");
    }
    private void validarNoRequiereCierreAnterior(CajaSesion sesion) {
        if (esPendienteCierreDiaAnterior(sesion)) {
            throw new IllegalStateException("La sesión de caja #" + sesion.getIdCajaSesion()
                    + " fue abierta el " + sesion.getFechaApertura().toLocalDate()
                    + " y requiere reportar el cierre del día anterior antes de operar.");
        }
    }
    private Usuario usuario(Long id) {
        if (id == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario usuario = usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id));
        if (!Boolean.TRUE.equals(usuario.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return usuario;
    }
    private void autorizar(Usuario usuario, Long empresaId) {
        if (!Objects.equals(usuario.getEmpresa().getIdEmpresa(), empresaId))
            throw new AccessDeniedException("El usuario no pertenece a la empresa de la caja");
    }
    private void validarEmpresaId(Long empresaId) {
        if (empresaId == null || empresaId <= 0)
            throw new IllegalArgumentException("El id de empresa es obligatorio y debe ser positivo");
    }
    private void validarSucursalEmpresa(Sucursal sucursal, Long empresaId) {
        if (!Objects.equals(sucursal.getEmpresa().getIdEmpresa(), empresaId))
            throw new AccessDeniedException("La sucursal no pertenece a la empresa indicada");
    }
    private CajaSesionResponse respuesta(CajaSesion s) {
        return new CajaSesionResponse(s.getIdCajaSesion(), s.getCaja().getIdCaja(), s.getCaja().getCodigo(),
                s.getCaja().getSucursal().getIdSucursal(), s.getEstado(), s.getFechaApertura(), s.getFechaCierre(),
                s.getSaldoInicial(), s.getEfectivoEsperado(), s.getEfectivoContado(), s.getDiferencia(),
                esPendienteCierreDiaAnterior(s));
    }
    private CajaResponse respuesta(Caja caja) {
        return new CajaResponse(caja.getIdCaja(), caja.getSucursal().getIdSucursal(), caja.getSucursal().getCodigo(),
                caja.getSucursal().getNombre(), Boolean.TRUE.equals(caja.getSucursal().getActivo()), caja.getCodigo(),
                caja.getDescripcion(), Boolean.TRUE.equals(caja.getActiva()));
    }
    private MovimientoCajaResponse respuesta(CajaMovimiento m) {
        return new MovimientoCajaResponse(m.getIdCajaMovimiento(), m.getCajaSesion().getIdCajaSesion(), m.getTipo(),
                m.getConcepto(), m.getValor(), m.getNaturaleza(), m.getReferencia(), m.getDocumentoTipo(),
                m.getDocumentoId(), m.getFechaMovimiento());
    }
    private BigDecimal dinero(BigDecimal n) { return n == null ? ZERO : n.setScale(2, java.math.RoundingMode.HALF_UP); }
    private String texto(String s, String campo, int max) {
        if (s == null || s.isBlank() || s.trim().length() > max) throw new IllegalArgumentException(campo + " es obligatorio (máximo " + max + " caracteres)");
        return s.trim();
    }
}
