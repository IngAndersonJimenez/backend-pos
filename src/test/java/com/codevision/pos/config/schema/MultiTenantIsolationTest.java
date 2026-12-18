package com.codevision.pos.config.schema;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class MultiTenantIsolationTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        TenantContext.clear();
    }

    @Test
    void tenantFilterRechazaCon403JwtSinClaimSchema() throws Exception {
        Jwt jwt = new Jwt("token", Instant.now(), Instant.now().plusSeconds(300),
                Map.of("alg", "none"), Map.of("sub", "user-1"));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        TenantFilter filter = new TenantFilter();
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/productos");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, res, chain);

        assertThat(res.getStatus()).isEqualTo(403);
        verifyNoInteractions(chain);
        assertThat(TenantContext.getCurrentTenant()).isNull();
    }

    @Test
    void tenantFilterEstableceYLimpiaTenantContextConSchemaValido() throws Exception {
        Jwt jwt = new Jwt("token", Instant.now(), Instant.now().plusSeconds(300),
                Map.of("alg", "none"), Map.of("sub", "user-1", "schema", "tenant42"));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        TenantFilter filter = new TenantFilter();
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/productos");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicReference<String> seenInsideChain = new AtomicReference<>();

        filter.doFilter(req, res, (request, response) -> seenInsideChain.set(TenantContext.getCurrentTenant()));

        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(seenInsideChain.get()).isEqualTo("tenant42");
        assertThat(TenantContext.getCurrentTenant()).isNull();
    }

    @Test
    void tenantFilterSoportaClaimSchemaMultivaluadoDeUnSoloElemento() throws Exception {
        Jwt jwt = new Jwt("token", Instant.now(), Instant.now().plusSeconds(300),
                Map.of("alg", "none"), Map.of("sub", "user-1", "schema", List.of("supermarketpos_v2")));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        TenantFilter filter = new TenantFilter();
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/usuarios/actual/sincronizar");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicReference<String> seenInsideChain = new AtomicReference<>();

        filter.doFilter(req, res, (request, response) -> seenInsideChain.set(TenantContext.getCurrentTenant()));

        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(seenInsideChain.get()).isEqualTo("supermarketpos_v2");
        assertThat(TenantContext.getCurrentTenant()).isNull();
    }

    @Test
    void connectionProviderAplicaYRestableceCatalogoEnReleaseConnection() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isClosed()).thenReturn(false);

        MultiTenantConnectionProviderImpl provider =
                new MultiTenantConnectionProviderImpl(dataSource, "supermarketpos_v2");

        Connection acquired = provider.getConnection("tenant42");
        verify(connection).setCatalog("tenant42");

        provider.releaseConnection("tenant42", acquired);
        verify(connection).setCatalog("supermarketpos_v2");
        verify(connection).close();
    }

    @Test
    void connectionProviderRechazaSchemaConCaracteresInvalidos() {
        DataSource dataSource = mock(DataSource.class);
        MultiTenantConnectionProviderImpl provider =
                new MultiTenantConnectionProviderImpl(dataSource, "supermarketpos_v2");

        assertThatThrownBy(() -> provider.getConnection("tenant1; DROP TABLE empresa"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("inválido");
    }
}
