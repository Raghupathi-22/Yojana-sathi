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
        assertThat(OfficialSources.isRecruitmentNoticeTitle("Schedule for Recruitment Tests and Interviews"))
                .isFalse();
        assertThat(OfficialSources.isRecruitmentNoticeTitle("Recruitment"))
                .isFalse();
    }
}
