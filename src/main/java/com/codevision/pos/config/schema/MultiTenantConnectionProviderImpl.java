package com.codevision.pos.config.schema;

import org.hibernate.engine.jdbc.connections.spi.AbstractDataSourceBasedMultiTenantConnectionProviderImpl;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.regex.Pattern;

@Component
public class MultiTenantConnectionProviderImpl extends AbstractDataSourceBasedMultiTenantConnectionProviderImpl<String> {

    private static final Pattern VALID_SCHEMA = Pattern.compile("^[a-zA-Z0-9_]{1,64}$");

    private final DataSource dataSource;
    private final String defaultSchema;

    public MultiTenantConnectionProviderImpl(
            DataSource dataSource,
            @Value("${spring.pos.tenant.default-schema:supermarketpos_v2}") String defaultSchema) {
        this.dataSource = dataSource;
        this.defaultSchema = validateSchema(defaultSchema);
    }

    @Override
    protected DataSource selectAnyDataSource() {
        return dataSource;
    }

    @Override
    protected DataSource selectDataSource(String tenantIdentifier) {
        return dataSource;
    }

    @Override
    public Connection getConnection(String tenantIdentifier) throws SQLException {
        String validSchema = validateSchema(tenantIdentifier);
        Connection connection = super.getConnection(validSchema);
        try {
            connection.setCatalog(validSchema);
            return connection;
        } catch (SQLException ex) {
            try {
                connection.setCatalog(defaultSchema);
            } catch (SQLException ignored) {
                // Best effort reset before releasing broken connection
            }
            connection.close();
            throw ex;
        }
    }

    @Override
    public void releaseConnection(String tenantIdentifier, Connection connection) throws SQLException {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.setCatalog(defaultSchema);
            }
        } finally {
            super.releaseConnection(tenantIdentifier, connection);
        }
    }

    private String validateSchema(String schema) {
        if (schema == null || !VALID_SCHEMA.matcher(schema.trim()).matches()) {
            throw new IllegalArgumentException("Identificador de esquema de tenant inválido: " + schema);
        }
        return schema.trim();
    }
}
