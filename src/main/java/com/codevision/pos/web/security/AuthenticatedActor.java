package com.codevision.pos.web.security;

import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Optional;

@Component
public class AuthenticatedActor {
    private final UsuarioRepository usuarios;

    public AuthenticatedActor(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    public Long userId(Jwt jwt) {
        if (jwt == null) {
            throw new AccessDeniedException("El token autenticado no contiene el claim numérico 'identifier' requerido por POS");
        }

        Long identifier = parseIdentifier(jwt);

        String keycloakUserId = normalize(jwt.getSubject());
        if (keycloakUserId != null) {
            Optional<Usuario> porSub = usuarios.findByKeycloakUserId(keycloakUserId);
            if (porSub.isPresent()) {
                return porSub.get().getIdUsuario();
            }
        }

        String email = extractSingleClaim(jwt, "email");
        if (email != null) {
            if (identifier != null) {
                Optional<Usuario> porEmpresaYLogin = usuarios.findByEmpresa_IdEmpresaAndUsuarioLogin(identifier, email);
                if (porEmpresaYLogin.isPresent()) {
                    return porEmpresaYLogin.get().getIdUsuario();
                }
            }
            Optional<Usuario> porCorreo = usuarios.findFirstByCorreoIgnoreCase(email);
            if (porCorreo.isPresent()) {
                return porCorreo.get().getIdUsuario();
            }
        }

        if (identifier != null) {
            return identifier;
        }

        throw new AccessDeniedException("El token autenticado no contiene el claim numérico 'identifier' requerido por POS");
    }

    private Long parseIdentifier(Jwt jwt) {
        String identifier = extractSingleClaim(jwt, "identifier");
        if (identifier == null || identifier.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(identifier);
        } catch (NumberFormatException exception) {
            throw new AccessDeniedException("El claim 'identifier' del token debe contener el ID numérico del usuario POS");
        }
    }

    private String normalize(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String extractSingleClaim(Jwt jwt, String claimName) {
        if (jwt == null) return null;
        Object raw = jwt.getClaim(claimName);
        if (raw == null) return null;
        if (raw instanceof String value) {
            String trimmed = value.trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
        if (raw instanceof Collection<?> values) {
            if (values.size() != 1) return null;
            Object first = values.iterator().next();
            if (first == null) return null;
            String trimmed = String.valueOf(first).trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
        String trimmed = String.valueOf(raw).trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
