package com.yojanasathi.opportunity;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import java.nio.charset.StandardCharsets;

class OfficialSyncTest {
    @Test void acceptsOfficialHttpsOnly() {
        assertThat(OfficialSources.isOfficial("https://upsc.gov.in/advertisements")).isTrue();
        assertThat(OfficialSources.isOfficial("http://upsc.gov.in")).isFalse();
        assertThat(OfficialSources.isOfficial("https://gov.in.example.com/")).isFalse();
        assertThat(OfficialSources.isOfficial("https://example.com@upsc.gov.in/")).isFalse();
        assertThat(OfficialSources.isOfficial("https://aiimsbibinagar.edu.in/recruitment.html")).isTrue();
        assertThat(OfficialSources.isOfficial("https://evil.aiimsbibinagar.edu.in/recruitment.html")).isFalse();
    }
    @Test void parsesRssAndRejectsExternalEntities() throws Exception {
        byte[] xml="<rss><channel><item><title>Example scheme</title><link>https://pib.gov.in/test</link></item></channel></rss>".getBytes(StandardCharsets.UTF_8);
        assertThat(OfficialSyncService.parseRss(xml)).hasSize(1);
        byte[] malicious="<!DOCTYPE x [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><rss>&x;</rss>".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(()->OfficialSyncService.parseRss(malicious)).isInstanceOf(Exception.class);
    }

    @Test void onlySpecificRecruitmentNoticesAreEligibleForAutomaticPublication() {
        assertThat(OfficialSources.isRecruitmentNoticeTitle("Recruitment to the post of Staff Nurse - District Hospital"))
                .isTrue();
        assertThat(OfficialSources.isRecruitmentNoticeTitle("Advertisement No. 04/2026 for filling government posts"))
                .isTrue();
        assertThat(OfficialSources.isRecruitmentNoticeTitle(
                "RECRUITMENT OF FACULTY AND SENIOR RESIDENTS ON CONTRACTUAL BASIS"))
                .isTrue();
        assertThat(OfficialSources.isRecruitmentNoticeTitle("Schedule for Recruitment Tests and Interviews"))
                .isFalse();
        assertThat(OfficialSources.isRecruitmentNoticeTitle("Recruitment"))
                .isFalse();
    }

    @Test void parsesDistrictRecruitmentRowsWithOfficialPdfAndDates() throws Exception {
        String html="""
                <table><tr><td>Recruitment of (83) Contract and Outsourcing Posts</td>
                <td>Applications accepted in Jangaon District</td><td>23/12/2026</td><td>31/12/2026</td>
                <td><a href="/uploads/notification.pdf">View (3 MB)</a></td></tr></table>
                """;
        var notices=OfficialSyncService.parseDistrictHtml(html.getBytes(StandardCharsets.UTF_8),
                "https://jangaon.telangana.gov.in/notice_category/recruitment/");

        assertThat(notices).hasSize(1);
        assertThat(notices.get(0).title()).contains("(83) Contract");
        assertThat(notices.get(0).url()).isEqualTo("https://jangaon.telangana.gov.in/uploads/notification.pdf");
        assertThat(notices.get(0).startDate()).isEqualTo(java.time.LocalDate.of(2026,12,23));
        assertThat(notices.get(0).deadline()).isEqualTo(java.time.LocalDate.of(2026,12,31));
        assertThat(notices.get(0).vacancies()).isEqualTo(83);
    }

    @Test void parsesCurrentAiimsRecruitmentSectionInsteadOfHistoricalLinks() throws Exception {
        String html="""
                <p><strong>18) Rolling Advertisement for Recruitment of Faculty Posts at AIIMS</strong></p>
                <ul><a href="/pdf/current-faculty-advertisement.pdf">a) Faculty Recruitment Detailed Advertisement</a></ul>
                <p><strong>17) Old Recruitment of Faculty Posts at AIIMS</strong></p>
                <ul><a href="/pdf/old-faculty-advertisement.pdf">a) Faculty Recruitment Detailed Advertisement</a></ul>
                """;
        var notices=OfficialSyncService.parseAiimsRecruitment(html.getBytes(StandardCharsets.UTF_8),
                "https://aiimsbibinagar.edu.in/recruitment.html");

        assertThat(notices).hasSize(1);
        assertThat(notices.get(0).title()).contains("18)");
        assertThat(notices.get(0).url()).endsWith("/pdf/current-faculty-advertisement.pdf");
    }

    @Test void parsesEsicLocationFromOfficialRecruitmentTable() throws Exception {
        String html="""
                <table><tr><td>24</td>
                <td>ESIC Medical College &amp; Hospital, Sanathnagar, Hyderabad, Telangana</td>
                <td><a href="/attachments/recruitmentfile/faculty.pdf">RECRUITMENT OF FACULTY AND SENIOR RESIDENTS ON CONTRACTUAL BASIS - PDF size: 861 KB</a></td>
                <td>2026-12-24</td><td>Interview (2027-01-08)</td><td>12887/2026</td></tr></table>
                """;
        var notices=OfficialSyncService.parseEsicRecruitment(html.getBytes(StandardCharsets.UTF_8),
                "https://esic.gov.in/recruitments/index/page:3");

        assertThat(notices).hasSize(1);
        assertThat(notices.get(0).organization()).contains("Sanathnagar", "Telangana");
        assertThat(notices.get(0).postingStateCode()).isEqualTo("TS");
        assertThat(notices.get(0).postingDistrict()).isEqualTo("Hyderabad");
        assertThat(notices.get(0).notificationNumber()).isEqualTo("12887/2026");
        assertThat(notices.get(0).url()).isEqualTo("https://esic.gov.in/attachments/recruitmentfile/faculty.pdf");
    }
}
