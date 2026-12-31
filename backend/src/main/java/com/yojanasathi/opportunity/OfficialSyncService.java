package com.yojanasathi.opportunity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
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
    private final boolean initialBackfillEnabled;
    private final long sourceDelayMillis;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public OfficialSyncService(JdbcTemplate jdbc, @Value("${app.sync.enabled:true}") boolean enabled,
                               @Value("${app.sync.initial-backfill-enabled:true}") boolean initialBackfillEnabled,
                               @Value("${app.sync.source-delay-ms:1000}") long sourceDelayMillis) {
        this.jdbc = jdbc;
        this.enabled = enabled;
        this.initialBackfillEnabled = initialBackfillEnabled;
        this.sourceDelayMillis = Math.max(0, sourceDelayMillis);
    }

    private static Integer vacancyCount(String title) {
        var matcher=java.util.regex.Pattern.compile(
                "(?i)\\(\\s*(\\d{1,5})\\s*\\)\\s*(?:posts?|contract|temporary|outsourcing|vacancies|vacancy)|\\b(\\d{1,5})\\s+(?:posts?|vacancies)\\b")
                .matcher(title);
        if (!matcher.find()) return null;
        String value=matcher.group(1)!=null?matcher.group(1):matcher.group(2);
        try { return Integer.valueOf(value); }
        catch (NumberFormatException ex) { return null; }
    }

    @Scheduled(cron = "${app.sync.jobs-cron:0 0 */6 * * *}", zone = "Asia/Kolkata")
    public void scheduledJobs() { if (enabled) run(java.util.Set.of("JOB")); }

    @Scheduled(cron = "${app.sync.schemes-cron:0 0 6,18 * * *}", zone = "Asia/Kolkata")
    public void scheduledSchemes() { if (enabled) run(java.util.Set.of("SCHEME")); }

    @EventListener(ApplicationReadyEvent.class)
    public void initialBackfill() { if (enabled && initialBackfillEnabled) runAsync(); }

    @org.springframework.scheduling.annotation.Async
    public void runAsync() { run(); }

    /** A bounded DB lease, including across replicas; a crashed instance eventually releases itself. */
    public boolean run() {
        return run(java.util.Set.of("JOB", "SCHEME"));
    }

    boolean run(java.util.Set<String> kinds) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (jdbc.update("UPDATE official_sync_lock SET lease_until=? WHERE id=1 AND lease_until<=?",
                now.plusMinutes(60), now) != 1) return false;
        try {
            for (var source : OfficialSources.SOURCES) {
                if (!kinds.contains(source.kind())) continue;
                if (source.feedType().equals("LINK")) {
                    record(source.name(), "SKIPPED", 0, 0, 0, 0,
                            "Link-only source; no verified feed or permitted adapter is configured");
                    continue;
                }
                int discovered = 0;
                int imported = 0;
                int published = 0;
                int pending = 0;
                try {
                    jdbc.update("UPDATE official_sync_lock SET lease_until=? WHERE id=1",
                            LocalDateTime.now(ZoneOffset.UTC).plusMinutes(60));
                    if (!OfficialSources.isOfficial(source.url())) throw new IllegalArgumentException("Unapproved source URL");
                    if (sourceDelayMillis > 0) Thread.sleep(sourceDelayMillis);
                    byte[] bytes=fetchBytes(source.url());
                    var notices = source.feedType().equals("ESIC_HTML") ? fetchEsicPages(bytes,source.url())
                            : source.feedType().equals("RSS") ? parseRss(bytes)
                            : source.feedType().equals("DISTRICT_HTML") ? parseDistrictHtml(bytes, source.url())
                            : source.feedType().equals("AIIMS_HTML") ? parseAiimsRecruitment(bytes,source.url())
                            : parseHtml(bytes, source.url());
                    for (Notice notice : notices.stream().limit(200).toList()) {
                        String title = notice.title().replaceAll("\\s+", " ").trim();
                        if (title.length() < 12 || !OfficialSources.isOfficial(notice.url())) continue;
                        String text = title.toLowerCase(Locale.ROOT);
                        boolean relevant = source.kind().equals("SCHEME")
                                ? text.matches(".*(scheme|yojana|benefit|welfare|scholarship|pension|subsidy|योजना|పథకం).*")
                                : text.matches(".*(recruit|vacanc|advertisement|notification|appointment|posts|application).*");
                        if (!relevant) continue;
                        discovered++;
                        boolean publishJob = source.kind().equals("JOB")
                                && (source.feedType().equals("HTML") || source.feedType().equals("DISTRICT_HTML")
                                || source.feedType().equals("AIIMS_HTML") || source.feedType().equals("ESIC_HTML"))
                                && OfficialSources.isRecruitmentNoticeTitle(title);
                        if (publishJob) {
                            if (publishOfficialJob(source, notice)) {
                                imported++;
                                published++;
                            }
                        }
                        String key = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                                .digest((source.name()+"\n"+notice.url()+"\n"+title).getBytes(StandardCharsets.UTF_8)));
                        if (jdbc.queryForObject("SELECT COUNT(*) FROM official_updates WHERE fingerprint=?", Integer.class, key) == 0) {
                            jdbc.update("INSERT INTO official_updates(fingerprint,kind,source_name,state_code,title,official_url,discovered_at,review_status) VALUES (?,?,?,?,?,?,?,?)",
                                    key, source.kind(), source.name(), notice.postingStateCode()==null?source.stateCode():notice.postingStateCode(),
                                    title.substring(0, Math.min(title.length(),500)),
                                    notice.url(), LocalDateTime.now(ZoneOffset.UTC), publishJob ? "PUBLISHED" : "PENDING");
                            if (!publishJob) pending++;
                        } else if (publishJob) {
                            jdbc.update("UPDATE official_updates SET review_status='PUBLISHED' WHERE fingerprint=? AND review_status='PENDING'", key);
                        }
                    }
                    record(source.name(), "OK", discovered, imported, published, pending,
                            "Official notices are published when the title and source URL pass validation; other items remain pending review");
                } catch (Exception ex) {
                    log.warn("Official source {} could not be checked: {}", source.name(), ex.getClass().getSimpleName());
                    record(source.name(), "FAILED", discovered, imported, published, pending,
                            ex.getClass().getSimpleName());
                    if (ex instanceof InterruptedException) { Thread.currentThread().interrupt(); break; }
                }
            }
            return true;
        } finally {
            jdbc.update("UPDATE official_sync_lock SET lease_until=? WHERE id=1", LocalDateTime.now(ZoneOffset.UTC));
        }
    }

    private HttpResponse<java.io.InputStream> fetch(String url) throws Exception {
        Exception lastFailure = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                var response = http.send(HttpRequest.newBuilder(URI.create(url))
                                .timeout(Duration.ofSeconds(20))
                                .header("User-Agent", "YojanaSathi/1.1 government-notice-monitor")
                                .GET().build(),
                        HttpResponse.BodyHandlers.ofInputStream());
                if ((response.statusCode() == 429 || response.statusCode() >= 500) && attempt < 2) {
                    response.body().close();
                    Thread.sleep(500L * (attempt + 1));
                    continue;
                }
                return response;
            } catch (java.io.IOException ex) {
                lastFailure = ex;
                if (attempt == 2) throw ex;
                Thread.sleep(500L * (attempt + 1));
            }
        }
        throw lastFailure == null ? new IllegalStateException("Could not fetch official source") : lastFailure;
    }

    private byte[] fetchBytes(String url) throws Exception {
        var response=fetch(url);
        byte[] bytes;
        try (var input=response.body()) {
            if (response.statusCode()!=200) throw new IllegalStateException("HTTP "+response.statusCode());
            try (var executor=java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
                var read=executor.submit(()->input.readNBytes(MAX_BYTES+1));
                try { bytes=read.get(20,java.util.concurrent.TimeUnit.SECONDS); }
                catch (java.util.concurrent.TimeoutException e) { input.close(); read.cancel(true); throw e; }
            }
        }
        if (bytes.length>MAX_BYTES) throw new IllegalStateException("Source response is too large");
        return bytes;
    }

    private List<Notice> fetchEsicPages(byte[] firstPage,String base) throws Exception {
        List<Notice> notices=new ArrayList<>(parseEsicRecruitment(firstPage,base));
        String html=new String(firstPage,StandardCharsets.UTF_8);
        var matcher=java.util.regex.Pattern.compile("(?i)/recruitments/index/page:(\\d+)").matcher(html);
        int lastPage=1;
        while (matcher.find()) lastPage=Math.max(lastPage,Integer.parseInt(matcher.group(1)));
        lastPage=Math.min(lastPage,20);
        for (int page=2;page<=lastPage;page++) {
            if (sourceDelayMillis>0) Thread.sleep(sourceDelayMillis);
            String url=URI.create(base).resolve("/recruitments/index/page:"+page).toString();
            if (!OfficialSources.isOfficial(url)||!URI.create(base).getHost().equalsIgnoreCase(URI.create(url).getHost()))
                throw new IllegalArgumentException("Unapproved ESIC pagination URL");
            notices.addAll(parseEsicRecruitment(fetchBytes(url),url));
        }
        java.util.LinkedHashMap<String,Notice> unique=new java.util.LinkedHashMap<>();
        for (Notice notice:notices) unique.putIfAbsent(notice.url(),notice);
        return List.copyOf(unique.values());
    }

    void publishOfficialJob(OfficialSources.Source source, String title, String officialUrl) throws Exception {
        publishOfficialJob(source,new Notice(title,officialUrl));
    }

    boolean publishOfficialJob(OfficialSources.Source source, Notice notice) throws Exception {
        String title=notice.title();
        String officialUrl=notice.url();
        if (!OfficialSources.isOfficial(source.url()) || !OfficialSources.isOfficial(officialUrl))
            throw new IllegalArgumentException("Unapproved source or notice URL");
        String organization = notice.organization()==null?source.organization():notice.organization();
        String notificationNumber = notice.notificationNumber()==null?notificationNumber(title):notice.notificationNumber();
        String district=notice.postingDistrict()==null?source.district():notice.postingDistrict();
        List<String> postingStates=notice.postingStateCode()==null?source.postingStates():List.of(notice.postingStateCode());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String identity = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(officialUrl.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)));
        String duplicateQuery = "SELECT id FROM job_postings WHERE official_url=? OR official_identity=?";
        List<Object> duplicateArgs = new ArrayList<>(List.of(officialUrl, identity));
        if (notificationNumber != null) {
            duplicateQuery += " OR (lower(organization)=? AND lower(notification_number)=?)";
            duplicateArgs.add(organization.toLowerCase(Locale.ROOT));
            duplicateArgs.add(notificationNumber.toLowerCase(Locale.ROOT));
        }
        duplicateQuery += " LIMIT 1";
        List<Long> existing = jdbc.query(duplicateQuery, (r, n) -> r.getLong(1), duplicateArgs.toArray());
        if (!existing.isEmpty()) {
            long jobId=existing.get(0);
            jdbc.update("UPDATE job_postings SET source_name=?,last_synced_at=?,employer_type=?,"
                            + "vacancies=COALESCE(?,vacancies),start_date=COALESCE(?,start_date),"
                            + "deadline=COALESCE(?,deadline),district=COALESCE(?,district),"
                            + "publication_status=CASE WHEN active=true AND publication_status<>'DETAILS_VERIFIED' "
                            + "THEN 'OFFICIAL_NOTICE' ELSE publication_status END,"
                            + "updated_at=? WHERE id=?",
                    source.name(), now, source.employerType(),notice.vacancies(),notice.startDate(),
                    notice.deadline(),district,now,jobId);
            for (String state:postingStates) {
                String locationDistrict=district==null?"":district;
                if (jdbc.queryForObject("SELECT COUNT(*) FROM job_posting_locations WHERE job_id=? AND state_code=? AND district=?",
                        Integer.class,jobId,state,locationDistrict)==0)
                    jdbc.update("INSERT INTO job_posting_locations(job_id,state_code,district) VALUES (?,?,?)",
                            jobId,state,locationDistrict);
            }
            return false;
        }
        jdbc.update("INSERT INTO job_postings(title,organization,state_code,notification_number,official_url,details,"
                        + "verified_on,active,updated_at,employment_type,source_name,last_synced_at,publication_status,"
                        + "official_identity,employer_type,start_date,deadline,district,vacancies) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                title.substring(0, Math.min(title.length(), 300)), organization, source.stateCode(), notificationNumber,
                officialUrl, "Refer to official notification.", LocalDate.now(ZoneId.of("Asia/Kolkata")), true, now,
                employmentType(title), source.name(), now, "OFFICIAL_NOTICE", identity,source.employerType(),
                notice.startDate(),notice.deadline(),district,notice.vacancies());
        Long jobId=jdbc.queryForObject("SELECT id FROM job_postings WHERE official_identity=?",Long.class,identity);
        for (String state:postingStates)
            jdbc.update("INSERT INTO job_posting_locations(job_id,state_code,district) VALUES (?,?,?)",
                    jobId,state,district==null?"":district);
        return true;
    }

    private static String notificationNumber(String title) {
        var matcher = java.util.regex.Pattern.compile(
                "(?i)\\b(?:advertisement|notification|advt\\.?)\\s*(?:no\\.?|number)\\s*[:#-]?\\s*([A-Z0-9][A-Z0-9/._-]{2,})")
                .matcher(title);
        return matcher.find() ? matcher.group(1).substring(0, Math.min(matcher.group(1).length(), 100)) : null;
    }

    private static String employmentType(String title) {
        String text = title.toLowerCase(Locale.ROOT);
        if (text.contains("walk-in") || text.contains("walk in")) return "WALK_IN";
        if (text.contains("apprentice")) return "APPRENTICESHIP";
        if (text.contains("intern")) return "INTERNSHIP";
        if (text.contains("contract")) return "CONTRACT";
        if (text.contains("temporary")) return "TEMPORARY";
        if (text.contains("part-time") || text.contains("part time")) return "PART_TIME";
        return "UNKNOWN";
    }

    private void record(String source, String result, int discovered, int imported, int published, int pending, String note) {
        jdbc.update("INSERT INTO official_sync_runs(source_name,checked_at,result,discovered_count,imported_count,published_count,pending_count,note) VALUES (?,?,?,?,?,?,?,?)",
                source, LocalDateTime.now(ZoneOffset.UTC), result, discovered, imported, published, pending, note);
    }

    record Notice(String title, String url, LocalDate startDate, LocalDate deadline, Integer vacancies,
                  String organization, String postingStateCode, String postingDistrict, String notificationNumber) {
        Notice(String title,String url) { this(title,url,null,null,null,null,null,null,null); }
        Notice(String title,String url,LocalDate startDate,LocalDate deadline) {
            this(title,url,startDate,deadline,null,null,null,null,null);
        }
        Notice(String title,String url,LocalDate startDate,LocalDate deadline,Integer vacancies) {
            this(title,url,startDate,deadline,vacancies,null,null,null,null);
        }
    }

    static List<Notice> parseAiimsRecruitment(byte[] data,String base) throws Exception {
        List<Notice> out=new ArrayList<>();
        new ParserDelegator().parse(new StringReader(new String(data,StandardCharsets.UTF_8)),
                new HTMLEditorKit.ParserCallback() {
            private StringBuilder paragraph;
            private String section;
            private String href;
            private StringBuilder anchor;
            @Override public void handleStartTag(HTML.Tag tag,MutableAttributeSet attrs,int pos) {
                if (tag==HTML.Tag.P) paragraph=new StringBuilder();
                if (tag==HTML.Tag.A) {
                    Object value=attrs.getAttribute(HTML.Attribute.HREF);
                    href=value==null?null:value.toString(); anchor=new StringBuilder();
                }
            }
            @Override public void handleText(char[] value,int pos) {
                if (paragraph!=null) paragraph.append(value).append(' ');
                if (anchor!=null) anchor.append(value).append(' ');
            }
            @Override public void handleEndTag(HTML.Tag tag,int pos) {
                if (tag==HTML.Tag.P&&paragraph!=null) {
                    String text=paragraph.toString().replaceAll("\\s+"," ").trim();
                    if (text.matches("(?s)^\\d+\\).*")) section=text;
                    paragraph=null;
                } else if (tag==HTML.Tag.A&&anchor!=null) {
                    String label=anchor.toString().replaceAll("\\s+"," ").trim();
                    if (out.isEmpty()&&section!=null&&label.matches("(?is).*faculty.*advertisement.*")
                            &&href!=null) {
                        try {
                            String url=URI.create(base).resolve(href).toString();
                            if (OfficialSources.isOfficial(url)) out.add(new Notice(section,url));
                        } catch (IllegalArgumentException ignored) { }
                    }
                    href=null; anchor=null;
                }
            }
        },true);
        return out;
    }

    static List<Notice> parseDistrictHtml(byte[] data, String base) throws Exception {
        List<Notice> out=new ArrayList<>();
        new ParserDelegator().parse(new StringReader(new String(data,StandardCharsets.UTF_8)),
                new HTMLEditorKit.ParserCallback() {
            private List<StringBuilder> cells;
            private StringBuilder cell;
            private String href;
            private StringBuilder anchor;
            private final List<String[]> links=new ArrayList<>();
            @Override public void handleStartTag(HTML.Tag tag,MutableAttributeSet attrs,int pos) {
                if (tag==HTML.Tag.TR) { cells=new ArrayList<>(); cell=null; links.clear(); }
                else if (cells!=null&&(tag==HTML.Tag.TD||tag==HTML.Tag.TH)) cell=new StringBuilder();
                else if (tag==HTML.Tag.A&&cells!=null) {
                    Object value=attrs.getAttribute(HTML.Attribute.HREF);
                    href=value==null?null:value.toString(); anchor=new StringBuilder();
                }
            }
            @Override public void handleText(char[] value,int pos) {
                if (cell!=null) cell.append(value).append(' ');
                if (anchor!=null) anchor.append(value).append(' ');
            }
            @Override public void handleEndTag(HTML.Tag tag,int pos) {
                if (tag==HTML.Tag.A&&anchor!=null) {
                    if (href!=null) links.add(new String[]{href,anchor.toString().trim()});
                    href=null; anchor=null;
                } else if ((tag==HTML.Tag.TD||tag==HTML.Tag.TH)&&cell!=null) {
                    cells.add(cell); cell=null;
                } else if (tag==HTML.Tag.TR&&cells!=null) {
                    String title=cells.isEmpty()?"":cells.get(0).toString().replaceAll("\\s+"," ").trim();
                    String[] file=links.stream().filter(link->link[1].matches("(?is).*\\bview\\b.*"))
                            .findFirst().orElseGet(()->links.stream().filter(link->link[0].matches("(?i).*\\.pdf(?:[?#].*)?$"))
                                    .findFirst().orElse(null));
                    if (title.length()>=12&&file!=null&&out.size()<500) {
                        try {
                            String url=URI.create(base).resolve(file[0]).toString();
                            LocalDate start=parseDate(cells.size()>2?cells.get(2).toString():"");
                            LocalDate end=parseDate(cells.size()>3?cells.get(3).toString():"");
                            out.add(new Notice(title,url,start,end,vacancyCount(title)));
                        } catch (IllegalArgumentException ignored) { }
                    }
                    cells=null; cell=null; links.clear();
                }
            }
        },true);
        return out;
    }

    static List<Notice> parseEsicRecruitment(byte[] data,String base) throws Exception {
        List<Notice> out=new ArrayList<>();
        new ParserDelegator().parse(new StringReader(new String(data,StandardCharsets.UTF_8)),
                new HTMLEditorKit.ParserCallback() {
            private List<StringBuilder> cells;
            private StringBuilder cell;
            private String href;
            private StringBuilder anchor;
            private final List<String[]> links=new ArrayList<>();
            @Override public void handleStartTag(HTML.Tag tag,MutableAttributeSet attrs,int pos) {
                if (tag==HTML.Tag.TR) { cells=new ArrayList<>(); cell=null; links.clear(); }
                else if (cells!=null&&tag==HTML.Tag.TD) cell=new StringBuilder();
                else if (tag==HTML.Tag.A&&cells!=null) {
                    Object value=attrs.getAttribute(HTML.Attribute.HREF);
                    href=value==null?null:value.toString(); anchor=new StringBuilder();
                }
            }
            @Override public void handleText(char[] value,int pos) {
                if (cell!=null) cell.append(value).append(' ');
                if (anchor!=null) anchor.append(value).append(' ');
            }
            @Override public void handleEndTag(HTML.Tag tag,int pos) {
                if (tag==HTML.Tag.A&&anchor!=null) {
                    if (href!=null) links.add(new String[]{href,anchor.toString().replaceAll("\\s+"," ").trim()});
                    href=null; anchor=null;
                } else if (tag==HTML.Tag.TD&&cell!=null) {
                    cells.add(cell); cell=null;
                } else if (tag==HTML.Tag.TR&&cells!=null) {
                    String organization=cells.size()>1?cells.get(1).toString().replaceAll("\\s+"," ").trim():"";
                    String[] recruitment=links.stream()
                            .filter(link->link[1].matches("(?is).*\\brecruit(?:ment|ing)\\b.*")
                                    &&!link[1].matches("(?is).*(result|cancel|application form|format of).*"))
                            .findFirst().orElse(null);
                    if (organization.length()>3&&recruitment!=null&&out.size()<500) {
                        try {
                            String url=URI.create(base).resolve(recruitment[0]).toString();
                            String label=recruitment[1].replaceAll("(?i)\\s*[-–]?\\s*PDF\\s*size:.*$","").trim();
                            if (OfficialSources.isOfficial(url)) {
                                String lower=organization.toLowerCase(Locale.ROOT);
                                String state=com.yojanasathi.meta.MetaController.STATES.stream()
                                        .filter(s->lower.contains(s.name().toLowerCase(Locale.ROOT)))
                                        .map(com.yojanasathi.meta.MetaController.State::code).findFirst().orElse(null);
                                String district=state==null?null:lower.contains("hyderabad")?"Hyderabad":null;
                                String number=java.util.regex.Pattern.compile("(?i)\\b\\d{3,}/\\d{4}\\b")
                                        .matcher(cells.stream().map(StringBuilder::toString).reduce("",(a,b)->a+" "+b))
                                        .results().map(java.util.regex.MatchResult::group).findFirst().orElse(null);
                                out.add(new Notice(label,url,null,null,vacancyCount(label),organization,state,district,number));
                            }
                        } catch (IllegalArgumentException ignored) { }
                    }
                    cells=null; cell=null; links.clear();
                }
            }
        },true);
        return out;
    }

    private static LocalDate parseDate(String value) {
        var matcher=java.util.regex.Pattern.compile("\\b(\\d{1,2})/(\\d{1,2})/(\\d{4})\\b").matcher(value);
        if (!matcher.find()) return null;
        try { return LocalDate.of(Integer.parseInt(matcher.group(3)),Integer.parseInt(matcher.group(2)),
                Integer.parseInt(matcher.group(1))); }
        catch (java.time.DateTimeException ex) { return null; }
    }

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
