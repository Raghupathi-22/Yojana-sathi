package com.yojanasathi.eligibility;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Anonymous record of an eligibility check, used only for admin analytics. */
@Entity
@Table(name = "eligibility_checks")
public class EligibilityCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "state_code")
    private String stateCode;

    private String occupation;

    @Column(name = "age_band")
    private String ageBand;

    @Column(nullable = false)
    private String channel;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected EligibilityCheck() {
    }

    public EligibilityCheck(String stateCode, String occupation, String ageBand, String channel, int matchedCount) {
        this.stateCode = stateCode;
        this.occupation = occupation;
        this.ageBand = ageBand;
        this.channel = channel;
        this.matchedCount = matchedCount;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getStateCode() { return stateCode; }
    public String getOccupation() { return occupation; }
    public String getAgeBand() { return ageBand; }
    public String getChannel() { return channel; }
    public int getMatchedCount() { return matchedCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
