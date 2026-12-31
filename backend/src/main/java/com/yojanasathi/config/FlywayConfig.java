package com.yojanasathi.config;

import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Never allow a healthy HTTP server to hide a broken or partially migrated database. */
@Configuration
public class FlywayConfig {
    private static final Logger log = LoggerFactory.getLogger(FlywayConfig.class);
    private static final Set<String> CORE = Set.of("schemes", "benefit_applications", "eligibility_checks");

    @Bean
    FlywayMigrationStrategy flywayMigrationStrategy(
            @Value("${app.flyway.adopt-existing-schema:false}") boolean adoptExisting) {
        return flyway -> {
            Set<String> tables = tables(flyway);
            String history = flyway.getConfiguration().getTable().toLowerCase(Locale.ROOT);
            if (!tables.contains(history)) {
                long present = CORE.stream().filter(tables::contains).count();
                if (present == 0) {
                    // V1/V2 must still run, even if the database already has unrelated tables.
                    if (!tables.isEmpty()) {
                        log.info("Creating isolated YojanaSathi Flyway history at baseline 0.");
                        Flyway.configure().configuration(flyway.getConfiguration())
                                .baselineVersion("0").load().baseline();
                    }
                } else {
                    if (present != CORE.size() || !adoptExisting) {
                        throw new IllegalStateException("YojanaSathi tables exist without the selected Flyway history. "
                                + "Do not repair blindly. Use the original FLYWAY_TABLE, or back up and follow docs/RECOVERY.md.");
                    }
                    verifyLegacy(flyway);
                    log.warn("Explicitly adopting a validated legacy YojanaSathi schema; existing data is preserved.");
                    Flyway.configure().configuration(flyway.getConfiguration())
                            .baselineVersion("2").load().baseline();
                }
            }
            flyway.migrate();  // No catch, no automatic repair and no destructive clean.
        };
    }

    private static Set<String> tables(Flyway f) {
        try (Connection c = f.getConfiguration().getDataSource().getConnection();
             ResultSet rs = c.getMetaData().getTables(c.getCatalog(), c.getSchema(), "%", new String[]{"TABLE", "BASE TABLE"})) {
            Set<String> result = new HashSet<>();
            while (rs.next()) result.add(rs.getString("TABLE_NAME").toLowerCase(Locale.ROOT));
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Could not inspect required database schema", e);
        }
    }

    private static void verifyLegacy(Flyway f) {
        // Check the complete V1 column signature with read-only statements before an explicit adoption.
        String[] queries = {
            "select id,code,name,short_description,details,category,level,state_code,benefit_type,benefit_amount,benefit_text,documents,how_to_apply,official_url,min_age,max_age,max_annual_income,gender,occupations,social_categories,area_type,requires_disability,active,last_verified_on,created_at,updated_at from schemes where 1=0",
            "select id,tracking_code,scheme_id,full_name,phone,state_code,district,preferred_language,consent_given,status,admin_notes,created_at,updated_at from benefit_applications where 1=0",
            "select id,state_code,occupation,age_band,channel,matched_count,created_at from eligibility_checks where 1=0"
        };
        try (Connection c = f.getConfiguration().getDataSource().getConnection()) {
            for (String sql : queries) try (var st = c.createStatement(); var rs = st.executeQuery(sql)) { /* metadata check */ }
        } catch (SQLException e) {
            throw new IllegalStateException("Existing schema does not match V1; adoption refused", e);
        }
    }
}
