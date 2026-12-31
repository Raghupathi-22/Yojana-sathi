package com.yojanasathi.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.yojanasathi.common.AreaType;
import com.yojanasathi.common.Gender;
import com.yojanasathi.common.Occupation;
import com.yojanasathi.common.SocialCategory;
import com.yojanasathi.eligibility.CitizenProfile;
import com.yojanasathi.eligibility.EligibilityResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

public final class AiDtos {

    private AiDtos() {
    }

    /** Partially known profile collected during a chat conversation. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ChatProfile(@Min(0) @Max(120) Integer age, Gender gender, @Pattern(regexp = "[A-Z]{2}") String stateCode, @PositiveOrZero Long annualIncome, Occupation occupation,
                              SocialCategory socialCategory, AreaType areaType, Boolean hasDisability) {

        public static ChatProfile empty() {
            return new ChatProfile(null, null, null, null, null, null, null, null);
        }

        public boolean isComplete() {
            return age != null && stateCode != null && !stateCode.isBlank();
        }

        public CitizenProfile toCitizenProfile() {
            return new CitizenProfile(age, gender, stateCode, annualIncome, occupation, socialCategory, areaType, hasDisability);
        }
    }

    public record ChatRequest(@NotBlank @Size(max = 1000) String message,
                              @Pattern(regexp = "en|hi|te") String language,
                              @Valid ChatProfile profile) {
    }

    public record ChatResponse(String reply, ChatProfile profile, List<String> missingFields,
                               EligibilityResponse eligibility, boolean aiAvailable, String pendingField) {
    }

    // ----- Contracts with the Python AI service -----

    public record ExtractRequest(String text, String language, ChatProfile known) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ExtractResult(ChatProfile profile, List<String> missing, String pending, String clarification) {
    }

    public record ReplyScheme(String name, String benefitText) {
    }

    public record ReplyRequest(String language, List<String> missing, ChatProfile profile,
                               EligibilityResponse.Summary summary, List<ReplyScheme> schemes, String clarification) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ReplyResult(String reply) {
    }

    public record SchemeDraftRequest(@NotBlank @Size(max = 20000) String text) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SchemeDraftResult(Map<String, Object> draft, List<String> notes, String engine) {
    }
}
