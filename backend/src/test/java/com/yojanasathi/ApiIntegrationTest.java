package com.yojanasathi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.test.context.jdbc.Sql(statements = "UPDATE schemes SET last_verified_on = CURRENT_DATE WHERE last_verified_on IS NULL")
class ApiIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    private JsonNode body(org.springframework.test.web.servlet.ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private long schemeId(String code) throws Exception {
        for (JsonNode s : body(mvc.perform(get("/api/schemes")))) {
            if (s.get("code").asText().equals(code)) {
                return s.get("id").asLong();
            }
        }
        throw new AssertionError("Scheme not seeded: " + code);
    }

    @Test
    void eligibilityCheckReturnsMatchingSchemesWithReasons() throws Exception {
        String profile = """
                {"age": 30, "gender": "FEMALE", "stateCode": "TS", "annualIncome": 120000,
                 "occupation": "FARMER", "socialCategory": "SC", "areaType": "RURAL", "hasDisability": false}
                """;
        JsonNode result = body(mvc.perform(post("/api/eligibility/check").header("X-Client", "android")
                .contentType(MediaType.APPLICATION_JSON).content(profile)).andExpect(status().isOk()));

        List<String> codes = new ArrayList<>();
        result.get("matches").forEach(m -> codes.add(m.get("scheme").get("code").asText()));
        assertThat(codes).contains("PM_KISAN", "PMJJBY", "PMSBY", "PM_KMY", "TS_KALYANA_LAKSHMI", "PMAY_G")
                .doesNotContain("PM_JAY_70", "PM_SVANIDHI", "PMS_SC", "IGNOAPS");
        assertThat(result.get("summary").get("yearlyCash").asLong()).isEqualTo(0);
        assertThat(result.get("matches").get(0).get("reasons").size()).isPositive();
    }

    @Test
    void eligibilityCheckValidatesInput() throws Exception {
        mvc.perform(post("/api/eligibility/check").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"age\": 200, \"stateCode\": \"Telangana\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.age").exists())
                .andExpect(jsonPath("$.fields.stateCode").exists());
    }

    @Test
    void citizenCanApplyAndTrackWithoutExposingPersonalData() throws Exception {
        long id = schemeId("PM_KISAN");
        String request = """
                {"schemeId": %d, "fullName": "Lakshmi Devi", "phone": "9876543210", "stateCode": "ts",
                 "district": "Warangal", "preferredLanguage": "te", "consentGiven": true}
                """.formatted(id);
        JsonNode created = body(mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated()));
        String code = created.get("trackingCode").asText();
        assertThat(code).matches("YS-[A-Z2-9]{8}");

        mvc.perform(get("/api/applications/track/" + code.toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.phone").doesNotExist())
                .andExpect(jsonPath("$.fullName").doesNotExist());

        mvc.perform(get("/api/applications/track/YS-NOPE2345")).andExpect(status().isNotFound());
    }

    @Test
    void applicationRequiresConsentAndValidPhone() throws Exception {
        String request = """
                {"schemeId": 1, "fullName": "A", "phone": "12345", "stateCode": "TS", "district": "X", "consentGiven": false}
                """;
        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.phone").exists())
                .andExpect(jsonPath("$.fields.consentGiven").exists());
    }

    @Test
    void adminEndpointsRequireCredentials() throws Exception {
        mvc.perform(get("/api/admin/stats")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/stats").with(httpBasic("admin", "wrong"))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/stats").with(httpBasic("admin", "test-admin-pass")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeSchemes").isNumber());
    }

    @Test
    void adminCanCreateDeactivateSchemesAndUpdateApplications() throws Exception {
        String scheme = """
                {"code": "TEST_STATE_SCHEME", "name": "Test Scheme", "shortDescription": "For tests",
                 "category": "EDUCATION", "level": "STATE", "stateCode": "AP", "benefitType": "CASH_YEARLY",
                 "benefitAmount": 10000, "benefitText": "Rs 10,000", "documents": ["Aadhaar"], "minAge": 18, "maxAge": 25,
                 "occupations": ["STUDENT"]}
                """;
        JsonNode created = body(mvc.perform(post("/api/admin/schemes").with(httpBasic("admin", "test-admin-pass"))
                .contentType(MediaType.APPLICATION_JSON).content(scheme)).andExpect(status().isCreated()));
        long id = created.get("id").asLong();
        assertThat(created.get("documents").get(0).asText()).isEqualTo("Aadhaar");

        mvc.perform(post("/api/admin/schemes").with(httpBasic("admin", "test-admin-pass"))
                .contentType(MediaType.APPLICATION_JSON).content(scheme)).andExpect(status().isBadRequest());

        mvc.perform(patch("/api/admin/schemes/" + id + "/active").with(httpBasic("admin", "test-admin-pass"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\": false}")).andExpect(status().isOk());
        mvc.perform(get("/api/schemes/" + id)).andExpect(status().isNotFound());

        String apply = """
                {"schemeId": %d, "fullName": "Ravi", "phone": "9123456789", "stateCode": "TS", "district": "Khammam", "consentGiven": true}
                """.formatted(schemeId("PMSBY"));
        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(apply)).andExpect(status().isCreated());
        JsonNode page = body(mvc.perform(get("/api/admin/applications?status=NEW").with(httpBasic("admin", "test-admin-pass")))
                .andExpect(status().isOk()));
        long appId = page.get("items").get(0).get("id").asLong();

        mvc.perform(patch("/api/admin/applications/" + appId).with(httpBasic("admin", "test-admin-pass"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"CONTACTED\", \"adminNotes\": \"Called\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONTACTED"));
    }

    @Test
    void exactProductionEligibilityPayloadReturns200() throws Exception {
        String profile = """
                {"age": 32, "gender": "MALE", "stateCode": "TS", "annualIncome": 1000000,
                 "occupation": "FARMER", "socialCategory": "ST", "areaType": "URBAN", "hasDisability": false}
                """;
        mvc.perform(post("/api/eligibility/check").contentType(MediaType.APPLICATION_JSON).content(profile))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches").isArray())
                .andExpect(jsonPath("$.summary").exists());
    }

    @Test
    void schemeListEndpointsWorkWithAndWithoutFilters() throws Exception {
        mvc.perform(get("/api/schemes")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get("/api/schemes?q=")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get("/api/schemes?state=TS")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get("/api/schemes?category=AGRICULTURE")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get("/api/schemes/" + schemeId("PM_KISAN"))).andExpect(status().isOk());
        JsonNode first = body(mvc.perform(get("/api/schemes?page=0&size=2")));
        JsonNode second = body(mvc.perform(get("/api/schemes?page=1&size=2")));
        assertThat(first).hasSize(2);
        assertThat(second).hasSize(2);
        assertThat(first.get(0).get("id").asLong()).isNotEqualTo(second.get(0).get("id").asLong());
    }

    @Test
    void versionEndpointIsPublicAndLeaksNoSecrets() throws Exception {
        String text = mvc.perform(get("/api/version")).andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("yojana-sathi-backend"))
                .andExpect(jsonPath("$.database.reachable").value(true))
                .andReturn().getResponse().getContentAsString();
        assertThat(text).doesNotContain("jdbc:").doesNotContain("password");
    }

    @Test
    void chatFallsBackGracefullyWhenAiServiceIsDown() throws Exception {
        mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\": \"I am a 40 year old farmer in Telangana\", \"language\": \"en\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiAvailable").value(false))
                .andExpect(jsonPath("$.reply").isNotEmpty());
    }
    @Test
    void publishedJobsRequireOfficialSourceAndCanBeListed() throws Exception {
        String payload = """
                {"title":"Test recruitment","organization":"Test authority","stateCode":"TS",
                 "officialUrl":"https://www.tgpsc.gov.in/","qualification":"Degree","active":true}
                """;
        mvc.perform(post("/api/admin/jobs").with(httpBasic("admin","test-admin-pass"))
                .contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isOk());
        mvc.perform(get("/api/jobs?scope=STATE&state=TS")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Test recruitment"))
                .andExpect(jsonPath("$[0].status").value("CONFIRM_DEADLINE"))
                .andExpect(jsonPath("$[0].publicationStatus").value("DETAILS_VERIFIED"));
        mvc.perform(post("/api/admin/jobs").with(httpBasic("admin","test-admin-pass"))
                .contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/jobs?scope=STATE&state=TS&status=OPEN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/jobs?scope=ALL&size=5"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get("/api/jobs?scope=CENTRAL")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get("/api/admin/official-updates")).andExpect(status().isUnauthorized());
    }

    @Test
    void stateJobsAreFilteredByPostingLocationInsteadOfEmployerType() throws Exception {
        String payload = """
                {"title":"Central employer located in Telangana unique test",
                 "organization":"Central institution test","employerType":"GOVERNMENT_INSTITUTION",
                 "postingStates":["TS"],"postingDistricts":["Yadadri Bhuvanagiri"],
                 "officialUrl":"https://upsc.gov.in/advertisements/telangana-location-test.pdf",
                 "active":true}
                """;
        mvc.perform(post("/api/admin/jobs").with(httpBasic("admin","test-admin-pass"))
                .contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isOk());

        JsonNode locatedJobs=body(mvc.perform(get("/api/jobs").param("scope","STATE").param("state","TS")
                .param("q","central employer located"))
                .andExpect(status().isOk()));
        assertThat(locatedJobs.toString()).contains("\"employerType\":\"GOVERNMENT_INSTITUTION\"",
                "\"postingStates\":[\"TS\"]","\"postingDistricts\":[\"Yadadri Bhuvanagiri\"]");
        mvc.perform(get("/api/jobs").param("scope","STATE").param("state","TS")
                        .param("district","Yadadri").param("q","central employer located"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isNotEmpty());
        mvc.perform(get("/api/jobs").param("scope","CENTRAL").param("q","central employer located"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isNotEmpty());
        mvc.perform(get("/api/jobs").param("scope","ALL").param("q","central employer located").param("district",""))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isNotEmpty());
        mvc.perform(get("/api/jobs").param("scope","STATE").param("state","AP")
                        .param("q","central employer located"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());

        String stateInstitution="""
                {"title":"State institution classification test","organization":"Telangana public institution",
                 "stateCode":"TS","employerType":"GOVERNMENT_INSTITUTION","postingStates":["TS"],
                 "officialUrl":"https://upsc.gov.in/advertisements/state-institution-test.pdf","active":true}
                """;
        mvc.perform(post("/api/admin/jobs").with(httpBasic("admin","test-admin-pass"))
                        .contentType(MediaType.APPLICATION_JSON).content(stateInstitution))
                .andExpect(status().isOk());
        mvc.perform(get("/api/jobs").param("scope","CENTRAL").param("q","state institution classification test"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/jobs").param("scope","STATE").param("state","TS")
                        .param("q","state institution classification test"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isNotEmpty());

        JsonNode sources=body(mvc.perform(get("/api/jobs/sources").param("scope","CENTRAL")));
        assertThat(sources.toString()).contains("AIIMS Bibinagar recruitment")
                .doesNotContain("Jagtial district recruitment");
    }

    @Test
    void expiredJobsAreClosedAndNeverReturnedAsOpenOrUpcoming() throws Exception {
        LocalDate today=LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        String payload="""
                {"title":"Expired notice status test","organization":"Test district authority",
                 "stateCode":"TS","startDate":"%s","deadline":"%s",
                 "officialUrl":"https://upsc.gov.in/advertisements/expired-status-test.pdf","active":true}
                """.formatted(today.minusDays(10),today.minusDays(1));
        mvc.perform(post("/api/admin/jobs").with(httpBasic("admin","test-admin-pass"))
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk());

        mvc.perform(get("/api/jobs").param("scope","STATE").param("state","TS").param("q","expired notice status test"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].status").value("CLOSED"));
        mvc.perform(get("/api/jobs").param("scope","STATE").param("state","TS")
                        .param("q","expired notice status test").param("status","OPEN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/jobs").param("scope","STATE").param("state","TS")
                        .param("q","expired notice status test").param("status","UPCOMING"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

}
