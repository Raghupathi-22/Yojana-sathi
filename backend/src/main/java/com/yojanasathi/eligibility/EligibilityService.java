package com.yojanasathi.eligibility;

import com.yojanasathi.common.AreaType;
import com.yojanasathi.common.Gender;
import com.yojanasathi.common.Money;
import com.yojanasathi.common.Occupation;
import com.yojanasathi.common.SocialCategory;
import com.yojanasathi.eligibility.EligibilityResponse.SchemeMatch;
import com.yojanasathi.eligibility.EligibilityResponse.Summary;
import com.yojanasathi.scheme.Scheme;
import com.yojanasathi.scheme.SchemeDto;
import com.yojanasathi.scheme.SchemeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class EligibilityService {

    private final SchemeRepository schemeRepository;
    private final EligibilityCheckRepository checkRepository;

    public EligibilityService(SchemeRepository schemeRepository, EligibilityCheckRepository checkRepository) {
        this.schemeRepository = schemeRepository;
        this.checkRepository = checkRepository;
    }

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(EligibilityService.class);

    public EligibilityResponse check(CitizenProfile profile, String channel) {
        List<SchemeMatch> matches = schemeRepository.findByActiveTrueAndLastVerifiedOnIsNotNullOrderByNameAsc().stream()
                .map(s -> evaluate(s, profile))
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing((SchemeMatch m) -> m.toVerify().size())
                        .thenComparing(m -> m.scheme().name()))
                .toList();

        try {
            checkRepository.save(new EligibilityCheck(profile.normalizedState(),
                    profile.occupation() == null ? null : profile.occupation().name(),
                    ageBand(profile.age()), channel, matches.size()));
        } catch (RuntimeException e) {
            // Anonymous statistics must never block the citizen's result.
            log.warn("Could not store eligibility statistics: {}", e.toString());
        }

        return new EligibilityResponse(summarize(matches), matches);
    }

    /** Returns a match if no rule rejects the profile. Unknown profile fields become "toVerify" notes. */
    Optional<SchemeMatch> evaluate(Scheme s, CitizenProfile p) {
        List<String> reasons = new ArrayList<>();
        List<String> verify = new ArrayList<>();
        String state = p.normalizedState();

        if (s.getStateCode() != null) {
            if (!s.getStateCode().equalsIgnoreCase(state)) {
                return Optional.empty();
            }
            reasons.add("State scheme for " + s.getStateCode() + ", where you live");
        } else {
            reasons.add("Central scheme, available across India");
        }

        if (s.getMinAge() != null || s.getMaxAge() != null) {
            int age = p.age();
            if ((s.getMinAge() != null && age < s.getMinAge()) || (s.getMaxAge() != null && age > s.getMaxAge())) {
                return Optional.empty();
            }
            reasons.add("Your age " + age + " fits the limit (" + ageRange(s) + ")");
        }

        if (s.getMaxAnnualIncome() != null) {
            String limit = Money.rupees(s.getMaxAnnualIncome());
            if (p.annualIncome() == null) {
                verify.add("Family income must be at most " + limit + " per year");
            } else if (p.annualIncome() > s.getMaxAnnualIncome()) {
                return Optional.empty();
            } else {
                reasons.add("Your family income is within " + limit + " per year");
            }
        }

        if (s.getGender() == Gender.FEMALE || s.getGender() == Gender.MALE) {
            String who = s.getGender() == Gender.FEMALE ? "women" : "men";
            if (p.gender() == null) {
                verify.add("Only for " + who);
            } else if (p.gender() != s.getGender()) {
                return Optional.empty();
            } else {
                reasons.add("Scheme is for " + who);
            }
        }

        if (!s.getOccupations().isEmpty()) {
            String allowed = s.getOccupations().stream().map(EligibilityService::label).sorted().collect(Collectors.joining(", "));
            if (p.occupation() == null) {
                verify.add("Only for: " + allowed);
            } else if (!s.getOccupations().contains(p.occupation())) {
                return Optional.empty();
            } else {
                reasons.add("You are a " + label(p.occupation()));
            }
        }

        if (!s.getSocialCategories().isEmpty()) {
            String allowed = s.getSocialCategories().stream().map(SocialCategory::name).sorted().collect(Collectors.joining(", "));
            if (p.socialCategory() == null) {
                verify.add("Only for category: " + allowed);
            } else if (!s.getSocialCategories().contains(p.socialCategory())) {
                return Optional.empty();
            } else {
                reasons.add("Your category (" + p.socialCategory().name() + ") is eligible");
            }
        }

        if (s.getAreaType() != AreaType.ANY) {
            String area = s.getAreaType().name().toLowerCase(Locale.ROOT);
            if (p.areaType() == null || p.areaType() == AreaType.ANY) {
                verify.add("Only for " + area + " areas");
            } else if (p.areaType() != s.getAreaType()) {
                return Optional.empty();
            } else {
                reasons.add("You live in a " + area + " area");
            }
        }

        if (s.isRequiresDisability()) {
            if (p.hasDisability() == null) {
                verify.add("Only for persons with disability");
            } else if (!p.hasDisability()) {
                return Optional.empty();
            } else {
                reasons.add("Scheme supports persons with disability");
            }
        }

        // These material exclusions cannot yet be inferred from the basic profile.
        switch (s.getCode()) {
            case "PM_KISAN" -> verify.add("Confirm land ownership and official exclusion criteria, including tax status");
            case "PMJJBY", "PMSBY" -> verify.add("Confirm bank account, enrollment consent, premium and official policy conditions");
            case "PM_JAY_70" -> verify.add("Confirm Aadhaar age, enrollment and family or existing public health coverage conditions");
            case "APY" -> verify.add("Confirm income-tax payer status and subscription requirements");
            case "PM_JAY" -> verify.add("Confirm beneficiary-list eligibility on the official portal");
            case "PMUY" -> verify.add("Confirm eligible household and existing LPG connection status");
            case "PMAY_G" -> verify.add("Confirm housing and official beneficiary-list eligibility");
            case "PM_KMY" -> verify.add("Confirm qualifying landholding and pension exclusions");
            case "PM_SYM" -> verify.add("Confirm unorganised work, individual monthly income and social security exclusions");
            case "TS_KALYANA_LAKSHMI" -> verify.add("Confirm marriage, domicile and category-specific requirements");
            case "PM_MUDRA", "PM_SVANIDHI", "PM_VISHWAKARMA" -> verify.add("Confirm occupation-specific and official lending or enrollment conditions");
            case "IGNOAPS" -> verify.add("Confirm applicable BPL and local pension conditions");
            case "PMS_SC" -> verify.add("Confirm qualifying course, institution and scholarship conditions");
            default -> { }
        }
        return Optional.of(new SchemeMatch(SchemeDto.from(s), reasons, verify));
    }

    static Summary summarize(List<SchemeMatch> matches) {
        long yearly = 0, oneTime = 0, cover = 0, maxLoan = 0;
        int pensions = 0;
        for (SchemeMatch m : matches) {
            if (!m.toVerify().isEmpty()) continue; // Never count an uncertain benefit as confirmed.
            long amount = m.scheme().benefitAmount() == null ? 0 : m.scheme().benefitAmount();
            switch (m.scheme().benefitType()) {
                case CASH_YEARLY -> yearly += amount;
                case ONE_TIME -> oneTime += amount;
                case INSURANCE_COVER -> cover += amount;
                case LOAN -> maxLoan = Math.max(maxLoan, amount);
                case PENSION_MONTHLY -> pensions++;
                case SERVICE -> { }
            }
        }
        return new Summary(matches.size(), yearly, oneTime, cover, maxLoan, pensions);
    }

    static String ageBand(int age) {
        if (age < 18) return "<18";
        if (age <= 25) return "18-25";
        if (age <= 40) return "26-40";
        if (age <= 60) return "41-60";
        return "60+";
    }

    private static String ageRange(Scheme s) {
        if (s.getMinAge() != null && s.getMaxAge() != null) return s.getMinAge() + "-" + s.getMaxAge() + " years";
        if (s.getMinAge() != null) return s.getMinAge() + "+ years";
        return "up to " + s.getMaxAge() + " years";
    }

    static String label(Occupation o) {
        return o.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
