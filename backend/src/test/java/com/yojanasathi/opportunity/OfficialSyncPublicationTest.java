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

    @Test
    @Transactional
    void centralInstitutionPostingInTelanganaIsSavedWithSeparateEmployerAndLocation() throws Exception {
        var source=new OfficialSources.Source("AIIMS Bibinagar recruitment",null,"JOB",
                "https://aiimsbibinagar.edu.in/recruitment.html","HTML","Yadadri Bhuvanagiri",
                "GOVERNMENT_INSTITUTION","AIIMS Bibinagar",java.util.List.of("TS"));
        String url="https://aiimsbibinagar.edu.in/pdf/central-telangana-test.pdf";
        sync.publishOfficialJob(source,"Recruitment to the post of Senior Resident",url);

        assertThat(jdbc.queryForMap("SELECT employer_type,state_code FROM job_postings WHERE official_url=?",url))
                .containsEntry("employer_type","GOVERNMENT_INSTITUTION")
                .containsEntry("state_code",null);
        assertThat(jdbc.queryForList("SELECT state_code,district FROM job_posting_locations "
                +"WHERE job_id=(SELECT id FROM job_postings WHERE official_url=?)",url))
                .containsExactly(java.util.Map.of("state_code","TS","district","Yadadri Bhuvanagiri"));
    }

    @Test
    @Transactional
    void esicHyderabadNoticeIsCentralAndAppearsAtItsTelanganaPostingLocation() throws Exception {
        var source=new OfficialSources.Source("ESIC recruitment",null,"JOB",
                "https://esic.gov.in/recruitments","ESIC_HTML",null,"CENTRAL",
                "Employees' State Insurance Corporation",java.util.List.of());
        var notice=new OfficialSyncService.Notice(
                "RECRUITMENT OF FACULTY AND SENIOR RESIDENTS ON CONTRACTUAL BASIS",
                "https://esic.gov.in/attachments/recruitmentfile/hyderabad-faculty.pdf",
                null,null,null,
                "ESIC Medical College & Hospital, Sanathnagar, Hyderabad, Telangana",
                "TS","Hyderabad","12887/2026");
        sync.publishOfficialJob(source,notice);

        assertThat(jdbc.queryForMap("SELECT employer_type,organization,notification_number FROM job_postings WHERE official_url=?",
                notice.url()))
                .containsEntry("employer_type","CENTRAL")
                .containsEntry("organization",notice.organization())
                .containsEntry("notification_number","12887/2026");
        assertThat(jdbc.queryForList("SELECT state_code,district FROM job_posting_locations "
                +"WHERE job_id=(SELECT id FROM job_postings WHERE official_url=?)",notice.url()))
                .containsExactly(java.util.Map.of("state_code","TS","district","Hyderabad"));
    }
}
