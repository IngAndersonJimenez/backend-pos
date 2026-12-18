package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.MedioPago;
import com.codevision.pos.domain.entity.pagos.VentaPago;
import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.MedioPagoRepository;
import com.codevision.pos.domain.repository.pagos.VentaPagoRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.repository.ventas.FacturaVentaRepository;
import com.codevision.pos.domain.service.dto.caja.CajaSesionResponse;
import com.codevision.pos.domain.service.dto.pago.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

@Service
@Transactional
public class PagoVentaService {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private final VentaPagoRepository pagos;
    private final FacturaVentaRepository facturas;
    private final DetalleFacturaVentaRepository detalles;
    private final MedioPagoRepository medios;
    private final UsuarioRepository usuarios;
    private final CajaService cajaService;
    private final InventarioService inventarioService;

    public PagoVentaService(VentaPagoRepository pagos, FacturaVentaRepository facturas,
                            DetalleFacturaVentaRepository detalles, MedioPagoRepository medios,
                            UsuarioRepository usuarios, CajaService cajaService, InventarioService inventarioService) {
        this.pagos = pagos; this.facturas = facturas; this.detalles = detalles; this.medios = medios;
        this.usuarios = usuarios; this.cajaService = cajaService; this.inventarioService = inventarioService;
    }

    public PagoVentaResponse registrar(RegistrarPagoVentaRequest request, Long actorId) {
        if (request == null || request.ventaId() == null || request.medioPagoId() == null)
            throw new IllegalArgumentException("Venta y medio de pago son obligatorios");
        BigDecimal valor = dinero(request.valor());
        if (valor.signum() <= 0) throw new IllegalArgumentException("El valor del pago debe ser positivo");
        validarReferencia(request.referencia());
        Usuario actor = usuario(actorId);
        FacturaVenta factura = facturaBloqueada(request.ventaId());
        autorizar(actor, factura);
        validarVentaAbierta(factura);
        MedioPago medio = medios.findById(request.medioPagoId())
                .orElseThrow(() -> new NoSuchElementException("No existe medio de pago " + request.medioPagoId()));
        if (!Boolean.TRUE.equals(medio.getActivo())) throw new IllegalArgumentException("El medio de pago está inactivo");
        validarReferenciaRequerida(medio, request.referencia());
        BigDecimal vigente = pagos.sumarVigentes(factura.getIdFacturaVenta());
        if (dinero(vigente.add(valor)).compareTo(dinero(factura.getTotal())) > 0)
            throw new IllegalArgumentException("Los pagos registrados superan el total pendiente de la venta");

        VentaPago pago = new VentaPago(); pago.setFacturaVenta(factura); pago.setMedioPago(medio);
        pago.setValor(valor); pago.setReferencia(limpiar(request.referencia()));
        pago.setFechaPago(LocalDateTime.now()); pago.setEstado("REGISTRADO");
        return respuesta(pagos.save(pago));
    }

    public PagoVentaResponse confirmar(Long pagoId, Long cajaSesionId, Long actorId) {
        Usuario actor = usuario(actorId);
        VentaPago pago = pagoBloqueado(pagoId);
        FacturaVenta factura = facturaBloqueada(pago.getFacturaVenta().getIdFacturaVenta());
        autorizar(actor, factura); validarVentaAbierta(factura);
        if (!"REGISTRADO".equals(pago.getEstado())) throw new IllegalStateException("Solo se pueden confirmar pagos registrados");
        BigDecimal confirmado = dinero(pagos.sumarConfirmados(factura.getIdFacturaVenta()).add(pago.getValor()));
        if (confirmado.compareTo(dinero(factura.getTotal())) > 0)
            throw new IllegalStateException("La confirmación supera el total de la venta");

        if (esEfectivo(pago.getMedioPago())) {
            if (cajaSesionId == null) throw new IllegalArgumentException("Se requiere una sesión de caja para confirmar efectivo");
            CajaSesionResponse sesion = cajaService.consultarSesion(cajaSesionId, actorId);
            if (!Objects.equals(sesion.sucursalId(), factura.getBodega().getSucursal().getIdSucursal()))
                throw new IllegalArgumentException("La sesión de caja debe pertenecer a la sucursal de la venta");
            cajaService.registrarMovimientoVinculado(cajaSesionId, "VENTA_EFECTIVO",
                    "Pago de venta " + factura.getConsecutivo(), pago.getValor(), "VENTA",
                    factura.getIdFacturaVenta(), pago.getReferencia(), actorId);
        }
        pago.setEstado("CONFIRMADO");
        if (confirmado.compareTo(dinero(factura.getTotal())) == 0) {
            List<DetalleFacturaVenta> lineas = new ArrayList<>(
                    detalles.findAllByFacturaVenta_IdFacturaVenta(factura.getIdFacturaVenta()));
            lineas.sort(Comparator.comparing(d -> d.getProducto().getIdProducto()));
            for (DetalleFacturaVenta linea : lineas) {
                inventarioService.registrarSalidaVenta(linea, actorId);
            }
            factura.setEstado("PAGADA");
        }
        return respuesta(pago);
    }

