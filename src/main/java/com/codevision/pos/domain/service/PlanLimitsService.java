package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.repository.caja.CajaRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Collection;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * Valida en servidor los cupos máximos de sucursales, bodegas y cajas del plan activo
 * consultando pos-subscription-service fuera de cualquier transacción de base de datos.
 */
@Service
public class PlanLimitsService {
    private static final Logger log = LoggerFactory.getLogger(PlanLimitsService.class);

    private final RestClient restClient;
    private final SucursalRepository sucursales;
    private final BodegaRepository bodegas;
    private final CajaRepository cajas;
    private final String subscriptionServiceUrl;
    private final boolean limitsEnabled;

    public PlanLimitsService(RestClient restClient,
                             SucursalRepository sucursales,
                             BodegaRepository bodegas,
                             CajaRepository cajas,
                             @Value("${subscription.service-url:http://subscription-service.backend:8095}") String subscriptionServiceUrl,
                             @Value("${subscription.limits.enabled:true}") boolean limitsEnabled) {
        this.restClient = restClient;
        this.sucursales = sucursales;
        this.bodegas = bodegas;
        this.cajas = cajas;
        this.subscriptionServiceUrl = subscriptionServiceUrl.endsWith("/")
                ? subscriptionServiceUrl.substring(0, subscriptionServiceUrl.length() - 1)
                : subscriptionServiceUrl;
        this.limitsEnabled = limitsEnabled;
    }

    public void validarCreacionSucursal(Jwt jwt, Long empresaId) {
        if (!limitsEnabled) return;
        validarEmpresaId(empresaId);
        PlanQuota quota = consultarCuposPlanActivo(jwt, empresaId);
        if (quota.maxBranches() == null) return;
        long actuales = sucursales.countByEmpresa_IdEmpresa(empresaId);
        if (actuales >= quota.maxBranches()) {
            throw limiteExcedido(quota.planName(), quota.maxBranches(),
                    quota.maxBranches() == 1 ? "sucursal" : "sucursales");
        }
    }

    public void validarCreacionBodega(Jwt jwt, Long sucursalId) {
        if (!limitsEnabled) return;
        if (sucursalId == null || sucursalId <= 0) {
            throw new IllegalArgumentException("La sucursal es obligatoria");
        }
        Sucursal sucursal = sucursales.findWithEmpresaById(sucursalId)
                .orElseThrow(() -> new NoSuchElementException("No existe sucursal " + sucursalId));
        Long empresaId = sucursal.getEmpresa().getIdEmpresa();
        PlanQuota quota = consultarCuposPlanActivo(jwt, empresaId);
        if (quota.maxWarehouses() == null) return;
        long actuales = bodegas.countBySucursal_Empresa_IdEmpresa(empresaId);
        if (actuales >= quota.maxWarehouses()) {
            throw limiteExcedido(quota.planName(), quota.maxWarehouses(),
                    quota.maxWarehouses() == 1 ? "bodega" : "bodegas");
        }
    }

    public void validarCreacionCaja(Jwt jwt, Long empresaId) {
        if (!limitsEnabled) return;
        validarEmpresaId(empresaId);
        PlanQuota quota = consultarCuposPlanActivo(jwt, empresaId);
        if (quota.maxRegisters() == null) return;
        long actuales = cajas.countBySucursal_Empresa_IdEmpresa(empresaId);
        if (actuales >= quota.maxRegisters()) {
            throw limiteExcedido(quota.planName(), quota.maxRegisters(),
                    quota.maxRegisters() == 1 ? "caja" : "cajas");
        }
    }

    /**
     * Exige que el plan activo sea POS Total (no demo) para acceder a funcionalidades avanzadas
     * de compras (Sugerido de Compras y Órdenes de Compra). Debe invocarse fuera de transacciones BD.
     */
    public void validarPlanPosTotal(Jwt jwt, String funcionalidad) {
        if (!limitsEnabled) return;
        Long empresaId = extraerEmpresaIdDesdeJwt(jwt);
        PlanQuota quota = consultarCuposPlanActivo(jwt, empresaId);
        String planName = quota.planName() != null ? quota.planName().trim() : "";
        boolean esPosTotal = !quota.esPlanDemo() && "POS Total".equalsIgnoreCase(planName);
        if (!esPosTotal) {
            throw new AccessDeniedException(
                    "La funcionalidad '" + funcionalidad + "' está disponible únicamente en el plan POS Total. "
                            + "Tu plan actual es '" + (planName.isEmpty() ? "desconocido" : planName) + "'.");
        }
    }

    /**
     * Obtiene el cupo de documentos electrónicos (FE) del plan activo (fail-closed si falla la consulta).
     * Retorna null si la validación de límites está deshabilitada o el plan no define cupo.
     */
    public Long obtenerLimiteDocumentosFE(Jwt jwt, Long empresaId) {
        if (!limitsEnabled) return null;
        return consultarEstadoFacturacionPlan(jwt, empresaId).limiteDocumentosFE();
    }

    public Optional<Long> obtenerLimiteDocumentosFEOpcional(Jwt jwt, Long empresaId) {
        return consultarEstadoFacturacionPlanOpcional(jwt, empresaId)
                .map(EstadoFacturacionPlan::limiteDocumentosFE);
    }

