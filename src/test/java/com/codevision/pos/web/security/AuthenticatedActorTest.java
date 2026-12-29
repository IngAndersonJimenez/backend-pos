package com.codevision.pos.web.security;

import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthenticatedActorTest {

    private UsuarioRepository usuarios;
    private AuthenticatedActor actor;

    @BeforeEach
    void setUp() {
        usuarios = mock(UsuarioRepository.class);
        actor = new AuthenticatedActor(usuarios);
    }

    @Test
    void resuelveIdLocalPorKeycloakUserIdCuandoIdentifierEsIdEmpresa() {
        Usuario local = new Usuario();
        local.setIdUsuario(1L);
        when(usuarios.findByKeycloakUserId("kc-uuid-16")).thenReturn(Optional.of(local));

        Jwt jwt = jwtBuilder()
                .subject("kc-uuid-16")
                .claim("identifier", "16")
                .claim("email", "admin@empresa16.com")
                .build();

        assertEquals(1L, actor.userId(jwt));
        verify(usuarios).findByKeycloakUserId("kc-uuid-16");
    }

    @Test
    void resuelvePorEmpresaYLoginCuandoNoHayMatchPorSub() {
        Usuario local = new Usuario();
        local.setIdUsuario(2L);
        when(usuarios.findByKeycloakUserId("kc-uuid-cajero")).thenReturn(Optional.empty());
        when(usuarios.findByEmpresa_IdEmpresaAndUsuarioLogin(16L, "cajero@empresa16.com"))
                .thenReturn(Optional.of(local));

        Jwt jwt = jwtBuilder()
                .subject("kc-uuid-cajero")
                .claim("identifier", "16")
                .claim("email", "cajero@empresa16.com")
                .build();

        assertEquals(2L, actor.userId(jwt));
    }

    @Test
    void resuelvePorCorreoCuandoNoExistePorSubNiLogin() {
        Usuario local = new Usuario();
        local.setIdUsuario(1L);
        when(usuarios.findByKeycloakUserId("kc-uuid-alt")).thenReturn(Optional.empty());
        when(usuarios.findByEmpresa_IdEmpresaAndUsuarioLogin(16L, "owner@empresa16.com"))
                .thenReturn(Optional.empty());
        when(usuarios.findFirstByCorreoIgnoreCase("owner@empresa16.com"))
                .thenReturn(Optional.of(local));

        Jwt jwt = jwtBuilder()
                .subject("kc-uuid-alt")
                .claim("identifier", "16")
                .claim("email", "owner@empresa16.com")
                .build();

        assertEquals(1L, actor.userId(jwt));
    }

    @Test
    void mantieneCompatibilidadConClaimIdentifierSiNoHayUsuarioPorSubNiEmail() {
        Jwt jwt = jwtBuilder()
                .claim("identifier", "16")
                .build();

        assertEquals(16L, actor.userId(jwt));
    }

    @Test
    void rechazaTokenNuloOSinIdentidad() {
        assertThrows(AccessDeniedException.class, () -> actor.userId(null));

        Jwt sinClaims = jwtBuilder().subject("sub-inexistente").build();
        when(usuarios.findByKeycloakUserId("sub-inexistente")).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> actor.userId(sinClaims));
    }

    @Test
    void rechazaIdentifierNoNumerico() {
        Jwt invalido = jwtBuilder().claim("identifier", "abc").build();
        assertThrows(AccessDeniedException.class, () -> actor.userId(invalido));
    }

    private Jwt.Builder jwtBuilder() {
        return Jwt.withTokenValue("token")
                .header("alg", "none")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600));
    }
}
