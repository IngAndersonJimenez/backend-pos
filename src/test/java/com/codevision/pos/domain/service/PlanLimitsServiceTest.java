package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.repository.caja.CajaRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PlanLimitsServiceTest {

    private RestClient restClient;
    private RestClient.RequestHeadersUriSpec uriSpec;
    private RestClient.RequestHeadersSpec headersSpec;
    private RestClient.ResponseSpec responseSpec;
    private SucursalRepository sucursales;
    private BodegaRepository bodegas;
    private CajaRepository cajas;
    private PlanLimitsService service;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        restClient = mock(RestClient.class);
        uriSpec = mock(RestClient.RequestHeadersUriSpec.class);
        headersSpec = mock(RestClient.RequestHeadersSpec.class);
        responseSpec = mock(RestClient.ResponseSpec.class);
        sucursales = mock(SucursalRepository.class);
        bodegas = mock(BodegaRepository.class);
        cajas = mock(CajaRepository.class);

        when(restClient.get()).thenReturn(uriSpec);
        when(uriSpec.uri(anyString(), any(Object[].class))).thenReturn(headersSpec);
        when(headersSpec.header(anyString(), anyString())).thenReturn(headersSpec);
        when(headersSpec.retrieve()).thenReturn(responseSpec);

        service = new PlanLimitsService(restClient, sucursales, bodegas, cajas, "http://subscription-service:8095", true);
    }

    @Test
    void posBasicoBloqueaSegundaSucursalBodegaYCaja() {
        stubPlan("POS Básico", 1, 1, 1);
        when(sucursales.countByEmpresa_IdEmpresa(16L)).thenReturn(1L);
        when(bodegas.countBySucursal_Empresa_IdEmpresa(16L)).thenReturn(1L);
        when(cajas.countBySucursal_Empresa_IdEmpresa(16L)).thenReturn(1L);
        when(sucursales.findWithEmpresaById(10L)).thenReturn(Optional.of(sucursalDeEmpresa(16L)));

        Jwt jwt = jwt();

        assertThatThrownBy(() -> service.validarCreacionSucursal(jwt, 16L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("POS Básico")
                .hasMessageContaining("1 sucursal");

        assertThatThrownBy(() -> service.validarCreacionBodega(jwt, 10L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("POS Básico")
                .hasMessageContaining("1 bodega");

        assertThatThrownBy(() -> service.validarCreacionCaja(jwt, 16L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("POS Básico")
                .hasMessageContaining("1 caja");
    }

    @Test
    void posMedioPermiteHastaTresCajasPeroBloqueaSegundaSucursalYBodega() {
        stubPlan("POS Medio", 1, 1, 3);
        when(sucursales.countByEmpresa_IdEmpresa(16L)).thenReturn(1L);
        when(bodegas.countBySucursal_Empresa_IdEmpresa(16L)).thenReturn(1L);
        when(sucursales.findWithEmpresaById(10L)).thenReturn(Optional.of(sucursalDeEmpresa(16L)));

        Jwt jwt = jwt();

        when(cajas.countBySucursal_Empresa_IdEmpresa(16L)).thenReturn(2L);
        assertThatCode(() -> service.validarCreacionCaja(jwt, 16L)).doesNotThrowAnyException();

        when(cajas.countBySucursal_Empresa_IdEmpresa(16L)).thenReturn(3L);
        assertThatThrownBy(() -> service.validarCreacionCaja(jwt, 16L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("3 cajas");

        assertThatThrownBy(() -> service.validarCreacionSucursal(jwt, 16L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("1 sucursal");

        assertThatThrownBy(() -> service.validarCreacionBodega(jwt, 10L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("1 bodega");
    }

    @Test
    void posTotalPermiteDosSucursalesDosBodegasYSeisCajas() {
        stubPlan("POS Total", 2, 2, 6);
        when(sucursales.findWithEmpresaById(10L)).thenReturn(Optional.of(sucursalDeEmpresa(16L)));
        Jwt jwt = jwt();

        when(sucursales.countByEmpresa_IdEmpresa(16L)).thenReturn(1L);
        when(bodegas.countBySucursal_Empresa_IdEmpresa(16L)).thenReturn(1L);
        when(cajas.countBySucursal_Empresa_IdEmpresa(16L)).thenReturn(5L);

        assertThatCode(() -> service.validarCreacionSucursal(jwt, 16L)).doesNotThrowAnyException();
        assertThatCode(() -> service.validarCreacionBodega(jwt, 10L)).doesNotThrowAnyException();
        assertThatCode(() -> service.validarCreacionCaja(jwt, 16L)).doesNotThrowAnyException();

        when(sucursales.countByEmpresa_IdEmpresa(16L)).thenReturn(2L);
        when(bodegas.countBySucursal_Empresa_IdEmpresa(16L)).thenReturn(2L);
        when(cajas.countBySucursal_Empresa_IdEmpresa(16L)).thenReturn(6L);

        assertThatThrownBy(() -> service.validarCreacionSucursal(jwt, 16L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("2 sucursales");
        assertThatThrownBy(() -> service.validarCreacionBodega(jwt, 10L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("2 bodegas");
        assertThatThrownBy(() -> service.validarCreacionCaja(jwt, 16L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("6 cajas");
    }

    @Test
    void rechazaSiNoHaySuscripcionActiva() {
        PlanLimitsService.SubscriptionInfo inactiva = new PlanLimitsService.SubscriptionInfo("POS Básico", false, 1, 1, 1, 300, "approved", "EXPIRADA");
        when(responseSpec.body(PlanLimitsService.SubscriptionEnvelope.class))
                .thenReturn(new PlanLimitsService.SubscriptionEnvelope(
                        new PlanLimitsService.ResultMeta(1, "OK"),
                        new PlanLimitsService.SubscriptionListWrapper(List.of(inactiva))));

        assertThatThrownBy(() -> service.validarCreacionCaja(jwt(), 16L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("suscripción activa");
    }

    @Test
    void detectaPlanDemoPorPaymentStatusOSubscriptionStatus() {
        stubPlan("POS Total", 2, 2, 6, 900, "demo", "TRIAL");
        Jwt jwt = Jwt.withTokenValue("mock-token")
                .header("alg", "none")
                .subject("kc-sub")
                .claim("identifier", "16")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        var estado = service.consultarEstadoFacturacionPlan(jwt, null);
        if (!estado.esPlanDemo() || !Long.valueOf(900L).equals(estado.limiteDocumentosFE())) {
            throw new AssertionError("Esperado demo=true y limite=900 pero fue " + estado);
        }
    }

    @Test
    void obtieneLimiteDocumentosFEDelPlanActivo() {
        stubPlan("POS Medio", 1, 1, 3, 600);
        Jwt jwt = Jwt.withTokenValue("mock-token")
                .header("alg", "none")
                .subject("kc-sub")
                .claim("identifier", "16")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        Long limite = service.obtenerLimiteDocumentosFE(jwt, null);
        assertThatCode(() -> {
            if (!Long.valueOf(600L).equals(limite)) {
                throw new AssertionError("Esperado 600 pero fue " + limite);
            }
        }).doesNotThrowAnyException();

        Optional<Long> opcional = service.obtenerLimiteDocumentosFEOpcional(jwt, null);
        if (opcional.isEmpty() || opcional.get() != 600L) {
            throw new AssertionError("Esperado Optional[600] pero fue " + opcional);
        }
    }

    @Test
    void noConsultaSiValidacionEstaDeshabilitada() {
        PlanLimitsService disabled = new PlanLimitsService(restClient, sucursales, bodegas, cajas, "http://sub:8095", false);
        assertThatCode(() -> disabled.validarCreacionCaja(null, 16L)).doesNotThrowAnyException();
        assertThatCode(() -> disabled.validarPlanPosTotal(null, "Sugerido de compras")).doesNotThrowAnyException();
        verifyNoInteractions(restClient);
    }

    @Test
    void validarPlanPosTotalPermiteSoloPosTotalNoDemo() {
        Jwt jwt = Jwt.withTokenValue("mock-token")
                .header("alg", "none")
                .subject("kc-sub")
                .claim("identifier", "16")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        stubPlan("POS Total", 5, 5, 10, 900, "approved", "ACTIVA");
        assertThatCode(() -> service.validarPlanPosTotal(jwt, "Sugerido de compras")).doesNotThrowAnyException();

        stubPlan("POS Medio", 1, 1, 3, 600, "approved", "ACTIVA");
        assertThatThrownBy(() -> service.validarPlanPosTotal(jwt, "Sugerido de compras"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("POS Total");

        stubPlan("POS Básico", 1, 1, 1, 300, "approved", "ACTIVA");
        assertThatThrownBy(() -> service.validarPlanPosTotal(jwt, "Órdenes de compra"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("POS Total");

        stubPlan("POS Total", 5, 5, 10, 900, "demo", "TRIAL");
        assertThatThrownBy(() -> service.validarPlanPosTotal(jwt, "Órdenes de compra"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("POS Total");
    }

    private void stubPlan(String name, int maxSucursales, int maxBodegas, int maxCajas) {
        stubPlan(name, maxSucursales, maxBodegas, maxCajas, 600, "approved", "ACTIVA");
    }

    private void stubPlan(String name, int maxSucursales, int maxBodegas, int maxCajas, int maxDocsFe) {
        stubPlan(name, maxSucursales, maxBodegas, maxCajas, maxDocsFe, "approved", "ACTIVA");
    }

    private void stubPlan(String name, int maxSucursales, int maxBodegas, int maxCajas, int maxDocsFe,
                          String paymentStatus, String subscriptionStatus) {
        PlanLimitsService.SubscriptionInfo info = new PlanLimitsService.SubscriptionInfo(
                name, true, maxSucursales, maxBodegas, maxCajas, maxDocsFe, paymentStatus, subscriptionStatus);
        when(responseSpec.body(PlanLimitsService.SubscriptionEnvelope.class))
                .thenReturn(new PlanLimitsService.SubscriptionEnvelope(
                        new PlanLimitsService.ResultMeta(1, "OK"),
                        new PlanLimitsService.SubscriptionListWrapper(List.of(info))));
    }

    private Sucursal sucursalDeEmpresa(Long empresaId) {
        Empresa empresa = new Empresa();
        empresa.setIdEmpresa(empresaId);
        Sucursal sucursal = new Sucursal();
        sucursal.setIdSucursal(10L);
        sucursal.setEmpresa(empresa);
        return sucursal;
    }

    private Jwt jwt() {
        return Jwt.withTokenValue("mock-token")
                .header("alg", "none")
                .subject("kc-sub")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }
}
