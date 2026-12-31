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
import java.util.LinkedHashSet;
import java.util.HashMap;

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
                      String publicationStatus, String employerType, List<String> postingStates,
                      List<String> postingDistricts, List<PostingLocation> postingLocations) {}
    public record PostingLocation(String stateCode, String district) {}
    public record JobInput(@NotBlank @Size(max=300) String title, @NotBlank @Size(max=200) String organization,
                        @Pattern(regexp="[A-Z]{2}") String stateCode, @Size(max=100) String notificationNumber,
                        @PositiveOrZero Integer vacancies, @Size(max=500) String qualification,
                        @Size(max=300) String ageRequirements, @Size(max=200) String payScale,
                        @Size(max=200) String applicationFee, LocalDate startDate, LocalDate deadline,
                        @Size(max=10000) String selectionProcess, @Size(max=10000) String details,
                        @NotBlank @Size(max=700) String officialUrl, @Size(max=700) String applyUrl, boolean active,
                        @Size(max=100) String district, @Size(max=80) String jobCategory,
                        @Pattern(regexp="UNKNOWN|PERMANENT|CONTRACT|TEMPORARY|OUTSOURCING|WALK_IN|APPRENTICESHIP|INTERNSHIP|PART_TIME|PROJECT",
                                message="Unsupported employment type") String employmentType,
                        @Pattern(regexp="CENTRAL|STATE|PSU|LOCAL_BODY|GOVERNMENT_INSTITUTION") String employerType,
                        @Size(max=50) List<@Pattern(regexp="[A-Z]{2}") String> postingStates,
                        @Size(max=50) List<@Size(max=100) String> postingDistricts,
                        @Size(max=100) List<@Valid PostingLocation> postingLocations) {}
    private static final String SELECT = "SELECT * FROM job_postings";
    private static LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Kolkata")); }
    private Job map(ResultSet r,int n) throws SQLException {
        LocalDate start=r.getObject("start_date",LocalDate.class), end=r.getObject("deadline",LocalDate.class);
        LocalDate verified=r.getObject("verified_on",LocalDate.class);
        String publicationStatus=r.getString("publication_status");
        boolean active=r.getBoolean("active");
        String status=!active || verified==null ? "DRAFT" : end!=null && end.isBefore(today()) ? "CLOSED" :
                start!=null && start.isAfter(today()) ? "UPCOMING" :
                        start!=null && end!=null && !start.isAfter(today()) && !end.isBefore(today()) ? "OPEN" : "CONFIRM_DEADLINE";
        return new Job(r.getLong("id"),r.getString("title"),r.getString("organization"),r.getString("state_code"),
                r.getString("notification_number"),r.getObject("vacancies",Integer.class),r.getString("qualification"),
                r.getString("age_requirements"),r.getString("pay_scale"),r.getString("application_fee"),start,end,
                r.getString("selection_process"),r.getString("details"),r.getString("official_url"),r.getString("apply_url"),
                verified,active,status,r.getString("district"),r.getString("job_category"),r.getString("employment_type"),
                r.getString("source_name"),r.getObject("last_synced_at",LocalDateTime.class),publicationStatus,
                r.getString("employer_type"),List.of(),List.of(),List.of());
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
        if ("CENTRAL".equalsIgnoreCase(scope))
            sql.append(" AND (employer_type='CENTRAL' OR (state_code IS NULL AND employer_type IN ('PSU','GOVERNMENT_INSTITUTION')))");
        else if ("ALL".equalsIgnoreCase(scope)) { /* All states and central notices. */ }
        else if ("STATE".equalsIgnoreCase(scope)) {
            if(state==null||!state.matches("[A-Z]{2}")) throw new IllegalArgumentException("Choose a valid state");
            sql.append(" AND EXISTS (SELECT 1 FROM job_posting_locations l WHERE l.job_id=job_postings.id AND l.state_code=?)");
            args.add(state);
        } else throw new IllegalArgumentException("Choose CENTRAL, STATE, or ALL scope");
        sql.append(" AND (lower(title) LIKE ? OR lower(organization) LIKE ? OR lower(qualification) LIKE ?)");
        args.add(search); args.add(search); args.add(search);
        LocalDate asOf=today();
        if (district != null && !district.isBlank()) {
            sql.append(" AND EXISTS (SELECT 1 FROM job_posting_locations l WHERE l.job_id=job_postings.id AND lower(l.district) LIKE ?)");
            args.add("%"+district.trim().toLowerCase(java.util.Locale.ROOT)+"%");
        }
        addLikeFilter(sql,args,"qualification",qualification);
        addExactFilter(sql,args,"employment_type",employmentType);
        addExactFilter(sql,args,"job_category",jobCategory);
        if(status!=null&&!status.isBlank()) {
            switch(status.toUpperCase(java.util.Locale.ROOT)) {
                case "OPEN" -> { sql.append(" AND start_date IS NOT NULL AND start_date<=? AND deadline IS NOT NULL AND deadline>=?"); args.add(asOf); args.add(asOf); }
                case "UPCOMING" -> { sql.append(" AND start_date>? AND (deadline IS NULL OR deadline>=?)"); args.add(asOf); args.add(asOf); }
                case "CLOSED" -> { sql.append(" AND deadline<?"); args.add(asOf); }
                case "CONFIRM_DEADLINE" -> { sql.append(" AND (deadline IS NULL OR deadline>=?) AND (start_date IS NULL OR start_date<=?)"); args.add(asOf); args.add(asOf); }
                case "OFFICIAL_NOTICE" -> sql.append(" AND publication_status='OFFICIAL_NOTICE'");
                default -> throw new IllegalArgumentException("Invalid job status filter");
            }
        }
        sql.append(" ORDER BY updated_at DESC LIMIT ? OFFSET ?");
        args.add(size); args.add(offset);
        return withLocations(jdbc.query(sql.toString(),this::map,args.toArray()));
    }
    private static void addLikeFilter(StringBuilder sql,List<Object> args,String column,String value) {
        if(value!=null&&!value.isBlank()) { sql.append(" AND lower(").append(column).append(") LIKE ?"); args.add("%"+value.trim().toLowerCase(java.util.Locale.ROOT)+"%"); }
    }
    private static void addExactFilter(StringBuilder sql,List<Object> args,String column,String value) {
        if(value!=null&&!value.isBlank()) { sql.append(" AND upper(").append(column).append(")=?"); args.add(value.trim().toUpperCase(java.util.Locale.ROOT)); }
    }
    @GetMapping("/api/jobs/{id}")
    public Job job(@PathVariable long id) {
        return withLocations(jdbc.query(SELECT+" WHERE id=? AND active=true AND verified_on IS NOT NULL",this::map,id))
                .stream().findFirst().orElseThrow(()->new NotFoundException("Job not found"));
    }
    @GetMapping("/api/jobs/sources")
    public List<OfficialSources.Source> sources(@RequestParam(defaultValue="CENTRAL") String scope,@RequestParam(required=false) String state) {
        return OfficialSources.SOURCES.stream().filter(s->s.kind().equals("JOB"))
                .filter(s->"ALL".equalsIgnoreCase(scope)?true:
                                "CENTRAL".equalsIgnoreCase(scope)?isCentralSource(s):
                                "STATE".equalsIgnoreCase(scope)&&state!=null&&state.matches("[A-Z]{2}")
                                                &&(s.postingStates().contains(state)||s.feedType().equals("ESIC_HTML"))).toList();
    }
    private static boolean isCentralSource(OfficialSources.Source source) {
        return source.employerType().equals("CENTRAL")||source.stateCode()==null
                &&List.of("PSU","GOVERNMENT_INSTITUTION").contains(source.employerType());
    }
    @GetMapping("/api/admin/jobs")
    public List<Job> adminJobs() { return withLocations(jdbc.query(SELECT+" ORDER BY updated_at DESC LIMIT 200",this::map)); }
    @PostMapping("/api/admin/jobs")
    public Map<String,Object> create(@Valid @RequestBody JobInput j) { save(null,j); return Map.of("saved",true); }
    @PutMapping("/api/admin/jobs/{id}")
    public Map<String,Object> update(@PathVariable long id,@Valid @RequestBody JobInput j) { save(id,j); return Map.of("saved",true); }
    private void save(Long id, JobInput j) {
        if (!OfficialSources.isOfficial(j.officialUrl()) || (j.applyUrl()!=null && !j.applyUrl().isBlank() && !OfficialSources.isOfficial(j.applyUrl())))
            throw new IllegalArgumentException("Use an approved official HTTPS URL");
        if (j.startDate()!=null && j.deadline()!=null && j.deadline().isBefore(j.startDate()))
            throw new IllegalArgumentException("Deadline must not precede start date");
        if (j.stateCode()!=null && com.yojanasathi.meta.MetaController.STATES.stream().noneMatch(s->s.code().equals(j.stateCode())))
            throw new IllegalArgumentException("Invalid state code");
        String employerType=j.employerType()==null||j.employerType().isBlank()
                ?j.stateCode()==null?"CENTRAL":"STATE":j.employerType();
        if (!List.of("CENTRAL","STATE","PSU","LOCAL_BODY","GOVERNMENT_INSTITUTION").contains(employerType))
            throw new IllegalArgumentException("Invalid employer type");
        List<PostingLocation> locations=locations(j);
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
                j.district(),j.jobCategory(),j.employmentType()==null?"UNKNOWN":j.employmentType(),"Admin",j.active()?"DETAILS_VERIFIED":"UNDER_REVIEW",identity,employerType};
        long savedId;
        if (id==null) {
            jdbc.update("INSERT INTO job_postings(title,organization,state_code,notification_number,vacancies,qualification,age_requirements,pay_scale,application_fee,start_date,deadline,selection_process,details,official_url,apply_url,verified_on,active,updated_at,district,job_category,employment_type,source_name,publication_status,official_identity,employer_type) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", fields);
            savedId=jdbc.queryForObject("SELECT id FROM job_postings WHERE official_identity=?",Long.class,identity);
        }
        else {
            Object[] withId=java.util.Arrays.copyOf(fields, fields.length+1); withId[fields.length]=id;
            if (jdbc.update("UPDATE job_postings SET title=?,organization=?,state_code=?,notification_number=?,vacancies=?,qualification=?,age_requirements=?,pay_scale=?,application_fee=?,start_date=?,deadline=?,selection_process=?,details=?,official_url=?,apply_url=?,verified_on=?,active=?,updated_at=?,district=?,job_category=?,employment_type=?,source_name=?,publication_status=?,official_identity=?,employer_type=? WHERE id=?",withId)==0)
                throw new NotFoundException("Job not found");
            savedId=id;
        }
        jdbc.update("DELETE FROM job_posting_locations WHERE job_id=?",savedId);
        for (PostingLocation location : locations) {
            jdbc.update("INSERT INTO job_posting_locations(job_id,state_code,district) VALUES (?,?,?)",
                    savedId,location.stateCode(),location.district()==null?"":location.district().trim());
        }
    }
    private static List<PostingLocation> locations(JobInput job) {
        List<PostingLocation> locations=new ArrayList<>();
        if (job.postingLocations()!=null&&!job.postingLocations().isEmpty()) {
            for (PostingLocation location:job.postingLocations()) {
                validateLocation(location);
                locations.add(new PostingLocation(location.stateCode(),location.district()==null?"":location.district().trim()));
            }
        } else {
            LinkedHashSet<String> states=new LinkedHashSet<>();
            if (job.postingStates()!=null) states.addAll(job.postingStates());
            if (states.isEmpty()&&job.stateCode()!=null) states.add(job.stateCode());
            LinkedHashSet<String> districts=new LinkedHashSet<>();
            if (job.postingDistricts()!=null) districts.addAll(job.postingDistricts());
            if (districts.isEmpty()&&job.district()!=null&&!job.district().isBlank()) districts.add(job.district().trim());
            for (String state:states) {
                if (com.yojanasathi.meta.MetaController.STATES.stream().noneMatch(s->s.code().equals(state)))
                    throw new IllegalArgumentException("Invalid posting state code");
                if (districts.isEmpty()) locations.add(new PostingLocation(state,""));
                else for (String district:districts) {
                    if (district==null||district.isBlank()||district.length()>100)
                        throw new IllegalArgumentException("Invalid posting district");
                    locations.add(new PostingLocation(state,district.trim()));
                }
            }
        }
        return locations.stream().distinct().toList();
    }
    private static void validateLocation(PostingLocation location) {
        if (location==null||location.stateCode()==null
                ||com.yojanasathi.meta.MetaController.STATES.stream().noneMatch(s->s.code().equals(location.stateCode())))
            throw new IllegalArgumentException("Invalid posting state code");
        if (location.district()!=null&&location.district().length()>100)
            throw new IllegalArgumentException("Invalid posting district");
    }
    private List<Job> withLocations(List<Job> jobs) {
        if (jobs.isEmpty()) return jobs;
        String placeholders=String.join(",",java.util.Collections.nCopies(jobs.size(),"?"));
        Map<Long,List<PostingLocation>> byJob=new HashMap<>();
        jdbc.query("SELECT job_id,state_code,district FROM job_posting_locations WHERE job_id IN ("+placeholders+") ORDER BY state_code,district",
                (org.springframework.jdbc.core.RowCallbackHandler)rs->byJob.computeIfAbsent(rs.getLong("job_id"),k->new ArrayList<>())
                        .add(new PostingLocation(rs.getString("state_code"),rs.getString("district"))),
                jobs.stream().map(Job::id).toArray());
        return jobs.stream().map(job->{
            List<PostingLocation> locations=byJob.getOrDefault(job.id(),List.of());
            List<String> states=locations.stream().map(PostingLocation::stateCode).distinct().toList();
            List<String> districts=locations.stream().map(PostingLocation::district).filter(d->d!=null&&!d.isBlank()).distinct().toList();
            return new Job(job.id(),job.title(),job.organization(),job.stateCode(),job.notificationNumber(),job.vacancies(),
                    job.qualification(),job.ageRequirements(),job.payScale(),job.applicationFee(),job.startDate(),job.deadline(),
                    job.selectionProcess(),job.details(),job.officialUrl(),job.applyUrl(),job.verifiedOn(),job.active(),job.status(),
                    job.district(),job.jobCategory(),job.employmentType(),job.sourceName(),job.lastSyncedAt(),job.publicationStatus(),
                    job.employerType(),states,districts,locations);
        }).toList();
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
