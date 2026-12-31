# YojanaSathi 🇮🇳

**Find. Understand. Claim your government benefits.**

YojanaSathi is an end-to-end platform that helps citizens discover the central and state government schemes they qualify for, in English, Hindi and Telugu, and get help applying.

👉 **What the app does, features, how to use it and why: [docs/APP_GUIDE.md](docs/APP_GUIDE.md)**

---

## Architecture

```
 ┌──────────────┐   ┌──────────────────────────┐
 │ Android app  │   │ Web (citizen + /admin)   │
 │ Kotlin       │   │ HTML/CSS/JS, nginx       │
 │ Compose      │   │                          │
 └──────┬───────┘   └────────────┬─────────────┘
        │  REST/JSON             │
        ▼                        ▼
 ┌─────────────────────────────────────────────┐      ┌────────────────────────┐
 │ Backend: Java 21, Spring Boot 3.5           │ ───► │ AI service: Python     │
 │ eligibility engine, schemes, applications,  │ HTTP │ FastAPI; rule-based    │
 │ admin API, security, Flyway migrations      │      │ NLP (en/hi/te) +       │
 └──────────────────────┬──────────────────────┘      │ optional LLM           │
                        │ JPA                         └────────────────────────┘
                        ▼
                 ┌──────────────┐
                 │  MySQL 8.4   │
                 └──────────────┘
```

| Folder | Tech | Purpose |
|---|---|---|
| [backend/](backend) | Java 21, Spring Boot 3.5, Spring Data JPA, Spring Security, Flyway, MySQL | REST API, eligibility engine, admin API |
| [ai-service/](ai-service) | Python 3.12+, FastAPI | Understands free text (English/Hindi/Telugu), writes replies, drafts schemes from guideline text. Works offline; uses an LLM only if `LLM_API_KEY` is set |
| [web/](web) | HTML, CSS, vanilla JS | Citizen website (`index.html`) and admin panel (`admin/`) |
| [app/](app) (Gradle root) | Kotlin, Jetpack Compose, Retrofit | Citizen Android app |
| [docs/](docs) | Markdown | [App guide](docs/APP_GUIDE.md) |

**Design choices**
- The **backend decides eligibility**; AI only understands language. An AI mistake can never invent a scheme or amount.
- Every AI call has a **rule-based fallback**, and the backend degrades gracefully if the AI service is down.
- Eligibility checks are stored **anonymously**; personal data is collected only for "Apply for me", with consent.

---

## Quick start (local, no Docker)

Prerequisites: **JDK 21**, **Python 3.11+**. Optional: MySQL 8 (otherwise use the built-in H2 `local` profile), Android Studio.

### 1. AI service (port 8000)
```powershell
cd ai-service
python -m venv .venv
.venv\Scripts\pip install -r requirements.txt
.venv\Scripts\python -m uvicorn app.main:app --port 8000
```

### 2. Backend (port 8080)
```powershell
cd backend
$env:ADMIN_PASSWORD = "choose-a-strong-password"

# Without MySQL (H2 file database in ./data):
.\mvnw spring-boot:run "-Dspring-boot.run.profiles=local"

# With MySQL:
$env:DB_URL = "jdbc:mysql://localhost:3306/yojanasathi?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME = "yojanasathi"; $env:DB_PASSWORD = "..."
.\mvnw spring-boot:run
```
Flyway creates the tables and loads 16 starter scheme records. Only records with an official reference and verification date appear in the public catalogue; the current seed migration verifies three, while unverified starters remain non-public for admin review.

MySQL one-time setup:
```sql
CREATE DATABASE yojanasathi CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'yojanasathi'@'%' IDENTIFIED BY 'your-password';
GRANT ALL ON yojanasathi.* TO 'yojanasathi'@'%';
```

### 3. Web (port 5500)
```powershell
cd web
python -m http.server 5500
```
- Citizen site: http://localhost:5500
- Admin panel: http://localhost:5500/admin/ (user `admin`, password = `ADMIN_PASSWORD`)

