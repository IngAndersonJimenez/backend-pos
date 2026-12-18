package com.codevision.pos.config.schema;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Collection;
import java.util.regex.Pattern;

@Component
public class TenantFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(TenantFilter.class);
    private static final Pattern VALID_SCHEMA = Pattern.compile("^[a-zA-Z0-9_]{1,64}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            Object principal = authentication == null || !authentication.isAuthenticated() ? null : authentication.getPrincipal();
            if (principal instanceof Jwt jwt) {
                String schema = extractSingleClaim(jwt, "schema");
                if (schema == null || !VALID_SCHEMA.matcher(schema).matches()) {
                    log.warn("Rechazada petición {} por claim 'schema' ausente o inválido en JWT (sub={})",
                            request.getRequestURI(), jwt.getSubject());
                    writeForbidden(response, request.getRequestURI(),
                            "El token JWT no contiene un contexto de tenant (claim schema) válido");
                    return;
                }
                String identifier = extractSingleClaim(jwt, "identifier");
                String firstName = jwt.getClaimAsString("given_name");
                String lastName = jwt.getClaimAsString("family_name");

                TenantContext.setCurrentTenant(schema);
                if (identifier != null) {
                    try {
                        TenantContext.setCurrentIdentifier(Integer.parseInt(identifier));
                    } catch (NumberFormatException ignored) {
                        // Identifier claim may be non-numeric; controllers validate AuthenticatedActor as needed
                    }
                }
                TenantContext.setCurrentFirstName(firstName);
                TenantContext.setCurrentLastName(lastName);
            }
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private String extractSingleClaim(Jwt jwt, String claimName) {
        Object raw = jwt.getClaim(claimName);
        if (raw == null) {
            return null;
        }
        if (raw instanceof String value) {
            String trimmed = value.trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
        if (raw instanceof Collection<?> values) {
            if (values.size() != 1) {
                return null;
            }
            Object first = values.iterator().next();
            if (first == null) {
                return null;
            }
            String trimmed = String.valueOf(first).trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
        String trimmed = String.valueOf(raw).trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void writeForbidden(HttpServletResponse response, String path, String message) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        String safePath = path == null ? "" : path.replace("\"", "\\\"");
        String body = "{\"timestamp\":\"" + Instant.now()
                + "\",\"status\":403,\"error\":\"Forbidden\",\"message\":\"" + message
                + "\",\"path\":\"" + safePath + "\"}";
        response.getWriter().write(body);
    }
}
