package com.yojanasathi.application;

import com.yojanasathi.application.ApplicationDtos.AdminApplicationView;
import com.yojanasathi.application.ApplicationDtos.CreateApplicationRequest;
import com.yojanasathi.application.ApplicationDtos.TrackingResponse;
import com.yojanasathi.application.ApplicationDtos.UpdateApplicationRequest;
import com.yojanasathi.common.NotFoundException;
import com.yojanasathi.scheme.Scheme;
import com.yojanasathi.scheme.SchemeService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Locale;

@Service
public class ApplicationService {

    // No 0/O/1/I so codes are easy to read out over the phone.
    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private final BenefitApplicationRepository repository;
    private final SchemeService schemeService;

    public ApplicationService(BenefitApplicationRepository repository, SchemeService schemeService) {
        this.repository = repository;
        this.schemeService = schemeService;
    }

    @Transactional
    public TrackingResponse create(CreateApplicationRequest request) {
        Scheme scheme = schemeService.getEntity(request.schemeId());
        if (!scheme.isActive() || scheme.getLastVerifiedOn() == null) {
            throw new IllegalArgumentException("This scheme is not open for applications");
        }
        BenefitApplication a = new BenefitApplication();
        a.setTrackingCode(newTrackingCode());
        a.setScheme(scheme);
        a.setFullName(request.fullName().trim());
        a.setPhone(request.phone());
        a.setStateCode(request.stateCode().toUpperCase(Locale.ROOT));
        a.setDistrict(request.district().trim());
        a.setPreferredLanguage(request.preferredLanguage() == null ? "en" : request.preferredLanguage());
        a.setConsentGiven(request.consentGiven());
        return TrackingResponse.from(repository.save(a));
    }

    @Transactional(readOnly = true)
    public TrackingResponse track(String code) {
        return repository.findByTrackingCode(code.trim().toUpperCase(Locale.ROOT))
                .map(TrackingResponse::from)
                .orElseThrow(() -> new NotFoundException("No application found with this tracking code"));
    }

    @Transactional(readOnly = true)
    public Page<AdminApplicationView> list(BenefitApplication.Status status, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        Page<BenefitApplication> result = status == null
                ? repository.findAllByOrderByCreatedAtDesc(pageable)
                : repository.findByStatusOrderByCreatedAtDesc(status, pageable);
        return result.map(AdminApplicationView::from);
    }

    @Transactional
    public AdminApplicationView update(Long id, UpdateApplicationRequest request) {
        BenefitApplication a = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Application " + id + " not found"));
        a.setStatus(request.status());
        a.setAdminNotes(request.adminNotes());
        return AdminApplicationView.from(repository.save(a));
    }

    private String newTrackingCode() {
        String code;
        do {
            StringBuilder sb = new StringBuilder("YS-");
            for (int i = 0; i < 8; i++) {
                sb.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
            }
            code = sb.toString();
        } while (repository.existsByTrackingCode(code));
        return code;
    }
}