### 4. Android app
The repository root is the Gradle project (`settings.gradle.kts`, `gradle/libs.versions.toml`, module `app/`). Open the repo root in Android Studio and run on an emulator. It calls `http://10.0.2.2:8080/` (your PC's backend). Or build from the command line at the repo root:
```powershell
.\gradlew assembleDebug                                    # emulator
.\gradlew assembleDebug -PapiBaseUrl=https://api.example.in/   # real phone / production (or env YOJANA_ANDROID_API_URL)
.\gradlew assembleRelease                                  # minified release
```
APK: `app/build/outputs/apk/debug/app-debug.apk`

Release signing uses env vars `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`; without them the release APK is unsigned.

> **Corporate networks with TLS inspection (e.g. Zscaler):** if Gradle cannot download plugins, let the JVM use the Windows certificate store:
> `$env:GRADLE_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT"` and add `"-Dorg.gradle.jvmargs=-Xmx3072m -Djavax.net.ssl.trustStoreType=Windows-ROOT"` to the gradlew command.

---

## Run everything with Docker

Create a `.env` file next to `docker-compose.yml` (never commit it):

| Variable | Required | Description |
|---|---|---|
| `DB_PASSWORD` | ✅ | MySQL app user password |
| `MYSQL_ROOT_PASSWORD` | ✅ | MySQL root password |
| `ADMIN_PASSWORD` | ✅ | Admin panel password |
| `ADMIN_USERNAME` | | Default `admin` |
| `LLM_API_KEY` | | Optional; enables LLM in the AI service |
| `LLM_BASE_URL` | | Any OpenAI-compatible endpoint (default OpenAI) |
| `LLM_MODEL` | | Default `gpt-4o-mini` |

```bash
docker compose up --build
```
- Web: http://localhost:3000 · Admin: http://localhost:3000/admin/ · API: http://localhost:8080

---

## Deploy on Railway (backend + AI in one service)

The root [Dockerfile](Dockerfile) packages the Spring Boot backend **and** the Python AI service in one container: [start.sh](start.sh) runs the AI service on `127.0.0.1:8000` (internal, auto-restarted) and the backend on Railway's `$PORT`.

| Railway service | Source | Settings |
|---|---|---|
| **MySQL** | Railway MySQL database | — |
| **api** | this repo, root directory `/` (uses root `Dockerfile`) | Healthcheck path `/actuator/health`; generate a public domain |
| **web** *(optional)* | static site from `web/` | Needs its own hosting config |

`api` variables:

| Variable | Value |
|---|---|
| `DB_URL` | `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8` |
| `DB_USERNAME` | `${{MySQL.MYSQLUSER}}` |
| `DB_PASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
| `ADMIN_PASSWORD` | a strong password |
| `CORS_ALLOWED_ORIGINS` | your web URL(s), comma-separated |
| `LLM_API_KEY` / `LLM_BASE_URL` / `LLM_MODEL` | optional, for the AI service |

`AI_SERVICE_URL` is preset to `http://127.0.0.1:8000` in the image. Build the Android app with `-PapiBaseUrl=https://<api-domain>/`.

---

## Configuration (backend)

| Env var | Default | Purpose |
|---|---|---|
| `PORT` | `8080` | HTTP port |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | local MySQL | Database |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | `admin` / *(random, logged once)* | Admin login |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5500,...` | Allowed web origins (comma-separated) |
| `AI_SERVICE_URL` | `http://localhost:8000` | Python AI service |
| `AI_TIMEOUT_MS` | `15000` | AI call timeout |
| `OFFICIAL_SYNC_ENABLED` | `true` | Enable source synchronization |
| `OFFICIAL_SYNC_INITIAL_BACKFILL` | `true` | Start an incremental source check in the background after startup |
| `OFFICIAL_SYNC_JOBS_CRON` | `0 0 */6 * * *` | Jobs schedule (Asia/Kolkata) |
| `OFFICIAL_SYNC_SCHEMES_CRON` | `0 0 6,18 * * *` | Schemes schedule (Asia/Kolkata) |
| `OFFICIAL_SYNC_SOURCE_DELAY_MS` | `1000` | Minimum delay before each source request |

---

## API

### Public
| Method | Path | Description |
|---|---|---|
| GET | `/api/meta` | States, occupations, categories (for forms) |
| GET | `/api/schemes?q=&category=&state=&page=&size=` | Active schemes (central + given state), array response retained |
| GET | `/api/jobs?scope=&state=&q=&page=&size=&district=&qualification=&employmentType=&jobCategory=&status=` | Published official notices, paged as an array; `scope=STATE` filters physical posting locations independently of employer type |
| GET | `/api/jobs/{id}` | Official job notice details |
| GET | `/api/jobs/sources?scope=&state=` | Configured official recruitment links |
| GET | `/api/schemes/{id}` | Scheme details |
| POST | `/api/eligibility/check` | Profile → matching schemes, reasons, benefit summary. Header `X-Client: web\|android` |
| POST | `/api/chat` | `{message, language, profile}` → AI reply + updated profile (+ results when complete) |
| POST | `/api/applications` | "Apply for me" (consent required) → tracking code |
| GET | `/api/applications/track/{code}` | Status (no personal data) |

### Admin (HTTP Basic, role ADMIN)
| Method | Path | Description |
|---|---|---|
| GET | `/api/admin/me` | Current admin |
| GET | `/api/admin/stats` | Dashboard numbers |
| GET/POST | `/api/admin/schemes` | List (incl. inactive) / create |
| GET/PUT | `/api/admin/schemes/{id}` | Read / update |
| PATCH | `/api/admin/schemes/{id}/active` | Activate / deactivate |
| GET | `/api/admin/applications?status=&page=&size=` | Paged applications |
| PATCH | `/api/admin/applications/{id}` | Update status / notes |
| POST | `/api/admin/ai/scheme-draft` | Guideline text → draft scheme |
| POST | `/api/admin/official-sync` | Start a secured background sync |

Example:
```bash
curl -X POST http://localhost:8080/api/eligibility/check -H "Content-Type: application/json" \
  -d '{"age":30,"gender":"FEMALE","stateCode":"TS","annualIncome":120000,"occupation":"FARMER","socialCategory":"SC","areaType":"RURAL","hasDisability":false}'
```

### AI service (internal)
`POST /v1/extract-profile`, `POST /v1/reply`, `POST /v1/scheme-draft`, `GET /health`

The source monitor checks configured official RSS/HTML sources only. Specifically titled job notices from configured official HTML sources can be published with an `OFFICIAL_NOTICE` marker; ambiguous records remain in the admin review queue, and unknown details are not inferred. This is not comprehensive all-India coverage. See [docs/RECOVERY.md](docs/RECOVERY.md) for the current adapters and observed limitations.

---

## Tests

```powershell
cd backend
.\mvnw.cmd clean test
cd ..
cd ai-service
.venv\Scripts\python -m pytest tests -q
cd ..
.\gradlew.bat clean testDebugUnitTest assembleDebug
```

The backend integration suite runs Flyway V1–V6 against H2 in MySQL mode, including a migration test that verifies existing Telangana jobs are preserved and backfilled with posting locations. Run `.\mvnw.cmd clean package` for the packaged artifact.

---

## Production checklist

- [ ] Verify every scheme against official sources; set **Last verified on**
- [ ] Strong `ADMIN_PASSWORD`, `DB_PASSWORD`; secrets from a vault, not files
- [ ] HTTPS everywhere (TLS at the load balancer / nginx)
- [ ] Set `CORS_ALLOWED_ORIGINS` to your real domain
- [ ] Android: `-PapiBaseUrl=https://...`, release signing key, Play Store listing
- [ ] Rate limiting on public endpoints (e.g. at the gateway)
- [ ] Database backups; privacy policy page (DPDP Act 2023)
