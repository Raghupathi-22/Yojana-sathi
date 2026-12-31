# YojanaSathi 1.1.0 — revision and verification status
 
## Implemented in source
- Native Android home refresh, 4-tab bottom navigation, state selection, latest schemes, state and central recruitment screens with official source links.
- Production API remains the original public Railway HTTPS URL. Existing per-screen loading/error states retained; application data is not replaced with fabricated offline records.
- Flyway no longer silently ignores migration failures. Additive V3 (job and update tables) and V4 (reviewed starter scheme records), original V1/V2 untouched. Explicit, guarded legacy adoption only.
- Public scheme catalogue and eligibility results require verified records. Admin can review/update and publish a scheme. Eligibility notes flag uncertain conditions instead of promising a government benefit.
- Chat profile collection includes deterministic parsing and stored-profile merging, including the reported numeric age/short input, software occupation, state and income; Python extraction is optional and paid LLM access is optional.
- Android and citizen web jobs list/details, official apply links, state scope, central scope, search and locally saved Android jobs; admin job draft/review/publish interface, source monitor and run history.
- Twice-daily discovery from the implemented official RSS/HTML sources. Human review is required to publish candidates. No full automated extraction across all India portals, no guaranteed daily new records.
 
## Verification in this environment
- Python rule-based API tests: 17 executed and passed.
- Java AST syntax parse; no complete Maven build or runtime integration test here. New Java regression tests supplied, to run with JDK 21 and Maven.
- JavaScript syntax and Android XML parse checked. Full Android Gradle build and physical-device UI test not available here.
- No production database writes, no verified production redeployment and no proof the exact deployed 503 is now resolved.
 
## Remaining operational work
Follow docs/RECOVERY.md to back up, redeploy, verify the live schema and test all screens. Provide the exact first backend error if migration fails. Review remaining original sample schemes, monitor source failures and extend adapters to other states/departments as authoritative sources permit. Job listings may be empty at first; official links remain available. No automatic government application submission, push notifications, partner marketplace/billing or WhatsApp automation are implemented in this revision.
