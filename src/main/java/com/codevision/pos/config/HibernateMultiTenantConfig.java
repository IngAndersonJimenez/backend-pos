package com.codevision.pos.config;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.hibernate.engine.jdbc.connections.spi.MultiTenantConnectionProvider;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HibernateMultiTenantConfig {

    private final MultiTenantConnectionProvider<?> multiTenantConnectionProvider;
    private final CurrentTenantIdentifierResolver tenantIdentifierResolver;

    public HibernateMultiTenantConfig(
            MultiTenantConnectionProvider<?> multiTenantConnectionProvider,
            CurrentTenantIdentifierResolver tenantIdentifierResolver) {
        this.multiTenantConnectionProvider = multiTenantConnectionProvider;
        this.tenantIdentifierResolver = tenantIdentifierResolver;
    }

    @Bean
    public HibernatePropertiesCustomizer hibernatePropertiesCustomizer() {
        return hibernateProperties -> {
            hibernateProperties.put("hibernate.multi_tenant_connection_provider", multiTenantConnectionProvider);
            hibernateProperties.put("hibernate.tenant_identifier_resolver", tenantIdentifierResolver);
        };
    }
}