    public PagoVentaResponse rechazar(Long pagoId, Long actorId) {
        Usuario actor = usuario(actorId);
        VentaPago pago = pagoBloqueado(pagoId);
        FacturaVenta factura = facturaBloqueada(pago.getFacturaVenta().getIdFacturaVenta());
        autorizar(actor, factura); validarVentaAbierta(factura);
        if (!"REGISTRADO".equals(pago.getEstado())) throw new IllegalStateException("Solo se pueden rechazar pagos registrados");
        pago.setEstado("RECHAZADO");
        return respuesta(pago);
    }

    public PagoVentaResponse reversar(Long pagoId, Long cajaSesionId, Long actorId) {
        Usuario actor = usuario(actorId);
        VentaPago pago = pagoBloqueado(pagoId);
        FacturaVenta factura = facturaBloqueada(pago.getFacturaVenta().getIdFacturaVenta());
        autorizar(actor, factura); validarVentaAbierta(factura);
        if (!"REGISTRADO".equals(pago.getEstado()) && !"CONFIRMADO".equals(pago.getEstado()))
            throw new IllegalStateException("El pago no está en un estado que permita reversión");
        if ("CONFIRMADO".equals(pago.getEstado()) && esEfectivo(pago.getMedioPago())) {
            if (cajaSesionId == null) throw new IllegalArgumentException("Se requiere una sesión de caja abierta para devolver el efectivo");
            CajaSesionResponse sesion = cajaService.consultarSesion(cajaSesionId, actorId);
            if (!Objects.equals(sesion.sucursalId(), factura.getBodega().getSucursal().getIdSucursal()))
                throw new IllegalArgumentException("La sesión de caja debe pertenecer a la sucursal de la venta");
            cajaService.registrarMovimientoVinculado(cajaSesionId, "DEVOLUCION",
                    "Reversión de pago de venta " + factura.getConsecutivo(), pago.getValor(), "VENTA",
                    factura.getIdFacturaVenta(), pago.getReferencia(), actorId);
        }
        pago.setEstado("REVERSADO");
        return respuesta(pago);
    }

    @Transactional(readOnly = true)
    public PagoVentaResponse consultar(Long pagoId, Long actorId) {
        Usuario actor = usuario(actorId);
        VentaPago pago = pagos.findById(pagoId).orElseThrow(() -> new NoSuchElementException("No existe pago " + pagoId));
        autorizar(actor, pago.getFacturaVenta());
        return respuesta(pago);
    }

    @Transactional(readOnly = true)
    public Page<PagoVentaResponse> listarPorVenta(Long ventaId, Pageable pageable, Long actorId) {
        Usuario actor = usuario(actorId);
        FacturaVenta factura = facturas.findById(ventaId).orElseThrow(() -> new NoSuchElementException("No existe venta " + ventaId));
        autorizar(actor, factura);
        return pagos.findAllByFacturaVenta_IdFacturaVentaOrderByFechaPagoDesc(ventaId, pageable).map(this::respuesta);
    }

    private FacturaVenta facturaBloqueada(Long id) {
        return facturas.findByIdForUpdate(id).orElseThrow(() -> new NoSuchElementException("No existe venta " + id));
    }
    private VentaPago pagoBloqueado(Long id) {
        return pagos.findByIdForUpdate(id).orElseThrow(() -> new NoSuchElementException("No existe pago " + id));
    }
    private void validarVentaAbierta(FacturaVenta factura) {
        if (!"BORRADOR".equals(factura.getEstado()))
            throw new IllegalStateException("Solo se administran pagos de ventas BORRADOR; una venta pagada se ajusta mediante devolución");
    }
    private Usuario usuario(Long id) {
        if (id == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario usuario = usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id));
        if (!Boolean.TRUE.equals(usuario.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return usuario;
    }
    private void autorizar(Usuario actor, FacturaVenta factura) {
        if (!Objects.equals(actor.getEmpresa().getIdEmpresa(), factura.getBodega().getSucursal().getEmpresa().getIdEmpresa()))
            throw new AccessDeniedException("El usuario no puede administrar pagos de otra empresa");
    }
    private boolean esEfectivo(MedioPago medio) { return "EFECTIVO".equalsIgnoreCase(medio.getCodigo()); }
    private void validarReferenciaRequerida(MedioPago medio, String referencia) {
        if (Boolean.TRUE.equals(medio.getRequiereReferencia()) && (referencia == null || referencia.isBlank()))
            throw new IllegalArgumentException("El medio " + medio.getCodigo() + " requiere referencia");
    }
    private void validarReferencia(String referencia) {
        if (referencia != null && referencia.trim().length() > 120) throw new IllegalArgumentException("La referencia supera 120 caracteres");
    }
    private String limpiar(String valor) { return valor == null || valor.isBlank() ? null : valor.trim(); }
    private BigDecimal dinero(BigDecimal valor) { return valor == null ? ZERO : valor.setScale(2, RoundingMode.HALF_UP); }
    private PagoVentaResponse respuesta(VentaPago p) {
        FacturaVenta f = p.getFacturaVenta(); MedioPago m = p.getMedioPago();
        return new PagoVentaResponse(p.getIdVentaPago(), f.getIdFacturaVenta(), f.getConsecutivo(), m.getIdMedioPago(),
                m.getCodigo(), p.getValor(), p.getReferencia(), p.getFechaPago(), p.getEstado());
    }
}
