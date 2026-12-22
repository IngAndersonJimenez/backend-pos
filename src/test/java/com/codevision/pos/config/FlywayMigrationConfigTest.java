package com.codevision.pos.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

class FlywayMigrationConfigTest {

    @Test
    void configuraFlywayConOpcionesSegurasDeMigracion() {
        FlywayMigrationConfig config = new FlywayMigrationConfig();
        DataSource dataSource = Mockito.mock(DataSource.class);

        Flyway flyway = config.flyway(
                dataSource,
                new String[]{"classpath:db/migration"},
                true,
                "2",
                true);

        assertThat(flyway.getConfiguration().isCleanDisabled()).isTrue();
        assertThat(flyway.getConfiguration().isBaselineOnMigrate()).isTrue();
        assertThat(flyway.getConfiguration().getBaselineVersion().getVersion()).isEqualTo("2");
        assertThat(flyway.getConfiguration().getLocations())
                .extracting(Object::toString)
                .containsExactly("classpath:db/migration");
    }
}
