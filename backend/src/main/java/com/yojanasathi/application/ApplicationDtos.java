package com.yojanasathi.application;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class ApplicationDtos {

    private ApplicationDtos() {
    }

    public record CreateApplicationRequest(
            @NotNull Long schemeId,
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Pattern(regexp = "[6-9][0-9]{9}", message = "must be a 10-digit Indian mobile number") String phone,
            @NotBlank @Pattern(regexp = "[A-Za-z]{2}", message = "must be a 2-letter state code") String stateCode,
            @NotBlank @Size(max = 80) String district,
            @Pattern(regexp = "en|hi|te", message = "must be en, hi or te") String preferredLanguage,
            @AssertTrue(message = "consent is required to contact you") boolean consentGiven) {
    }

    /** Public tracking view: no personal data, so a leaked tracking code exposes nothing sensitive. */
    public record TrackingResponse(String trackingCode, String schemeName, BenefitApplication.Status status,
                                   LocalDateTime createdAt, LocalDateTime updatedAt) {
        static TrackingResponse from(BenefitApplication a) {
            return new TrackingResponse(a.getTrackingCode(), a.getScheme().getName(), a.getStatus(),
                    a.getCreatedAt(), a.getUpdatedAt());
        }
    }

    public record AdminApplicationView(Long id, String trackingCode, Long schemeId, String schemeName, String fullName,
                                       String phone, String stateCode, String district, String preferredLanguage,
                                       BenefitApplication.Status status, String adminNotes,
                                       LocalDateTime createdAt, LocalDateTime updatedAt) {
        static AdminApplicationView from(BenefitApplication a) {
            return new AdminApplicationView(a.getId(), a.getTrackingCode(), a.getScheme().getId(), a.getScheme().getName(),
                    a.getFullName(), a.getPhone(), a.getStateCode(), a.getDistrict(), a.getPreferredLanguage(),
                    a.getStatus(), a.getAdminNotes(), a.getCreatedAt(), a.getUpdatedAt());
        }
    }

    public record UpdateApplicationRequest(@NotNull BenefitApplication.Status status,
                                           @Size(max = 1000) String adminNotes) {
    }
}