    /**
     * Consulta en una sola llamada el cupo FE y si el usuario está en plan demo/trial (fail-closed).
     */
    public EstadoFacturacionPlan consultarEstadoFacturacionPlan(Jwt jwt, Long empresaId) {
        if (!limitsEnabled) {
            return new EstadoFacturacionPlan(null, false);
        }
        if (empresaId == null) {
            empresaId = extraerEmpresaIdDesdeJwt(jwt);
        }
        validarEmpresaId(empresaId);
        PlanQuota quota = consultarCuposPlanActivo(jwt, empresaId);
        Long limite = quota.maxElectronicDocuments() != null ? quota.maxElectronicDocuments().longValue() : null;
        return new EstadoFacturacionPlan(limite, quota.esPlanDemo());
    }

    /**
     * Variante de solo lectura para la pantalla de configuración: si subscription-service no responde
     * temporalmente, devuelve Optional.empty() para permitir visualizar la pantalla sin bloquearla.
     */
    public Optional<EstadoFacturacionPlan> consultarEstadoFacturacionPlanOpcional(Jwt jwt, Long empresaId) {
        if (!limitsEnabled) return Optional.empty();
        try {
            return Optional.of(consultarEstadoFacturacionPlan(jwt, empresaId));
        } catch (Exception ex) {
            log.warn("No se pudo consultar el estado del plan para facturación electrónica: {}",
                    ex.getMessage());
            return Optional.empty();
        }
    }

    public Long extraerEmpresaIdDesdeJwt(Jwt jwt) {
        if (jwt == null) {
            throw new AccessDeniedException("Se requiere un token autenticado");
        }
        Object raw = jwt.getClaim("identifier");
        String value = null;
        if (raw instanceof String s) {
            value = s.trim();
        } else if (raw instanceof Collection<?> values && values.size() == 1) {
            Object first = values.iterator().next();
            value = first != null ? String.valueOf(first).trim() : null;
        } else if (raw != null) {
            value = String.valueOf(raw).trim();
        }
        if (value == null || value.isBlank()) {
            throw new AccessDeniedException("El token autenticado no contiene el claim numérico 'identifier'");
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ex) {
            throw new AccessDeniedException("El claim 'identifier' del token debe ser numérico");
        }
    }

    private PlanQuota consultarCuposPlanActivo(Jwt jwt, Long empresaId) {
        if (jwt == null || jwt.getTokenValue() == null || jwt.getTokenValue().isBlank()) {
            throw new AccessDeniedException("Se requiere un token autenticado para validar los límites del plan");
        }

        SubscriptionEnvelope response;
        try {
            response = restClient.get()
                    .uri(subscriptionServiceUrl + "/api/payment-plan-users/info/user/{idUser}", empresaId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.getTokenValue())
                    .retrieve()
                    .body(SubscriptionEnvelope.class);
        } catch (Exception ex) {
            log.warn("No fue posible consultar límites de plan en subscription-service para empresaId={}: {}",
                    empresaId, ex.getMessage());
            throw new IllegalStateException("No fue posible validar los límites del plan en este momento; intenta nuevamente");
        }

        if (response == null || response.resultGeneric() == null
                || response.resultGeneric().paymentPlanUserInfoList() == null) {
            throw new AccessDeniedException("No se encontró una suscripción activa para validar los límites del plan");
        }

        return response.resultGeneric().paymentPlanUserInfoList().stream()
                .filter(item -> Boolean.TRUE.equals(item.active()))
                .findFirst()
                .map(item -> new PlanQuota(
                        item.planName() != null ? item.planName() : "actual",
                        item.maxBranches(),
                        item.maxWarehouses(),
                        item.maxRegisters(),
                        item.maxElectronicDocuments(),
                        "demo".equalsIgnoreCase(item.paymentStatus())
                                || "TRIAL".equalsIgnoreCase(item.subscriptionStatus())))
                .orElseThrow(() -> new AccessDeniedException(
                        "No se encontró una suscripción activa para validar los límites del plan"));
    }

    private IllegalStateException limiteExcedido(String planName, int max, String recurso) {
        return new IllegalStateException(
                "Tu plan " + planName + " permite máximo " + max + " " + recurso
                        + ". Actualiza tu plan para crear más.");
    }

    private void validarEmpresaId(Long empresaId) {
        if (empresaId == null || empresaId <= 0) {
            throw new IllegalArgumentException("El id de empresa es obligatorio y debe ser positivo");
        }
    }

    public record EstadoFacturacionPlan(Long limiteDocumentosFE, boolean esPlanDemo) {}

    record PlanQuota(
            String planName,
            Integer maxBranches,
            Integer maxWarehouses,
            Integer maxRegisters,
            Integer maxElectronicDocuments,
            boolean esPlanDemo
    ) {}

    record SubscriptionEnvelope(ResultMeta resultDTO, SubscriptionListWrapper resultGeneric) {}

    record ResultMeta(Integer resultCode, String resultMessage) {}

    record SubscriptionListWrapper(List<SubscriptionInfo> paymentPlanUserInfoList) {}

    record SubscriptionInfo(
            String planName,
            Boolean active,
            Integer maxBranches,
            Integer maxWarehouses,
            Integer maxRegisters,
            Integer maxElectronicDocuments,
            String paymentStatus,
            String subscriptionStatus
    ) {}
}
