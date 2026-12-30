package com.yojanasathi.scheme;

import com.yojanasathi.common.AreaType;
import com.yojanasathi.common.BenefitType;
import com.yojanasathi.common.Category;
import com.yojanasathi.common.EnumSetCsvConverter;
import com.yojanasathi.common.Gender;
import com.yojanasathi.common.Occupation;
import com.yojanasathi.common.PipeListConverter;
import com.yojanasathi.common.SchemeLevel;
import com.yojanasathi.common.SocialCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "schemes")
public class Scheme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(name = "short_description", nullable = false)
    private String shortDescription;

    private String details;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SchemeLevel level;

    /** Null for central schemes; two-letter state/UT code for state schemes. */
    @Column(name = "state_code")
    private String stateCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "benefit_type", nullable = false)
    private BenefitType benefitType;

    @Column(name = "benefit_amount")
    private Long benefitAmount;

    @Column(name = "benefit_text", nullable = false)
    private String benefitText;

    @Convert(converter = PipeListConverter.class)
    private List<String> documents = new ArrayList<>();

    @Column(name = "how_to_apply")
    private String howToApply;

    @Column(name = "official_url")
    private String officialUrl;

    // ----- Eligibility rules (null / empty = no restriction) -----
    @Column(name = "min_age")
    private Integer minAge;

    @Column(name = "max_age")
    private Integer maxAge;

    @Column(name = "max_annual_income")
    private Long maxAnnualIncome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Gender gender = Gender.ANY;

    @Convert(converter = EnumSetCsvConverter.OccupationSet.class)
    private Set<Occupation> occupations = EnumSet.noneOf(Occupation.class);

    @Convert(converter = EnumSetCsvConverter.SocialCategorySet.class)
    @Column(name = "social_categories")
    private Set<SocialCategory> socialCategories = EnumSet.noneOf(SocialCategory.class);

    @Enumerated(EnumType.STRING)
    @Column(name = "area_type", nullable = false)
    private AreaType areaType = AreaType.ANY;

    @Column(name = "requires_disability", nullable = false)
    private boolean requiresDisability;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "last_verified_on")
    private LocalDate lastVerifiedOn;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getShortDescription() { return shortDescription; }
    public void setShortDescription(String shortDescription) { this.shortDescription = shortDescription; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public SchemeLevel getLevel() { return level; }
    public void setLevel(SchemeLevel level) { this.level = level; }
    public String getStateCode() { return stateCode; }
    public void setStateCode(String stateCode) { this.stateCode = stateCode; }
    public BenefitType getBenefitType() { return benefitType; }
    public void setBenefitType(BenefitType benefitType) { this.benefitType = benefitType; }
    public Long getBenefitAmount() { return benefitAmount; }
    public void setBenefitAmount(Long benefitAmount) { this.benefitAmount = benefitAmount; }
    public String getBenefitText() { return benefitText; }
    public void setBenefitText(String benefitText) { this.benefitText = benefitText; }
    public List<String> getDocuments() { return documents; }
    public void setDocuments(List<String> documents) { this.documents = documents == null ? new ArrayList<>() : documents; }
    public String getHowToApply() { return howToApply; }
    public void setHowToApply(String howToApply) { this.howToApply = howToApply; }
    public String getOfficialUrl() { return officialUrl; }
    public void setOfficialUrl(String officialUrl) { this.officialUrl = officialUrl; }
    public Integer getMinAge() { return minAge; }
    public void setMinAge(Integer minAge) { this.minAge = minAge; }
    public Integer getMaxAge() { return maxAge; }
    public void setMaxAge(Integer maxAge) { this.maxAge = maxAge; }
    public Long getMaxAnnualIncome() { return maxAnnualIncome; }
    public void setMaxAnnualIncome(Long maxAnnualIncome) { this.maxAnnualIncome = maxAnnualIncome; }
    public Gender getGender() { return gender; }
    public void setGender(Gender gender) { this.gender = gender == null ? Gender.ANY : gender; }
    public Set<Occupation> getOccupations() { return occupations; }
    public void setOccupations(Set<Occupation> occupations) { this.occupations = occupations == null || occupations.isEmpty() ? EnumSet.noneOf(Occupation.class) : EnumSet.copyOf(occupations); }
    public Set<SocialCategory> getSocialCategories() { return socialCategories; }
    public void setSocialCategories(Set<SocialCategory> socialCategories) { this.socialCategories = socialCategories == null || socialCategories.isEmpty() ? EnumSet.noneOf(SocialCategory.class) : EnumSet.copyOf(socialCategories); }
    public AreaType getAreaType() { return areaType; }
    public void setAreaType(AreaType areaType) { this.areaType = areaType == null ? AreaType.ANY : areaType; }
    public boolean isRequiresDisability() { return requiresDisability; }
    public void setRequiresDisability(boolean requiresDisability) { this.requiresDisability = requiresDisability; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public LocalDate getLastVerifiedOn() { return lastVerifiedOn; }
    public void setLastVerifiedOn(LocalDate lastVerifiedOn) { this.lastVerifiedOn = lastVerifiedOn; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
