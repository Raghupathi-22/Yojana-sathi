package com.yojanasathi.eligibility;

import com.yojanasathi.scheme.SchemeDto;

import java.util.List;

public record EligibilityResponse(Summary summary, List<SchemeMatch> matches) {

    /** A scheme the citizen qualifies for, with plain-language reasons (builds trust). */
    public record SchemeMatch(SchemeDto scheme, List<String> reasons, List<String> toVerify, String status) {
        public SchemeMatch(SchemeDto scheme, List<String> reasons, List<String> toVerify) {
            this(scheme, reasons, toVerify, toVerify.isEmpty() ? "LIKELY_ELIGIBLE" : "NEEDS_VERIFICATION");
        }
    }

    /**
     * Totals are kept separate on purpose: adding insurance cover or loan limits to cash
     * would overstate what the citizen actually receives.
     */
    public record Summary(int schemeCount,
                          long yearlyCash,
                          long oneTimeCash,
                          long insuranceCover,
                          long maxLoan,
                          int pensionSchemes) {
    }
}
