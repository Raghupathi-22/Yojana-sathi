package com.yojanasathi.scheme;

import com.yojanasathi.common.AreaType;
import com.yojanasathi.common.BenefitType;
import com.yojanasathi.common.Category;
import com.yojanasathi.common.Gender;
import com.yojanasathi.common.Occupation;
import com.yojanasathi.common.SchemeLevel;
import com.yojanasathi.common.SocialCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Payload used by admins to create or update a scheme. */
public record SchemeRequest(
        @NotBlank @Size(max = 60) @Pattern(regexp = "[A-Z0-9_]+", message = "use UPPER_CASE letters, digits and _") String code,
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 500) String shortDescription,
        @Size(max = 5000) String details,
        @NotNull Category category,
        @NotNull SchemeLevel level,
        @Pattern(regexp = "[A-Z]{2}", message = "must be a 2-letter state code") String stateCode,
        @NotNull BenefitType benefitType,
        @PositiveOrZero Long benefitAmount,
        @NotBlank @Size(max = 500) String benefitText,
        List<@NotBlank @Size(max = 200) String> documents,
        @Size(max = 5000) String howToApply,
        @Size(max = 500) @Pattern(regexp = "^$|https?://.+", message = "must start with http:// or https://") String officialUrl,
        @Min(0) @Max(120) Integer minAge,
        @Min(0) @Max(120) Integer maxAge,
        @PositiveOrZero Long maxAnnualIncome,
        Gender gender,
        Set<Occupation> occupations,
        Set<SocialCategory> socialCategories,
        AreaType areaType,
        boolean requiresDisability,
        Boolean active,
        LocalDate lastVerifiedOn) {

    void applyTo(Scheme s) {
        if (level == SchemeLevel.STATE && (stateCode == null || stateCode.isBlank())) {
            throw new IllegalArgumentException("stateCode is required for STATE schemes");
        }
        if (minAge != null && maxAge != null && minAge > maxAge) {
            throw new IllegalArgumentException("minAge cannot be greater than maxAge");
        }
        s.setCode(code);
        s.setName(name.trim());
        s.setShortDescription(shortDescription.trim());
        s.setDetails(details);
        s.setCategory(category);
        s.setLevel(level);
        s.setStateCode(level == SchemeLevel.CENTRAL ? null : stateCode);
        s.setBenefitType(benefitType);
        s.setBenefitAmount(benefitAmount);
        s.setBenefitText(benefitText.trim());
        s.setDocuments(documents);
        s.setHowToApply(howToApply);
        s.setOfficialUrl(officialUrl == null || officialUrl.isBlank() ? null : officialUrl.trim());
        s.setMinAge(minAge);
        s.setMaxAge(maxAge);
        s.setMaxAnnualIncome(maxAnnualIncome);
        s.setGender(gender);
        s.setOccupations(occupations);
        s.setSocialCategories(socialCategories);
        s.setAreaType(areaType);
        s.setRequiresDisability(requiresDisability);
        s.setActive(Boolean.TRUE.equals(active));
        s.setLastVerifiedOn(lastVerifiedOn);
        if (Boolean.TRUE.equals(active) && (lastVerifiedOn == null || s.getOfficialUrl() == null))
            throw new IllegalArgumentException("Official source and verification date are required to publish");
        if (lastVerifiedOn != null && lastVerifiedOn.isAfter(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"))))
            throw new IllegalArgumentException("Verification date cannot be in the future");
    }
}
