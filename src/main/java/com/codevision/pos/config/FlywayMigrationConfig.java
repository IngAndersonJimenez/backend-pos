package com.codevision.pos.config;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.util.Arrays;

/**
 * Configuración explícita de Flyway para Spring Boot 4.x utilizando {@code flyway-mysql}
 * ya declarado en {@code pom.xml}. Garantiza la ejecución automática y segura de las
 * migraciones ({@code V1..Vn}) antes de inicializar el {@code EntityManagerFactory}.
 */
@Configuration
@ConditionalOnProperty(name = "spring.flyway.enabled", havingValue = "true", matchIfMissing = true)
public class FlywayMigrationConfig {

    @Bean(initMethod = "migrate")
    public Flyway flyway(
            DataSource dataSource,
            @Value("${spring.flyway.locations:classpath:db/migration}") String[] locations,
            @Value("${spring.flyway.baseline-on-migrate:true}") boolean baselineOnMigrate,
            @Value("${spring.flyway.baseline-version:2}") String baselineVersion,
            @Value("${spring.flyway.clean-disabled:true}") boolean cleanDisabled) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations(locations)
                .baselineOnMigrate(baselineOnMigrate)
                .baselineVersion(baselineVersion)
                .cleanDisabled(cleanDisabled)
                .load();
    }

    @Bean
    public static BeanFactoryPostProcessor entityManagerFactoryDependsOnFlyway() {
        return beanFactory -> {
            if (!beanFactory.containsBeanDefinition("entityManagerFactory")
                    || !beanFactory.containsBeanDefinition("flyway")) {
                return;
            }
            BeanDefinition emfDef = beanFactory.getBeanDefinition("entityManagerFactory");
            String[] existing = emfDef.getDependsOn();
            if (existing == null || existing.length == 0) {
                emfDef.setDependsOn("flyway");
                return;
            }
            boolean alreadyPresent = Arrays.asList(existing).contains("flyway");
            if (!alreadyPresent) {
                String[] updated = Arrays.copyOf(existing, existing.length + 1);
                updated[existing.length] = "flyway";
                emfDef.setDependsOn(updated);
            }
        };
    }
}
