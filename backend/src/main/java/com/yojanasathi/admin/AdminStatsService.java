package com.yojanasathi.admin;

import com.yojanasathi.application.BenefitApplicationRepository;
import com.yojanasathi.eligibility.EligibilityCheckRepository;
import com.yojanasathi.scheme.SchemeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminStatsService {

    public record Stats(long totalSchemes,
                        long activeSchemes,
                        long totalApplications,
                        Map<String, Long> applicationsByStatus,
                        Map<String, Long> applicationsByScheme,
                        long totalChecks,
                        long checksLast7Days,
                        Map<String, Long> checksByState,
                        Map<String, Long> checksByChannel) {
    }

    private final SchemeRepository schemes;
    private final BenefitApplicationRepository applications;
    private final EligibilityCheckRepository checks;

    public AdminStatsService(SchemeRepository schemes, BenefitApplicationRepository applications,
                             EligibilityCheckRepository checks) {
        this.schemes = schemes;
        this.applications = applications;
        this.checks = checks;
    }

    @Transactional(readOnly = true)
    public Stats stats() {
        return new Stats(
                schemes.count(),
                schemes.countByActiveTrueAndLastVerifiedOnIsNotNull(),
                applications.count(),
                toMap(applications.countByStatus(), 0),
                toMap(applications.countByScheme(), 10),
                checks.count(),
                checks.countByCreatedAtAfter(LocalDateTime.now().minusDays(7)),
                toMap(checks.countByState(), 10),
                toMap(checks.countByChannel(), 0));
    }

    private static Map<String, Long> toMap(List<Object[]> rows, int limit) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (Object[] row : rows) {
            if (limit > 0 && map.size() >= limit) {
                break;
            }
            map.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        return map;
    }
}
