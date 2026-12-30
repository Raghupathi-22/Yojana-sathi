# Implementation Status

Only items that are implemented **and** verified are ticked.

## Phase 1 — Production connectivity

Root cause: `app/build.gradle.kts` set `API_BASE_URL = http://10.0.2.2:8080/` for every build type, so release APKs
called the emulator loopback address. Every request failed with `IOException`, and the single shared `error`
state in `AppViewModel` showed the same "Cannot reach the server" message on all screens.

- [x] Separate debug / release API URLs; release uses `https://yojana-sathi-production.up.railway.app/`
- [x] Release build fails if the URL is not https or is localhost / `.internal` / private IP
- [x] Trailing slash normalized; INTERNET + ACCESS_NETWORK_STATE permissions; TLS verification untouched
- [x] Per-screen state (eligibility, chat, browse, track, apply, meta); error taxonomy; retry, skeletons, empty states
- [x] Metadata cached locally; POST requests never auto-retried
- [x] Strings in en / hi / te; `ErrorClassifierTest`; `assembleDebug` and `testDebugUnitTest` pass
- [x] Web `config.js` picks local / same-origin / production; `.gitattributes` enforces LF for shell, Dockerfile, yml
- [x] Backend: `DB_*` and `SPRING_DATASOURCE_*` both accepted; catch-all JSON error handler (logs stack trace), DB errors -> 503
- [ ] **Production `/api/schemes*` and `/api/applications/track/*` return HTTP 500** — root cause not confirmed;
      needs the Railway stack trace. Backend Maven build could not be run locally (no JDK 21), so the
      `GlobalExceptionHandler` change is uncompiled.
- [ ] Android error rendering not verified on a device; release build not run (no signing config verified)
- [ ] Write-endpoint tests (`POST /api/*`) deliberately not run against production
- [ ] `FLYWAY_REPAIR_ON_STARTUP` still defaults to `true`; set it to `false` once the DB is healthy

## Phases 2–12

Not started.
