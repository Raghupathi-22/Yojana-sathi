package com.yojanasathi.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FlywayConfig {

    private static final Logger log = LoggerFactory.getLogger(FlywayConfig.class);

    // Repair realigns stored checksums before validation. Set FLYWAY_REPAIR_ON_STARTUP=false to disable.
    // A migration failure is logged loudly but does not stop the server, so /actuator/health and
    // /api/version stay reachable for diagnosis.
    @Bean
    FlywayMigrationStrategy flywayMigrationStrategy(
            @Value("${app.flyway.repair-on-startup:true}") boolean repairOnStartup) {
        return flyway -> {
            try {
                if (repairOnStartup) {
                    flyway.repair();
                }
                flyway.migrate();
            } catch (RuntimeException e) {
                log.error("Flyway migration FAILED; database schema may be incomplete", e);
            }
        };
    }
}
