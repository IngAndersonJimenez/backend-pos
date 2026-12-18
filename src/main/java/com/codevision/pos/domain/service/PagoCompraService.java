package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.CuentaPorPagar;
import com.codevision.pos.domain.entity.pagos.MedioPago;
import com.codevision.pos.domain.entity.pagos.PagoCompra;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.CuentaPorPagarRepository;
import com.codevision.pos.domain.repository.pagos.MedioPagoRepository;
import com.codevision.pos.domain.repository.pagos.PagoCompraRepository;
import com.codevision.pos.domain.service.dto.pagocompra.PagoCompraResponse;
import com.codevision.pos.domain.service.dto.pagocompra.RegistrarPagoCompraRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.NoSuchElementException;
import java.util.Objects;

@Service
@Transactional
public class PagoCompraService {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private final PagoCompraRepository pagos;
    private final CuentaPorPagarRepository cuentas;
    private final MedioPagoRepository medios;
    private final UsuarioRepository usuarios;

    public PagoCompraService(PagoCompraRepository pagos, CuentaPorPagarRepository cuentas,
                             MedioPagoRepository medios, UsuarioRepository usuarios) {
        this.pagos = pagos; this.cuentas = cuentas; this.medios = medios; this.usuarios = usuarios;
    }

    /** Registra y aplica un pago confirmado de forma atómica sobre el saldo de la cuenta. */
    public PagoCompraResponse registrar(RegistrarPagoCompraRequest request, Long actorId) {
        if (request == null || request.cuentaPorPagarId() == null || request.medioPagoId() == null)
            throw new IllegalArgumentException("La cuenta por pagar y el medio de pago son obligatorios");
        BigDecimal valor = dinero(request.valorPagado());
        if (valor.signum() <= 0) throw new IllegalArgumentException("El valor pagado debe ser mayor que cero");
        validarReferencia(request.referencia());
        Usuario actor = usuario(actorId);
        CuentaPorPagar cuenta = cuentaBloqueada(request.cuentaPorPagarId());
        autorizar(actor, cuenta);
        validarCuentaAbierta(cuenta);
        if (valor.compareTo(dinero(cuenta.getSaldoPendiente())) > 0)
            throw new IllegalArgumentException("El pago supera el saldo pendiente de la cuenta");
        MedioPago medio = medios.findById(request.medioPagoId())
                .orElseThrow(() -> new NoSuchElementException("No existe medio de pago " + request.medioPagoId()));
        if (!Boolean.TRUE.equals(medio.getActivo())) throw new IllegalArgumentException("El medio de pago está inactivo");
        if (Boolean.TRUE.equals(medio.getRequiereReferencia()) && (request.referencia() == null || request.referencia().isBlank()))
            throw new IllegalArgumentException("El medio " + medio.getCodigo() + " requiere referencia");

        PagoCompra pago = new PagoCompra(); pago.setCuentaPorPagar(cuenta); pago.setMedioPago(medio);
        pago.setValorPagado(valor); pago.setFechaPago(LocalDateTime.now()); pago.setReferencia(limpiar(request.referencia()));
        pago.setEstado("CONFIRMADO"); pago.setUsuario(actor);
        cuenta.setSaldoPendiente(dinero(cuenta.getSaldoPendiente().subtract(valor)));
        actualizarEstadoCuenta(cuenta);
        return respuesta(pagos.save(pago));
    }

    public PagoCompraResponse reversar(Long pagoId, Long actorId) {
        Usuario actor = usuario(actorId);
        PagoCompra pago = pagos.findByIdForUpdate(pagoId)
                .orElseThrow(() -> new NoSuchElementException("No existe pago de compra " + pagoId));
        CuentaPorPagar cuenta = cuentaBloqueada(pago.getCuentaPorPagar().getIdCuentaPorPagar());
        autorizar(actor, cuenta);
        if (!"CONFIRMADO".equals(pago.getEstado())) throw new IllegalStateException("Solo se pueden reversar pagos confirmados");
        if ("ANULADA".equals(cuenta.getEstado())) throw new IllegalStateException("No se puede reversar un pago de una cuenta anulada");
        BigDecimal nuevoSaldo = dinero(cuenta.getSaldoPendiente().add(pago.getValorPagado()));
        if (nuevoSaldo.compareTo(dinero(cuenta.getValorOriginal())) > 0)
            throw new IllegalStateException("La reversión excede el valor original de la cuenta");
        cuenta.setSaldoPendiente(nuevoSaldo); actualizarEstadoCuenta(cuenta);
        pago.setEstado("REVERSADO");
        return respuesta(pago);
    }

