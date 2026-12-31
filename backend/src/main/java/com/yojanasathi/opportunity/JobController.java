package com.yojanasathi.opportunity;

import com.yojanasathi.common.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Map;

@RestController
public class JobController {
    private final JdbcTemplate jdbc;
    private final OfficialSyncService sync;
    public JobController(JdbcTemplate jdbc, OfficialSyncService sync) { this.jdbc=jdbc; this.sync=sync; }
    public record Job(Long id, String title, String organization, String stateCode, String notificationNumber,
                      Integer vacancies, String qualification, String ageRequirements, String payScale, String applicationFee,
                      LocalDate startDate, LocalDate deadline, String selectionProcess, String details, String officialUrl,
                      String applyUrl, LocalDate verifiedOn, boolean active, String status, String district,
                      String jobCategory, String employmentType, String sourceName, LocalDateTime lastSyncedAt,
                      String publicationStatus) {}
    public record JobInput(@NotBlank @Size(max=300) String title, @NotBlank @Size(max=200) String organization,
                        @Pattern(regexp="[A-Z]{2}") String stateCode, @Size(max=100) String notificationNumber,
                        @PositiveOrZero Integer vacancies, @Size(max=500) String qualification,
                        @Size(max=300) String ageRequirements, @Size(max=200) String payScale,
                        @Size(max=200) String applicationFee, LocalDate startDate, LocalDate deadline,
                        @Size(max=10000) String selectionProcess, @Size(max=10000) String details,
                        @NotBlank @Size(max=700) String officialUrl, @Size(max=700) String applyUrl, boolean active,
                        @Size(max=100) String district, @Size(max=80) String jobCategory,
                        @Pattern(regexp="UNKNOWN|PERMANENT|CONTRACT|TEMPORARY|OUTSOURCING|WALK_IN|APPRENTICESHIP|INTERNSHIP|PART_TIME|PROJECT",
                                message="Unsupported employment type") String employmentType) {}
    private static final String SELECT = "SELECT * FROM job_postings";
    private static LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Kolkata")); }
    private Job map(ResultSet r,int n) throws SQLException {
        LocalDate start=r.getObject("start_date",LocalDate.class), end=r.getObject("deadline",LocalDate.class);
        LocalDate verified=r.getObject("verified_on",LocalDate.class);
        String publicationStatus=r.getString("publication_status");
        boolean active=r.getBoolean("active");
        String status=!active || verified==null ? "DRAFT" : start!=null && start.isAfter(today()) ? "UPCOMING" :
                end!=null && end.isBefore(today()) ? "CLOSED" :
                        start!=null && end!=null && !start.isAfter(today()) && !end.isBefore(today()) ? "OPEN" : "CONFIRM_DEADLINE";
        return new Job(r.getLong("id"),r.getString("title"),r.getString("organization"),r.getString("state_code"),
                r.getString("notification_number"),r.getObject("vacancies",Integer.class),r.getString("qualification"),
                r.getString("age_requirements"),r.getString("pay_scale"),r.getString("application_fee"),start,end,
                r.getString("selection_process"),r.getString("details"),r.getString("official_url"),r.getString("apply_url"),
                verified,active,status,r.getString("district"),r.getString("job_category"),r.getString("employment_type"),
                r.getString("source_name"),r.getObject("last_synced_at",LocalDateTime.class),publicationStatus);
    }
    @GetMapping("/api/jobs")
    public List<Job> jobs(@RequestParam(defaultValue="CENTRAL") String scope,
                          @RequestParam(required=false) String state,
                          @RequestParam(defaultValue="") String q,
                          @RequestParam(defaultValue="0") int page,
                          @RequestParam(defaultValue="50") int size,
                          @RequestParam(required=false) String district,
                          @RequestParam(required=false) String qualification,
                          @RequestParam(required=false) String employmentType,
                          @RequestParam(required=false) String jobCategory,
                          @RequestParam(required=false) String status) {
        if (size < 1 || size > 100) throw new IllegalArgumentException("Page size must be between 1 and 100");
        String search="%"+q.trim().toLowerCase(java.util.Locale.ROOT)+"%";
        int offset=Math.min(Math.max(page,0),1000)*size;
        StringBuilder sql=new StringBuilder(SELECT+" WHERE active=true AND verified_on IS NOT NULL");
        List<Object> args=new ArrayList<>();
        if ("CENTRAL".equalsIgnoreCase(scope)) sql.append(" AND state_code IS NULL");
        else if ("ALL".equalsIgnoreCase(scope)) { /* All states and central notices. */ }
        else if ("STATE".equalsIgnoreCase(scope)) {
            if(state==null||!state.matches("[A-Z]{2}")) throw new IllegalArgumentException("Choose a valid state");
            sql.append(" AND state_code=?"); args.add(state);
        } else throw new IllegalArgumentException("Choose CENTRAL, STATE, or ALL scope");
        sql.append(" AND (lower(title) LIKE ? OR lower(organization) LIKE ? OR lower(qualification) LIKE ?)");
        args.add(search); args.add(search); args.add(search);
        LocalDate asOf=today();
        addLikeFilter(sql,args,"district",district);
        addLikeFilter(sql,args,"qualification",qualification);
        addExactFilter(sql,args,"employment_type",employmentType);
        addExactFilter(sql,args,"job_category",jobCategory);
        if(status!=null&&!status.isBlank()) {
            switch(status.toUpperCase(java.util.Locale.ROOT)) {
                case "OPEN" -> { sql.append(" AND start_date IS NOT NULL AND start_date<=? AND deadline IS NOT NULL AND deadline>=?"); args.add(asOf); args.add(asOf); }
                case "UPCOMING" -> { sql.append(" AND start_date>?"); args.add(asOf); }
                case "CLOSED" -> { sql.append(" AND deadline<?"); args.add(asOf); }
                case "CONFIRM_DEADLINE" -> sql.append(" AND deadline IS NULL");
                case "OFFICIAL_NOTICE" -> sql.append(" AND publication_status='OFFICIAL_NOTICE'");
                default -> throw new IllegalArgumentException("Invalid job status filter");
            }
        }
        sql.append(" ORDER BY updated_at DESC LIMIT ? OFFSET ?");
        args.add(size); args.add(offset);
        return jdbc.query(sql.toString(),this::map,args.toArray());
    }
    private static void addLikeFilter(StringBuilder sql,List<Object> args,String column,String value) {
        if(value!=null&&!value.isBlank()) { sql.append(" AND lower(").append(column).append(") LIKE ?"); args.add("%"+value.trim().toLowerCase(java.util.Locale.ROOT)+"%"); }
    }
    private static void addExactFilter(StringBuilder sql,List<Object> args,String column,String value) {
        if(value!=null&&!value.isBlank()) { sql.append(" AND upper(").append(column).append(")=?"); args.add(value.trim().toUpperCase(java.util.Locale.ROOT)); }
    }
    @GetMapping("/api/jobs/{id}")
    public Job job(@PathVariable long id) {
        return jdbc.query(SELECT+" WHERE id=? AND active=true AND verified_on IS NOT NULL",this::map,id).stream().findFirst().orElseThrow(()->new NotFoundException("Job not found"));
    }
    @GetMapping("/api/jobs/sources")
    public List<OfficialSources.Source> sources(@RequestParam(defaultValue="CENTRAL") String scope,@RequestParam(required=false) String state) {
        return OfficialSources.SOURCES.stream().filter(s->s.kind().equals("JOB"))
                .filter(s->"ALL".equalsIgnoreCase(scope)?true:
                        "CENTRAL".equalsIgnoreCase(scope)?s.stateCode()==null:state!=null&&state.equals(s.stateCode())).toList();
    }
    @GetMapping("/api/admin/jobs")
    public List<Job> adminJobs() { return jdbc.query(SELECT+" ORDER BY updated_at DESC LIMIT 200",this::map); }
    @PostMapping("/api/admin/jobs")
    public Map<String,Object> create(@Valid @RequestBody JobInput j) { save(null,j); return Map.of("saved",true); }
    @PutMapping("/api/admin/jobs/{id}")
    public Map<String,Object> update(@PathVariable long id,@Valid @RequestBody JobInput j) { save(id,j); return Map.of("saved",true); }
    private void save(Long id, JobInput j) {
        if (!OfficialSources.isOfficial(j.officialUrl()) || (j.applyUrl()!=null && !j.applyUrl().isBlank() && !OfficialSources.isOfficial(j.applyUrl())))
            throw new IllegalArgumentException("Use an official HTTPS gov.in or nic.in URL");
        if (j.startDate()!=null && j.deadline()!=null && j.deadline().isBefore(j.startDate()))
            throw new IllegalArgumentException("Deadline must not precede start date");
        if (j.stateCode()!=null && com.yojanasathi.meta.MetaController.STATES.stream().noneMatch(s->s.code().equals(j.stateCode())))
            throw new IllegalArgumentException("Invalid state code");
        String identity=java.util.HexFormat.of().formatHex(digest(j.officialUrl()));
        String duplicateSql="SELECT COUNT(*) FROM job_postings WHERE (official_url=? OR official_identity=?";
        List<Object> duplicateArgs=new ArrayList<>(List.of(j.officialUrl(),identity));
        if(j.notificationNumber()!=null&&!j.notificationNumber().isBlank()) {
            duplicateSql+=" OR (lower(organization)=? AND lower(notification_number)=?)";
            duplicateArgs.add(j.organization().toLowerCase(java.util.Locale.ROOT));
            duplicateArgs.add(j.notificationNumber().trim().toLowerCase(java.util.Locale.ROOT));
        }
        duplicateSql+=")";
        if(id!=null) { duplicateSql+=" AND id<>?"; duplicateArgs.add(id); }
        if(jdbc.queryForObject(duplicateSql,Integer.class,duplicateArgs.toArray())>0)
            throw new IllegalArgumentException("A job with this official notification URL already exists");
        Object[] fields={j.title(),j.organization(),j.stateCode(),j.notificationNumber(),j.vacancies(),j.qualification(),
                j.ageRequirements(),j.payScale(),j.applicationFee(),j.startDate(),j.deadline(),j.selectionProcess(),j.details(),
                j.officialUrl(),j.applyUrl(),j.active()?today():null,j.active(),LocalDateTime.now(ZoneOffset.UTC),
                j.district(),j.jobCategory(),j.employmentType()==null?"UNKNOWN":j.employmentType(),"Admin",j.active()?"DETAILS_VERIFIED":"UNDER_REVIEW",identity};
        if (id==null) jdbc.update("INSERT INTO job_postings(title,organization,state_code,notification_number,vacancies,qualification,age_requirements,pay_scale,application_fee,start_date,deadline,selection_process,details,official_url,apply_url,verified_on,active,updated_at,district,job_category,employment_type,source_name,publication_status,official_identity) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", fields);
        else {
            Object[] withId=java.util.Arrays.copyOf(fields, fields.length+1); withId[fields.length]=id;
            if (jdbc.update("UPDATE job_postings SET title=?,organization=?,state_code=?,notification_number=?,vacancies=?,qualification=?,age_requirements=?,pay_scale=?,application_fee=?,start_date=?,deadline=?,selection_process=?,details=?,official_url=?,apply_url=?,verified_on=?,active=?,updated_at=?,district=?,job_category=?,employment_type=?,source_name=?,publication_status=?,official_identity=? WHERE id=?",withId)==0)
                throw new NotFoundException("Job not found");
        }
    }
    private static byte[] digest(String value) {
        try { return MessageDigest.getInstance("SHA-256").digest(value.trim().toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8)); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException("SHA-256 is unavailable",e); }
    }
    @GetMapping("/api/admin/official-updates")
    public List<Map<String,Object>> updates() { return jdbc.queryForList("SELECT id,kind,source_name,state_code,title,official_url,discovered_at,review_status FROM official_updates ORDER BY discovered_at DESC LIMIT 200"); }
    @GetMapping("/api/admin/official-sync")
    public List<Map<String,Object>> history() { return jdbc.queryForList("SELECT source_name,checked_at,result,discovered_count,imported_count,published_count,pending_count,note FROM official_sync_runs ORDER BY checked_at DESC LIMIT 50"); }
    @PostMapping("/api/admin/official-updates/{id}/review")
    public Map<String,Object> review(@PathVariable long id,@RequestBody Map<String,String> body) {
        String status=body.get("status");
        if (status == null || !List.of("REVIEWED","REJECTED").contains(status)) throw new IllegalArgumentException("Invalid review status");
        if(jdbc.update("UPDATE official_updates SET review_status=? WHERE id=?",status,id)==0) throw new NotFoundException("Update not found");
        return Map.of("saved",true);
    }
    @PostMapping("/api/admin/official-sync")
    public Map<String,Object> syncNow() { sync.runAsync(); return Map.of("accepted",true); }
}
