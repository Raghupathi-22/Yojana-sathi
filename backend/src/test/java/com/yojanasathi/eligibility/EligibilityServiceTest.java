package com.yojanasathi.eligibility;

import com.yojanasathi.common.AreaType;
import com.yojanasathi.common.BenefitType;
import com.yojanasathi.common.Category;
import com.yojanasathi.common.Gender;
import com.yojanasathi.common.Occupation;
import com.yojanasathi.common.SchemeLevel;
import com.yojanasathi.scheme.Scheme;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EligibilityServiceTest {

    private final EligibilityService service = new EligibilityService(null, null);

    private static Scheme scheme(String code, BenefitType type, Long amount) {
        Scheme s = new Scheme();
        s.setCode(code);
        s.setName(code);
        s.setShortDescription(code);
        s.setBenefitText(code);
        s.setCategory(Category.SOCIAL_WELFARE);
        s.setLevel(SchemeLevel.CENTRAL);
        s.setBenefitType(type);
        s.setBenefitAmount(amount);
        return s;
    }

    private static CitizenProfile profile(int age, Long income, Occupation occupation) {
        return new CitizenProfile(age, Gender.FEMALE, "TS", income, occupation, null, AreaType.RURAL, false);
    }

    @Test
    void rejectsWhenAgeOutsideLimits() {
        Scheme s = scheme("PMJJBY", BenefitType.INSURANCE_COVER, 200000L);
        s.setMinAge(18);
        s.setMaxAge(50);

        assertThat(service.evaluate(s, profile(51, 50000L, null))).isEmpty();
        assertThat(service.evaluate(s, profile(17, 50000L, null))).isEmpty();
        assertThat(service.evaluate(s, profile(50, 50000L, null))).isPresent();
    }

    @Test
    void unknownFieldsBecomeVerificationNotesInsteadOfRejections() {
        Scheme s = scheme("PM_KISAN", BenefitType.CASH_YEARLY, 6000L);
        s.setOccupations(Set.of(Occupation.FARMER));
        s.setMaxAnnualIncome(250000L);

        var match = service.evaluate(s, new CitizenProfile(30, null, "TS", null, null, null, null, null));

        assertThat(match).isPresent();
        assertThat(match.get().toVerify()).contains(
                "Family income must be at most Rs 2,50,000 per year", "Only for: farmer",
                "Confirm land ownership and official exclusion criteria, including tax status");
    }

    @Test
    void rejectsKnownMismatchesForIncomeOccupationGenderAndArea() {
        Scheme s = scheme("X", BenefitType.SERVICE, null);
        s.setMaxAnnualIncome(100000L);
        assertThat(service.evaluate(s, profile(30, 100001L, null))).isEmpty();

        Scheme farmers = scheme("F", BenefitType.SERVICE, null);
        farmers.setOccupations(Set.of(Occupation.FARMER));
        assertThat(service.evaluate(farmers, profile(30, 0L, Occupation.STUDENT))).isEmpty();

        Scheme men = scheme("M", BenefitType.SERVICE, null);
        men.setGender(Gender.MALE);
        assertThat(service.evaluate(men, profile(30, 0L, null))).isEmpty();

        Scheme urban = scheme("U", BenefitType.SERVICE, null);
        urban.setAreaType(AreaType.URBAN);
        assertThat(service.evaluate(urban, profile(30, 0L, null))).isEmpty();
    }

    @Test
    void stateSchemesOnlyMatchResidentsOfThatState() {
        Scheme s = scheme("TS_ONLY", BenefitType.ONE_TIME, 100116L);
        s.setLevel(SchemeLevel.STATE);
        s.setStateCode("TS");

        assertThat(service.evaluate(s, profile(25, 0L, null))).isPresent();
        assertThat(service.evaluate(s, new CitizenProfile(25, Gender.FEMALE, "ap", 0L, null, null, null, false))).isEmpty();
    }

    @Test
    void summaryKeepsCashInsuranceAndLoansSeparate() {
        CitizenProfile p = profile(30, 0L, null);
        List<EligibilityResponse.SchemeMatch> matches = List.of(
                service.evaluate(scheme("A", BenefitType.CASH_YEARLY, 6000L), p).orElseThrow(),
                service.evaluate(scheme("B", BenefitType.CASH_YEARLY, 2400L), p).orElseThrow(),
                service.evaluate(scheme("C", BenefitType.INSURANCE_COVER, 200000L), p).orElseThrow(),
                service.evaluate(scheme("D", BenefitType.LOAN, 50000L), p).orElseThrow(),
                service.evaluate(scheme("E", BenefitType.LOAN, 300000L), p).orElseThrow(),
                service.evaluate(scheme("F", BenefitType.PENSION_MONTHLY, 3000L), p).orElseThrow());

        var summary = EligibilityService.summarize(matches);

        assertThat(summary.schemeCount()).isEqualTo(6);
        assertThat(summary.yearlyCash()).isEqualTo(8400);
        assertThat(summary.insuranceCover()).isEqualTo(200000);
        assertThat(summary.maxLoan()).isEqualTo(300000);
        assertThat(summary.pensionSchemes()).isEqualTo(1);
    }
}
