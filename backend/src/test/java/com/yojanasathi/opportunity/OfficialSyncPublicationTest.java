package com.yojanasathi.opportunity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class OfficialSyncPublicationTest {

    @Autowired
    OfficialSyncService sync;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    @Transactional
    void publishesOnlyValidatedOfficialNoticeAndDeduplicatesByUrl() throws Exception {
        var source = new OfficialSources.Source("Test official authority", "TS", "JOB",
                "https://upsc.gov.in/advertisements/", "HTML");
        String url = "https://upsc.gov.in/advertisements/test-staff-nurse-notice.pdf";

        sync.publishOfficialJob(source, "Recruitment to the post of Staff Nurse, Advertisement No. 05/2026", url);
        sync.publishOfficialJob(source, "Recruitment to the post of Staff Nurse, Advertisement No. 05/2026", url);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM job_postings WHERE official_url=?", Integer.class, url))
                .isEqualTo(1);
        assertThat(jdbc.queryForMap("SELECT active,publication_status,employment_type,details FROM job_postings WHERE official_url=?", url))
                .containsEntry("active", true)
                .containsEntry("publication_status", "OFFICIAL_NOTICE")
                .containsEntry("employment_type", "UNKNOWN")
                .containsEntry("details", "Refer to official notification.");
    }
}
