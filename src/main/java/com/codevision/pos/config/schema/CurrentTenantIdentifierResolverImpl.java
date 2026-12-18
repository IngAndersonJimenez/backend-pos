package com.codevision.pos.config.schema;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CurrentTenantIdentifierResolverImpl implements CurrentTenantIdentifierResolver {

    private final String defaultTenant;

    public CurrentTenantIdentifierResolverImpl(@Value("${spring.pos.tenant.default-schema:supermarketpos_v2}") String defaultTenant) {
        this.defaultTenant = defaultTenant;
    }

    @Override
    public String resolveCurrentTenantIdentifier() {
        String tenant = TenantContext.getCurrentTenant();
        return (tenant == null || tenant.isBlank()) ? defaultTenant : tenant;
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }
}
