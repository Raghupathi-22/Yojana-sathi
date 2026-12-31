# YojanaSathi 1.1.0 — revision and verification status
 
## Implemented in source
- Native Android home refresh, 4-tab bottom navigation, state selection, latest schemes, state and central recruitment screens with official source links.
- Production API remains the original public Railway HTTPS URL. Existing per-screen loading/error states retained; application data is not replaced with fabricated offline records.
- Flyway no longer silently ignores migration failures. Additive V3–V6 migrations extend the original data without editing V1/V2. V5 adds job provenance/publication metadata; V6 separates employer type from physical posting location and backfills existing state-coded jobs.
- Public scheme catalogue and eligibility results require verified records. Admin can review/update and publish a scheme. Eligibility notes flag uncertain conditions instead of promising a government benefit.
- Chat profile collection includes deterministic parsing and stored-profile merging, including the reported numeric age/short input, software occupation, state and income; Python extraction is optional and paid LLM access is optional.
- Android and citizen web jobs list/details, state/central/all-state scope, pagination and qualification/employment/category/district/status filters; scheme state/category/search pagination; admin job draft/review/publish interface, source monitor and run history.
- Job-source checks are scheduled every six hours; scheme synchronization is configured twice daily, but no scheme adapter is enabled. Specifically titled notices from configured official sources can be published as `OFFICIAL_NOTICE`; ambiguous discoveries remain in review. Unknown fields are not inferred and expired notices are not shown as open.
- Job API state filtering now uses normalized posting locations, independently of employer type. A central institution physically located in Telangana is returned under both Telangana and central scopes. Employer type, posting states and districts are included in the API response and Android model.
- Table-aware official recruitment adapters are configured for Hyderabad, Jagtial, Jangaon, Mancherial and Sangareddy district pages, AIIMS Bibinagar’s current recruitment page, and paginated ESIC recruitment listings. AIIMS and ESIC records can retain central employer classification while being mapped to Telangana posting locations. UPSC remains a generic HTML adapter. TGPSC, APPSC, SSC, NCS, ECIL, myScheme and Mahabubabad remain link-only/unconfigured until a current source and structure are confirmed.
- Primary sources confirm Jangaon’s 83-post notice and AIIMS Bibinagar’s current 51-post faculty advertisement. An ESIC Hyderabad contractual notice is confirmed, but the 68/69 discovery count discrepancy has not been reconciled. Other discovery-reference vacancy counts remain unset where official scans or source links were not independently verifiable.
- The previous read-only production API observation showed 3 schemes, 0 Telangana jobs and 0 central jobs (2026-12-31). No production MySQL credentials were available; V6 was not applied to production and no live records were imported. Live import/publication counts remain unknown.
 
## Verification in this environment
- Python service tests: 17 passed in the earlier implementation pass.
- Maven `clean package`: 30 tests passed; H2/Flyway applied V1–V6, including preservation/backfill of legacy state-coded jobs, API location/scope, source parsing and deduplication tests.
- Gradle `clean testDebugUnitTest assembleDebug` passed; the Android job model was extended without unrelated UI changes.
- No MySQL production migration, live Railway database write, or physical-device UI test was run.
- No production database writes, no verified production redeployment and no proof the exact deployed 503 is now resolved.
 
## Remaining operational work
Follow docs/RECOVERY.md to back up, redeploy and verify Flyway V6, then run the secured initial sync and record the actual per-source outcomes. Review remaining unverified counts/corrigenda and expand source adapters for Telangana districts, Andhra Pradesh and other authorities before claiming comprehensive coverage. Production counts remain unknown until synchronization runs against Railway MySQL. No automatic government application submission, push notifications, partner marketplace/billing or WhatsApp automation are implemented in this revision.
