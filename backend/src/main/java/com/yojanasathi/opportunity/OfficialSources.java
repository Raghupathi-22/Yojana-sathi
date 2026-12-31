package com.yojanasathi.opportunity;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/** Curated government domains; adding another adapter requires source-specific verification. */
public final class OfficialSources {
    private OfficialSources() {}
    public record Source(String name, String stateCode, String kind, String url, String feedType) {}
    public static final List<Source> SOURCES = List.of(
            new Source("Press Information Bureau", null, "SCHEME", "https://pib.gov.in/RssMain.aspx?ModId=6&Lang=1&Regid=1", "RSS"),
            new Source("myScheme", null, "SCHEME", "https://www.myscheme.gov.in/", "LINK"),
            new Source("UPSC recruitment advertisements", null, "JOB", "https://www.upsc.gov.in/advertisements/", "HTML"),
            new Source("National Career Service — government vacancy portals", null, "JOB", "https://www.ncs.gov.in/pages/govt-job-vacancies.aspx", "LINK"),
            new Source("Staff Selection Commission", null, "JOB", "https://ssc.gov.in/", "LINK"),
            new Source("Telangana Public Service Commission", "TS", "JOB", "https://www.tgpsc.gov.in/", "LINK"),
            new Source("Hyderabad district recruitment", "TS", "JOB", "https://hyderabad.telangana.gov.in/notice_category/recruitment/", "HTML"),
            new Source("Mahabubabad district recruitment", "TS", "JOB", "https://mahabubabad.telangana.gov.in/notice_category/recruitment/", "HTML"),
            new Source("Andhra Pradesh Public Service Commission", "AP", "JOB", "https://psc.ap.gov.in/", "LINK")
    );

    public static boolean isOfficial(String url) {
        if (url == null || url.length() > 700) return false;
        try {
            URI u = URI.create(url);
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            return "https".equals(u.getScheme()) && u.getUserInfo() == null
                    && (u.getPort() == -1 || u.getPort() == 443)
                    && (host.endsWith(".gov.in") || host.endsWith(".nic.in") || host.equals("gov.in")
                    || host.equals("nic.in"));
        } catch (IllegalArgumentException e) { return false; }
    }
}
