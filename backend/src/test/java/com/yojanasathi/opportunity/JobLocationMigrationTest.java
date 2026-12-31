package com.yojanasathi.opportunity;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

class JobLocationMigrationTest {
    @Test
    void v6PreservesAndBackfillsExistingStateCodedJobs() {
        JdbcDataSource dataSource=new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:job-location-migration;MODE=MySQL;DB_CLOSE_DELAY=-1");
        String history="job_location_schema_history";

        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration")
                .table(history).target(MigrationVersion.fromVersion("5")).load().migrate();
        JdbcTemplate jdbc=new JdbcTemplate(dataSource);
        jdbc.update("INSERT INTO job_postings(title,organization,state_code,official_url,active,updated_at,district) "
                        +"VALUES (?,?,?,?,?,?,?)",
                "Legacy Telangana job","Legacy department","TS","https://upsc.gov.in/legacy-notice.pdf",
                true,java.time.LocalDateTime.now(),"Warangal");

        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration")
                .table(history).target(MigrationVersion.fromVersion("6")).load().migrate();

        assertThat(jdbc.queryForMap("SELECT employer_type FROM job_postings WHERE title='Legacy Telangana job'"))
                .containsEntry("employer_type","STATE");
        assertThat(jdbc.query("SELECT state_code,district FROM job_posting_locations "
                        +"WHERE job_id=(SELECT id FROM job_postings WHERE title='Legacy Telangana job')",
                (row,n)->java.util.List.of(row.getString(1),row.getString(2))))
                .containsExactly(java.util.List.of("TS","Warangal"));
    }
}
