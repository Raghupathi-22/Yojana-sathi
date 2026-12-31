package com.yojanasathi.scheme;

import com.yojanasathi.common.AreaType;
import com.yojanasathi.common.BenefitType;
import com.yojanasathi.common.Category;
import com.yojanasathi.common.Gender;
import com.yojanasathi.common.Occupation;
import com.yojanasathi.common.SchemeLevel;
import com.yojanasathi.common.SocialCategory;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

public record SchemeDto(
        Long id,
        String code,
        String name,
        String shortDescription,
        String details,
        Category category,
        SchemeLevel level,
        String stateCode,
        BenefitType benefitType,
        Long benefitAmount,
        String benefitText,
        List<String> documents,
        String howToApply,
        String officialUrl,
        Integer minAge,
        Integer maxAge,
        Long maxAnnualIncome,
        Gender gender,
        Set<Occupation> occupations,
        Set<SocialCategory> socialCategories,
        AreaType areaType,
        boolean requiresDisability,
        boolean active,
        LocalDate lastVerifiedOn,
        LocalDateTime updatedAt) {

    public static SchemeDto from(Scheme s) {
        return new SchemeDto(s.getId(), s.getCode(), s.getName(), s.getShortDescription(), s.getDetails(),
                s.getCategory(), s.getLevel(), s.getStateCode(), s.getBenefitType(), s.getBenefitAmount(),
                s.getBenefitText(), s.getDocuments() == null ? List.of() : List.copyOf(s.getDocuments()), s.getHowToApply(), s.getOfficialUrl(),
                s.getMinAge(), s.getMaxAge(), s.getMaxAnnualIncome(), s.getGender(),
                s.getOccupations() == null ? Set.of() : Set.copyOf(s.getOccupations()), s.getSocialCategories() == null ? Set.of() : Set.copyOf(s.getSocialCategories()), s.getAreaType(),
                s.isRequiresDisability(), s.isActive(), s.getLastVerifiedOn(), s.getUpdatedAt());
    }
}
