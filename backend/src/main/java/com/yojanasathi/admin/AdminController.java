package com.yojanasathi.admin;

import com.yojanasathi.application.ApplicationDtos.AdminApplicationView;
import com.yojanasathi.application.ApplicationDtos.UpdateApplicationRequest;
import com.yojanasathi.application.ApplicationService;
import com.yojanasathi.application.BenefitApplication;
import com.yojanasathi.ai.AiClient;
import com.yojanasathi.ai.AiDtos.SchemeDraftRequest;
import com.yojanasathi.ai.AiDtos.SchemeDraftResult;
import com.yojanasathi.common.Category;
import com.yojanasathi.scheme.SchemeDto;
import com.yojanasathi.scheme.SchemeRequest;
import com.yojanasathi.scheme.SchemeService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
        static <T> PageResponse<T> of(Page<T> p) {
            return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
        }
    }

    public record ActiveRequest(boolean active) {
    }

    private final SchemeService schemeService;
    private final ApplicationService applicationService;
    private final AdminStatsService statsService;
    private final AiClient aiClient;

    public AdminController(SchemeService schemeService, ApplicationService applicationService,
                           AdminStatsService statsService, AiClient aiClient) {
        this.schemeService = schemeService;
        this.applicationService = applicationService;
        this.statsService = statsService;
        this.aiClient = aiClient;
    }

    @GetMapping("/me")
    public Map<String, String> me(java.security.Principal principal) {
        return Map.of("username", principal.getName());
    }

    @GetMapping("/stats")
    public AdminStatsService.Stats stats() {
        return statsService.stats();
    }

    // ----- Schemes -----

    @GetMapping("/schemes")
    public List<SchemeDto> schemes(@RequestParam(required = false) Category category,
                                   @RequestParam(required = false) String state,
                                   @RequestParam(required = false) String q) {
        return schemeService.search(category, state, q, true);
    }

    @GetMapping("/schemes/{id}")
    public SchemeDto scheme(@PathVariable Long id) {
        return schemeService.get(id);
    }

    @PostMapping("/schemes")
    @ResponseStatus(HttpStatus.CREATED)
    public SchemeDto createScheme(@Valid @RequestBody SchemeRequest request) {
        return schemeService.create(request);
    }

    @PutMapping("/schemes/{id}")
    public SchemeDto updateScheme(@PathVariable Long id, @Valid @RequestBody SchemeRequest request) {
        return schemeService.update(id, request);
    }

    @PatchMapping("/schemes/{id}/active")
    public SchemeDto setActive(@PathVariable Long id, @RequestBody ActiveRequest request) {
        return schemeService.setActive(id, request.active());
    }

    // ----- Applications -----

    @GetMapping("/applications")
    public PageResponse<AdminApplicationView> applications(@RequestParam(required = false) BenefitApplication.Status status,
                                                           @RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(applicationService.list(status, page, size));
    }

    @PatchMapping("/applications/{id}")
    public AdminApplicationView updateApplication(@PathVariable Long id, @Valid @RequestBody UpdateApplicationRequest request) {
        return applicationService.update(id, request);
    }

    // ----- AI helper -----

    /** Turns pasted scheme guidelines into a draft scheme for the admin to review (never auto-published). */
    @PostMapping("/ai/scheme-draft")
    public SchemeDraftResult schemeDraft(@Valid @RequestBody SchemeDraftRequest request) {
        return aiClient.schemeDraft(request);
    }

    @ExceptionHandler(AiClient.AiUnavailableException.class)
    public ResponseEntity<Map<String, Object>> aiUnavailable(AiClient.AiUnavailableException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", 503, "error", "AI service is not reachable. Start ai-service and try again."));
    }
}