    @Transactional(readOnly = true)
    public PagoCompraResponse consultar(Long pagoId, Long actorId) {
        Usuario actor = usuario(actorId);
        PagoCompra pago = pagos.findById(pagoId).orElseThrow(() -> new NoSuchElementException("No existe pago de compra " + pagoId));
        autorizar(actor, pago.getCuentaPorPagar());
        return respuesta(pago);
    }

    @Transactional(readOnly = true)
    public Page<PagoCompraResponse> listarPorCuenta(Long cuentaId, Pageable pageable, Long actorId) {
        CuentaPorPagar cuenta = cuentas.findById(cuentaId)
                .orElseThrow(() -> new NoSuchElementException("No existe cuenta por pagar " + cuentaId));
        autorizar(usuario(actorId), cuenta);
        return pagos.findAllByCuentaPorPagar_IdCuentaPorPagarOrderByFechaPagoDesc(cuentaId, pageable).map(this::respuesta);
    }

    private CuentaPorPagar cuentaBloqueada(Long id) {
        return cuentas.findByIdForUpdate(id).orElseThrow(() -> new NoSuchElementException("No existe cuenta por pagar " + id));
    }
    private void validarCuentaAbierta(CuentaPorPagar c) {
        if ("ANULADA".equals(c.getEstado())) throw new IllegalStateException("La cuenta por pagar está anulada");
        if (c.getSaldoPendiente() == null || c.getSaldoPendiente().signum() <= 0 || "PAGADA".equals(c.getEstado()))
            throw new IllegalStateException("La cuenta por pagar ya está saldada");
    }
    private void actualizarEstadoCuenta(CuentaPorPagar c) {
        if (c.getSaldoPendiente().signum() == 0) c.setEstado("PAGADA");
        else if (c.getFechaVencimiento().isBefore(LocalDate.now())) c.setEstado("VENCIDA");
        else c.setEstado("PENDIENTE");
    }
    private Usuario usuario(Long id) {
        if (id == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario u = usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id));
        if (!Boolean.TRUE.equals(u.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return u;
    }
    private void autorizar(Usuario u, CuentaPorPagar cuenta) {
        autorizar(u, cuenta.getFacturaCompra().getEmpresa().getIdEmpresa());
    }
    private void autorizar(Usuario u, Long empresaId) {
        if (!Objects.equals(u.getEmpresa().getIdEmpresa(), empresaId))
            throw new AccessDeniedException("El usuario no puede operar cuentas de otra empresa");
    }
    private void validarReferencia(String referencia) {
        if (referencia != null && referencia.trim().length() > 120) throw new IllegalArgumentException("La referencia supera 120 caracteres");
    }
    private String limpiar(String s) { return s == null || s.isBlank() ? null : s.trim(); }
    private BigDecimal dinero(BigDecimal n) { return n == null ? ZERO : n.setScale(2, RoundingMode.HALF_UP); }
    private PagoCompraResponse respuesta(PagoCompra p) {
        CuentaPorPagar c = p.getCuentaPorPagar();
        return new PagoCompraResponse(p.getIdPagoCompra(), c.getIdCuentaPorPagar(), c.getFacturaCompra().getIdFacturaCompra(),
                c.getFacturaCompra().getNumeroFactura(), p.getMedioPago().getIdMedioPago(), p.getMedioPago().getCodigo(),
                p.getValorPagado(), p.getFechaPago(), p.getReferencia(), p.getEstado(),
                p.getUsuario() == null ? null : p.getUsuario().getIdUsuario());
    }
}
