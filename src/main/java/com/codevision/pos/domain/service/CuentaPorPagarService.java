package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.pagos.CuentaPorPagar;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.CuentaPorPagarRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.cuenta.CuentaPorPagarResponse;
import com.codevision.pos.domain.service.dto.cuenta.CuentaPorPagarResumenResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class CuentaPorPagarService {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final Set<String> ESTADOS_VALIDOS = Set.of("ABIERTAS", "PENDIENTE", "VENCIDA", "PAGADA", "ANULADA");
    private final CuentaPorPagarRepository cuentas;
    private final ProveedorRepository proveedores;
    private final UsuarioRepository usuarios;

    public CuentaPorPagarService(CuentaPorPagarRepository cuentas, ProveedorRepository proveedores,
                                 UsuarioRepository usuarios) {
        this.cuentas = cuentas; this.proveedores = proveedores; this.usuarios = usuarios;
    }

    public CuentaPorPagarResponse consultar(Long id, Long actorId) {
        CuentaPorPagar cuenta = cuentas.findById(id).orElseThrow(() -> new NoSuchElementException("No existe cuenta por pagar " + id));
        autorizar(usuario(actorId), cuenta.getFacturaCompra().getEmpresa().getIdEmpresa());
        return respuesta(cuenta);
    }

    public Page<CuentaPorPagarResponse> listar(Long proveedorId, String estado, String q,
                                               Pageable pageable, Long actorId) {
        Usuario actor = usuario(actorId);
        Long empresaId = actor.getEmpresa().getIdEmpresa();
        String estadoNorm = normalizarEstado(estado);
        String queryNorm = (q == null || q.isBlank()) ? null : q.trim();
        return cuentas.buscarFiltrado(empresaId, proveedorId, estadoNorm, queryNorm, LocalDate.now(), pageable)
                .map(this::respuesta);
    }

    public CuentaPorPagarResumenResponse resumen(Long actorId) {
        Usuario actor = usuario(actorId);
        Long empresaId = actor.getEmpresa().getIdEmpresa();
        LocalDate hoy = LocalDate.now();
        CuentaPorPagarRepository.ResumenProjection p = cuentas.resumenPorEmpresa(empresaId, hoy, hoy.plusDays(7));
        if (p == null) {
            return new CuentaPorPagarResumenResponse(ZERO, ZERO, 0L, 0L, 0L);
        }
        return new CuentaPorPagarResumenResponse(
                dinero(p.getTotalPendiente()),
                dinero(p.getTotalVencido()),
                p.getCuentasAbiertas() == null ? 0L : p.getCuentasAbiertas(),
                p.getCuentasVencidas() == null ? 0L : p.getCuentasVencidas(),
                p.getProximasAVencer7Dias() == null ? 0L : p.getProximasAVencer7Dias()
        );
    }

    public Page<CuentaPorPagarResponse> listarPorEmpresa(Long empresaId, Pageable pageable, Long actorId) {
        autorizar(usuario(actorId), empresaId);
        return cuentas.findAllByFacturaCompra_Empresa_IdEmpresaOrderByFechaVencimientoAsc(empresaId, pageable).map(this::respuesta);
    }

    public Page<CuentaPorPagarResponse> listarPorProveedor(Long proveedorId, Pageable pageable, Long actorId) {
        Usuario actor = usuario(actorId);
        proveedores.findById(proveedorId).orElseThrow(() -> new NoSuchElementException("No existe proveedor " + proveedorId));
        Long empresaId = actor.getEmpresa().getIdEmpresa();
        return cuentas.findAllByFacturaCompra_Empresa_IdEmpresaAndFacturaCompra_Proveedor_IdProveedorOrderByFechaVencimientoAsc(
                empresaId, proveedorId, pageable).map(this::respuesta);
    }

    public CuentaPorPagarResponse respuesta(CuentaPorPagar c) {
        String estado = c.getEstado();
        if ("PENDIENTE".equals(estado) && c.getSaldoPendiente() != null && c.getSaldoPendiente().signum() > 0
                && c.getFechaVencimiento().isBefore(LocalDate.now())) estado = "VENCIDA";
        return new CuentaPorPagarResponse(c.getIdCuentaPorPagar(), c.getFacturaCompra().getIdFacturaCompra(),
                c.getFacturaCompra().getNumeroFactura(), c.getFacturaCompra().getProveedor().getIdProveedor(),
                c.getFacturaCompra().getProveedor().getRazonSocial(), c.getFacturaCompra().getEmpresa().getIdEmpresa(),
                c.getFechaEmision(), c.getFechaVencimiento(), c.getValorOriginal(), c.getSaldoPendiente(), estado);
    }

    private String normalizarEstado(String estado) {
        if (estado == null || estado.isBlank()) return null;
        String norm = estado.trim().toUpperCase(Locale.ROOT);
        if ("TODAS".equals(norm) || "ALL".equals(norm)) return null;
        if (!ESTADOS_VALIDOS.contains(norm)) {
            throw new IllegalArgumentException("Estado de cuenta por pagar inválido: " + estado);
        }
        return norm;
    }

    private BigDecimal dinero(BigDecimal valor) {
        return valor == null ? ZERO : valor.setScale(2, RoundingMode.HALF_UP);
    }

    private Usuario usuario(Long id) {
        if (id == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario u = usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id));
        if (!Boolean.TRUE.equals(u.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return u;
    }
    private void autorizar(Usuario u, Long empresaId) {
        if (!Objects.equals(u.getEmpresa().getIdEmpresa(), empresaId))
            throw new AccessDeniedException("El usuario no pertenece a la empresa de la cuenta");
    }
}
