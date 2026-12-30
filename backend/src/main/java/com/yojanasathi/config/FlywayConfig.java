package com.yojanasathi.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FlywayConfig {

    // Repair realigns stored checksums before validation. Set FLYWAY_REPAIR_ON_STARTUP=false to disable.
    @Bean
    FlywayMigrationStrategy flywayMigrationStrategy(
            @Value("${app.flyway.repair-on-startup:true}") boolean repairOnStartup) {
        return flyway -> {
            if (repairOnStartup) {
                flyway.repair();
            }
            flyway.migrate();
        };
    }
}
