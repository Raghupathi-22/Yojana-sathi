package com.yojanasathi.common;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Non-sensitive deployment diagnostics: version, build, schema state. Never returns credentials or URLs. */
@RestController
public class VersionController {

    private static final List<String> REQUIRED_TABLES =
            List.of("schemes", "benefit_applications", "eligibility_checks", "job_postings", "official_updates");

    private final ObjectProvider<BuildProperties> build;
    private final JdbcTemplate jdbc;
    private final Environment env;

    public VersionController(ObjectProvider<BuildProperties> build, JdbcTemplate jdbc, Environment env) {
        this.build = build;
        this.jdbc = jdbc;
        this.env = env;
    }

    @GetMapping("/api/version")
    public Map<String, Object> version() {
        Map<String, Object> out = new LinkedHashMap<>();
        BuildProperties props = build.getIfAvailable();
        out.put("service", "yojana-sathi-backend");
        out.put("version", props != null ? props.getVersion() : "dev");
        out.put("buildTime", props != null && props.getTime() != null ? props.getTime().toString() : null);
        out.put("commit", firstNonBlank(env.getProperty("RAILWAY_GIT_COMMIT_SHA"), env.getProperty("GIT_COMMIT")));
        out.put("branch", env.getProperty("RAILWAY_GIT_BRANCH"));

        Map<String, Object> db = new LinkedHashMap<>();
        try {
            jdbc.queryForObject("select 1", Integer.class);
            db.put("reachable", true);
            Map<String, Boolean> tables = new LinkedHashMap<>();
            for (String t : REQUIRED_TABLES) {
                tables.put(t, tableExists(t));
            }
            db.put("tables", tables);
            String history = env.getProperty("spring.flyway.table", "flyway_schema_history");
            try {
                db.put("flywayLatestVersion", jdbc.queryForObject(
                        "select max(version) from " + history + " where success = 1", String.class));
                db.put("flywayFailedMigrations", jdbc.queryForObject(
                        "select count(*) from " + history + " where success = 0", Integer.class));
            } catch (RuntimeException e) {
                db.put("flywayLatestVersion", null);
                db.put("flywayError", e.getClass().getSimpleName());
            }
        } catch (RuntimeException e) {
            db.put("reachable", false);
            db.put("error", e.getClass().getSimpleName());
        }
        out.put("database", db);
        return out;
    }

    private boolean tableExists(String name) {
        try {
            jdbc.queryForList("select 1 from " + name + " where 1=0");
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }
}
