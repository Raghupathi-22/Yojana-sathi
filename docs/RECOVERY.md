# Production recovery and release checklist (YojanaSathi 1.1.0)
 
## Important: redeploy the backend before installing the APK
Previous production symptoms: HTTP 503 on database endpoints, while metadata and health worked. The previous Flyway strategy caught migration exceptions and allowed the app to start anyway. That is a concrete bug in the uploaded source. The actual SQL exception on the live Railway deployment has not been reproduced here.
 
1. Back up the existing MySQL database and take a copy of the old backend deployment settings. Do not delete or recreate the DB. Extract this source in a new directory; copy to your existing Git checkout without deleting .git, signing keys or local.properties. The original V1/V2 migration files are byte-identical; V3 and V4 are new additive migrations.
2. Ensure the API service builds from the **repository root** Dockerfile (Java 21 plus Python service). Keep the existing public backend domain. Check the Railway backend variables: DB_URL (full JDBC URL), DB_USERNAME, DB_PASSWORD, ADMIN_PASSWORD, and FLYWAY_TABLE. SPRING_DATASOURCE_URL/USERNAME/PASSWORD also work. Use service references for your existing DB, not invented credentials, and keep secrets only in Railway. Confirm the database named in the JDBC URL is your intended database, not another app's.
3. Keep the existing actual Flyway history table. This code defaults to yojana_schema_history. A non-empty database containing unrelated tables but no YojanaSathi tables will be baselined at 0 and migrated through V1–V4. If some or all YojanaSathi tables exist without the selected history, startup refuses to proceed rather than overwriting them. Inspect the old history, existing columns and constraints first. Only after a backup and manual confirmation that V1/V2 were fully applied and correspond to this schema, an operator may set FLYWAY_ADOPT_EXISTING_SCHEMA=true for a single deployment to adopt a complete legacy schema at baseline 2. This does not seed V2 on an adopted schema; inspect existing data. Remove the flag after success. Never use it merely to suppress an error. Failed-history entries or checksum mismatches need manual reconciliation with the actual migration and DBA backup; no automatic repair or clean runs.
4. Commit, push, redeploy. Inspect build/startup logs for Flyway V3/V4, Hibernate startup and port binding. If the service cannot start, capture the first full Flyway/SQL error (redact credentials); do not repeatedly increase timeouts.
5. From Windows PowerShell, verify endpoints using curl.exe:

    curl.exe -i https://yojana-sathi-production.up.railway.app/actuator/health
    curl.exe -i https://yojana-sathi-production.up.railway.app/api/version
    curl.exe -i https://yojana-sathi-production.up.railway.app/api/meta
    curl.exe -i https://yojana-sathi-production.up.railway.app/api/schemes
    curl.exe -i "https://yojana-sathi-production.up.railway.app/api/jobs?scope=STATE&state=TS"

   Expected: 200, database reachable and all required tables true; Flyway latest 4; /api/schemes contains verified records (three starter records when V2 seed is present and active), jobs may legitimately be [] until reviewed. If /api/version reports a different deployment or 404, redeploy the correct service.
6. Open Android Studio on the project. Configure its Android SDK, use JDK 17+ for Gradle/Android or the compatible bundled JDK. Run:
 
    .\gradlew.bat clean testDebugUnitTest assembleDebug "-PapiBaseUrl=https://yojana-sathi-production.up.railway.app/"
 
   Install app/build/outputs/apk/debug/app-debug.apk on a physical phone. Verify all screens on Wi-Fi and mobile data. For Play Store, use the same original signing key and a versionCode higher than your last uploaded release. This source sets versionCode 2 and versionName 1.1.0; increase if necessary. Do not replace an existing install with a differently signed APK; back up any local data before uninstalling.
7. Test eligibility, scheme browsing, tracking and chat. In chat enter "32, telangana, software", then "Male", then "1000000" when asked for annual family income. Age, state and occupation must remain captured. For real scheme/job eligibility use the official notices; the local application tracking number represents an assistance request only.
8. Separately run Java tests (JDK 21) in backend:

    .\mvnw.cmd test

## Source synchronization (no paid AI required)
On startup the backend starts an incremental source check in the background, protected by a database lease. Jobs are checked every six hours and schemes twice daily in Asia/Kolkata by default. Configure `OFFICIAL_SYNC_JOBS_CRON`, `OFFICIAL_SYNC_SCHEMES_CRON`, `OFFICIAL_SYNC_INITIAL_BACKFILL=false` or `OFFICIAL_SYNC_ENABLED=false` in Railway as needed. Trigger an immediate secured check from Admin → Official updates → Run sync now (`POST /api/admin/official-sync`); run history records imported, published and pending counts. Source failures are isolated and do not delete prior records.

Configured ingestion adapters are UPSC advertisements HTML (central jobs) and the Hyderabad district recruitment page (Telangana). Both returned HTTP 200; the UPSC page exposed navigation rather than a verified live notice, and Hyderabad had no current notice anchors matching recruitment terms. PIB RSS redirected to a failing endpoint during verification, so it has been disabled as an ingestion adapter. TGPSC, APPSC, SSC, National Career Service, myScheme and Mahabubabad are link-only, not ingestion adapters. The read-only production API check on 2026-12-31 returned 3 public schemes, 0 Telangana jobs and 0 central jobs. No verified jobs were found in the checked source pages. This is explicitly partial coverage, not all-India coverage. District-by-district Telangana, Andhra Pradesh and wider state/central sources still need verified source-specific adapters; do not enable one until its current URL, structure and permitted access are checked.

Specific job notice titles found on configured official HTML pages may publish automatically with `OFFICIAL_NOTICE` status. Optional fields remain unknown, application status is not marked open without supported dates, and ambiguous candidates remain pending review. Scheme records retain the official-reference and verification-date publication gate; RSS discoveries are review candidates and do not fabricate eligibility rules or benefits. Websites that are JavaScript-only or block requests remain link-only or report failures. Railway must allow outbound HTTPS to configured sites.
 
Initial verified starter scheme records in V4 use official sources:
- https://financialservices.gov.in/pradhan-mantri-jeevan-jyoti-bima-yojana-pmjjby
- https://financialservices.gov.in/pradhan-mantri-suraksha-bima-yojana-pmsby
- https://nha.gov.in/img/resources/English_FAQs_related_to_the_benefits_for_senior_citizens.pdf
 
Other original sample schemes remain in the DB for admin review and do not appear publicly without verification. This deliberately avoids promising stale or fabricated government benefits.

### Deployment and APK
Keep the existing Railway MySQL database and deploy from the repository root Dockerfile. Do not drop or recreate tables. V5 is additive and runs through the existing Flyway migration setup at startup. Set `OFFICIAL_SYNC_ENABLED=true`, `OFFICIAL_SYNC_INITIAL_BACKFILL=true`, both cron variables above and a strong `ADMIN_PASSWORD`. Inspect Railway logs and Admin → Official updates for actual per-source outcomes. No production database connection was provided to this workspace, so existing remote records and initial production counts could not be queried or changed.

Build the emulator APK from the repository root with `.\gradlew.bat clean testDebugUnitTest assembleDebug "-PapiBaseUrl=https://<railway-api-domain>/"`. The APK is `app\build\outputs\apk\debug\app-debug.apk`. For Play Store publication, use the existing release signing credentials and a version code greater than the last uploaded release.
