package com.codevision.pos.web.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Collection;

@Component
public class AuthenticatedActor {
    public Long userId(Jwt jwt) {
        String identifier = extractSingleClaim(jwt, "identifier");
        if (identifier == null || identifier.isBlank()) {
            throw new AccessDeniedException("El token autenticado no contiene el claim numérico 'identifier' requerido por POS");
        }
        try {
            return Long.valueOf(identifier);
        } catch (NumberFormatException exception) {
            throw new AccessDeniedException("El claim 'identifier' del token debe contener el ID numérico del usuario POS");
        }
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
