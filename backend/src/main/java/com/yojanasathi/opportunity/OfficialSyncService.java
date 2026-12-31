package com.yojanasathi.opportunity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.w3c.dom.Element;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

@Service
public class OfficialSyncService {
    private static final Logger log = LoggerFactory.getLogger(OfficialSyncService.class);
    private static final int MAX_BYTES = 2_000_000;
    private final JdbcTemplate jdbc;
    private final boolean enabled;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public OfficialSyncService(JdbcTemplate jdbc, @Value("${app.sync.enabled:true}") boolean enabled) {
        this.jdbc = jdbc; this.enabled = enabled;
    }

    @Scheduled(cron = "${app.sync.cron:0 0 6,18 * * *}", zone = "Asia/Kolkata")
    public void scheduled() { if (enabled) run(); }

    @org.springframework.scheduling.annotation.Async
    public void runAsync() { run(); }

    /** A bounded DB lease, including across replicas; a crashed instance eventually releases itself. */
    public boolean run() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (jdbc.update("UPDATE official_sync_lock SET lease_until=? WHERE id=1 AND lease_until<=?",
                now.plusMinutes(20), now) != 1) return false;
        try {
            for (var source : OfficialSources.SOURCES) {
                if (source.feedType().equals("LINK")) continue;
                int inserted = 0;
                try {
                    if (!OfficialSources.isOfficial(source.url())) throw new IllegalArgumentException("Unapproved source URL");
                    var response = http.send(HttpRequest.newBuilder(URI.create(source.url()))
                            .timeout(Duration.ofSeconds(20)).header("User-Agent", "YojanaSathi/1.1 government-notice-monitor")
                            .GET().build(), HttpResponse.BodyHandlers.ofInputStream());
                    byte[] bytes;
                    try (var input = response.body()) {
                        if (response.statusCode() != 200) throw new IllegalStateException("HTTP " + response.statusCode());
                        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
                            var read = executor.submit(() -> input.readNBytes(MAX_BYTES + 1));
                            try { bytes = read.get(20, java.util.concurrent.TimeUnit.SECONDS); }
                            catch (java.util.concurrent.TimeoutException e) { input.close(); read.cancel(true); throw e; }
                        }
                    }
                    if (bytes.length > MAX_BYTES) throw new IllegalStateException("Source response is too large");
                    var notices = source.feedType().equals("RSS") ? parseRss(bytes) : parseHtml(bytes, source.url());
                    for (Notice notice : notices.stream().limit(200).toList()) {
                        String title = notice.title().replaceAll("\\s+", " ").trim();
                        if (title.length() < 12 || !OfficialSources.isOfficial(notice.url())) continue;
                        String text = title.toLowerCase(Locale.ROOT);
                        boolean relevant = source.kind().equals("SCHEME")
                                ? text.matches(".*(scheme|yojana|benefit|welfare|scholarship|pension|subsidy|योजना|పథకం).*")
                                : text.matches(".*(recruit|vacanc|advertisement|notification|appointment|posts|application).*");
                        if (!relevant) continue;
                        String key = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                                .digest((source.name()+"\n"+notice.url()+"\n"+title).getBytes(StandardCharsets.UTF_8)));
                        if (jdbc.queryForObject("SELECT COUNT(*) FROM official_updates WHERE fingerprint=?", Integer.class, key) == 0) {
                            jdbc.update("INSERT INTO official_updates(fingerprint,kind,source_name,state_code,title,official_url,discovered_at,review_status) VALUES (?,?,?,?,?,?,?,?)",
                                    key, source.kind(), source.name(), source.stateCode(), title.substring(0, Math.min(title.length(),500)),
                                    notice.url(), LocalDateTime.now(ZoneOffset.UTC), "PENDING");
                            inserted++;
                        }
                    }
                    record(source.name(), "OK", inserted, "Source checked; discovered items require review");
                } catch (Exception ex) {
                    log.warn("Official source {} could not be checked: {}", source.name(), ex.getClass().getSimpleName());
                    record(source.name(), "FAILED", inserted, ex.getClass().getSimpleName());
                    if (ex instanceof InterruptedException) { Thread.currentThread().interrupt(); break; }
                }
            }
            return true;
        } finally {
            jdbc.update("UPDATE official_sync_lock SET lease_until=? WHERE id=1", LocalDateTime.now(ZoneOffset.UTC));
        }
    }

    private void record(String source, String result, int n, String note) {
        jdbc.update("INSERT INTO official_sync_runs(source_name,checked_at,result,discovered_count,note) VALUES (?,?,?,?,?)",
                source, LocalDateTime.now(ZoneOffset.UTC), result, n, note);
    }

    record Notice(String title, String url) {}

    static List<Notice> parseRss(byte[] data) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setExpandEntityReferences(false);
        var doc = factory.newDocumentBuilder().parse(new ByteArrayInputStream(data));
        var list = doc.getElementsByTagName("item");
        List<Notice> out = new ArrayList<>();
        for (int i=0; i<Math.min(list.getLength(),300); i++) {
            Element e = (Element) list.item(i);
            var titles = e.getElementsByTagName("title");
            var links = e.getElementsByTagName("link");
            if (titles.getLength()>0 && links.getLength()>0) out.add(new Notice(titles.item(0).getTextContent(),links.item(0).getTextContent().trim()));
        }
        return out;
    }

    static List<Notice> parseHtml(byte[] data, String base) throws Exception {
        List<Notice> out = new ArrayList<>();
        new ParserDelegator().parse(new StringReader(new String(data, StandardCharsets.UTF_8)), new HTMLEditorKit.ParserCallback() {
            private String href;
            private StringBuilder title;
            @Override public void handleStartTag(HTML.Tag tag, MutableAttributeSet attrs, int pos) {
                if (tag == HTML.Tag.A) {
                    Object value = attrs.getAttribute(HTML.Attribute.HREF);
                    href = value == null ? null : value.toString(); title = new StringBuilder();
                }
            }
            @Override public void handleText(char[] value, int pos) { if (href != null && title != null && title.length() < 1000) title.append(value).append(' '); }
            @Override public void handleEndTag(HTML.Tag tag, int pos) {
                if (tag == HTML.Tag.A && href != null && title != null && out.size() < 500) {
                    try { String url = URI.create(base).resolve(href).toString(); if (OfficialSources.isOfficial(url)) out.add(new Notice(title.toString(),url)); }
                    catch (IllegalArgumentException ignored) { }
                    href=null; title=null;
                }
            }
        }, true);
        return out;
    }
}
