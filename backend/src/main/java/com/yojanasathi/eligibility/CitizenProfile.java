package com.yojanasathi.eligibility;

import com.yojanasathi.common.AreaType;
import com.yojanasathi.common.Gender;
import com.yojanasathi.common.Occupation;
import com.yojanasathi.common.SocialCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * What a citizen tells us about themselves. Only age and state are mandatory;
 * unknown fields are not used to reject a scheme but are listed as "please verify".
 */
public record CitizenProfile(
        @NotNull @Min(0) @Max(120) Integer age,
        Gender gender,
        @NotBlank @Pattern(regexp = "[A-Za-z]{2}", message = "must be a 2-letter state code") String stateCode,
        @PositiveOrZero Long annualIncome,
        Occupation occupation,
        SocialCategory socialCategory,
        AreaType areaType,
        Boolean hasDisability) {

    public String normalizedState() {
        return stateCode == null ? null : stateCode.trim().toUpperCase();
    }
}
