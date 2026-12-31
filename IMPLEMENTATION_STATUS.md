# YojanaSathi 1.1.0 — revision and verification status
 
## Implemented in source
- Native Android home refresh, 4-tab bottom navigation, state selection, latest schemes, state and central recruitment screens with official source links.
- Production API remains the original public Railway HTTPS URL. Existing per-screen loading/error states retained; application data is not replaced with fabricated offline records.
- Flyway no longer silently ignores migration failures. Additive V3–V5 migrations extend the original data without editing V1/V2. V5 adds job provenance, publication state, identity deduplication and search indexes.
- Public scheme catalogue and eligibility results require verified records. Admin can review/update and publish a scheme. Eligibility notes flag uncertain conditions instead of promising a government benefit.
- Chat profile collection includes deterministic parsing and stored-profile merging, including the reported numeric age/short input, software occupation, state and income; Python extraction is optional and paid LLM access is optional.
- Android and citizen web jobs list/details, state/central/all-state scope, pagination and qualification/employment/category/district/status filters; scheme state/category/search pagination; admin job draft/review/publish interface, source monitor and run history.
- Job-source checks are scheduled every six hours; scheme synchronization is configured twice daily, but no currently available scheme adapter is enabled. Specifically titled notices from configured official HTML sources can be published as `OFFICIAL_NOTICE`; ambiguous discoveries remain in review. Unknown fields are not inferred and expired notices are not shown as open.
- Enabled job adapters are limited to UPSC advertisements HTML and Hyderabad district recruitment HTML; PIB RSS returned redirects to an unavailable endpoint and is link-only. TGPSC, APPSC, SSC, NCS, myScheme and Mahabubabad remain link-only; broad state/district coverage is not implemented. Current source inspection found no live job notice anchors to import. Read-only production API returned 3 schemes, 0 Telangana jobs and 0 central jobs on 2026-12-31.
 
## Verification in this environment
- Python service tests: 17 passed.
- Maven clean test/package: completed with H2/Flyway v5 and API integration tests. Android clean `testDebugUnitTest assembleDebug`: completed.
- No MySQL production migration, live Railway database write, or physical-device UI test was run.
- No production database writes, no verified production redeployment and no proof the exact deployed 503 is now resolved.
 
## Remaining operational work
Follow docs/RECOVERY.md to back up, redeploy and verify the live schema. Review remaining original sample schemes, expand verified scheme data, and build source-specific adapters for Telangana districts, Andhra Pradesh and central/state authorities before claiming comprehensive coverage. Production import/publication counts remain unknown until the secured initial sync runs against the Railway database. No automatic government application submission, push notifications, partner marketplace/billing or WhatsApp automation are implemented in this revision.
