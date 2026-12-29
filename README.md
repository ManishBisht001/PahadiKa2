# PahadiKa

**Apno Pahad, Apni Pehchaan.** A cultural knowledge and community platform for Uttarakhand.

Phases 4 and 5 add a database-backed culture and language library, regional stories, and a moderated community gallery on top of the foundation. V6 adds hidden place discovery, gallery categories, video engagement, and story audio. Content and review state live in PostgreSQL; community media remains private until approval and publication.

## Technology choices

| Area | Version | Reason |
| --- | --- | --- |
| Node.js | 26.15.1 LTS | Installed runtime; supported by Vite 8. |
| React | 19.3.1 | Stable React line used by the existing Phase 1 application. |
| Vite | 8.4.6 | Existing stable build tool and matching React plugin. |
| React Router | 8.5.5 | Existing route and nested layout support. |
| TypeScript | 6.0.3 | Existing stable compiler line. |
| Java | 21 LTS | Installed LTS runtime supported by the backend framework. |
| Spring Boot | 4.2.1 | Keeps the approved Phase 1 baseline and adds Spring Security 7.2 integration. |
| Spring Security | 7.2.1 | Managed by Spring Boot; validates signed access JWTs. |
| Argon2 provider | Bouncy Castle 1.87 | Enables Spring Security’s Argon2id password encoder. |
| Springdoc OpenAPI | 3.2.1 | Compatible with Spring Boot 4.2. |
| PostgreSQL | 18.7 in Compose | Stable supported major with a pinned maintenance image. |
| Maven | 3.10.3 | Installed build tool. |

Passwords use Argon2id at 19 MiB, two iterations, and one lane. Access JWTs last 10 minutes by default and carry their server-side session ID and account token version. The API checks that the account and session remain active on each authenticated request, so logout, refresh-token reuse detection, and password reset also invalidate already-issued access tokens. Refresh tokens are random opaque values kept in an HttpOnly, SameSite=Strict cookie; PostgreSQL stores only their SHA-256 hashes and rotation history. Production deployments should set `REFRESH_COOKIE_SECURE=true` and use HTTPS.

## Repository layout

```text
.
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/pahadika/api/
│       │   ├── admin/            # Permission-checked dashboard overview
│       │   ├── common/api/       # Consistent errors and exception mapping
│       │   ├── homepage/         # Public carousel API and demo seeder
│       │   ├── identity/         # Accounts, profiles, reset, sessions
│       │   ├── culture/          # Culture topics, comparisons, languages, lessons, stories
│       │   ├── locations/        # Districts, tourist places, public/admin APIs
│       │   ├── media/            # Storage adapter, validation, private assets
│       │   └── security/         # JWT, Argon2, CORS, permission checks
│       └── main/resources/
│           ├── db/migration/     # V1–V7 additive schema and taxonomy migrations
│           └── demo-media/       # Attributed homepage and location demo images
├── frontend/
│   └── src/
│       ├── app/                  # Routes and app shell
│       ├── auth/                 # Session state and route guards
│       ├── components/           # Responsive navigation and UI primitives
│       ├── culture/              # Culture, story, language, and lesson pages and types
│       ├── pages/                # Account, Explore, and admin workspaces
│       └── styles/               # Shared design tokens and feature styles
├── .env.example
└── compose.yaml
```

## Local setup

### 1. Configure local environment

```powershell
Copy-Item .env.example .env
```

Replace `POSTGRES_PASSWORD` and `DATABASE_PASSWORD` in `.env` with the same local-only value. Generate `JWT_SECRET_BASE64` for your local session (do not commit it):

```powershell
$jwtKey = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($jwtKey)
$env:JWT_SECRET_BASE64 = [Convert]::ToBase64String($jwtKey)
```

The backend imports the repository root `.env` when started from either the repository root or the `backend` folder. It uses `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` for both the datasource and Flyway. Windows process, user, or machine environment variables and command-line arguments take precedence over `.env`, so an existing `DATABASE_PASSWORD` override can replace the file value.

To create the first super administrator, set both `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` before the first backend start. The password must be at least 12 characters. Bootstrap creates a SUPER_ADMIN only when that email does not already exist; it does not promote an existing account.

### 2. Start PostgreSQL

```powershell
docker compose up -d postgres
docker compose ps
```

PostgreSQL listens on `localhost:5432` by default. Flyway applies the additive V1 through V9 migrations at backend startup. The migrations seed taxonomies only; they do not add trial stories, quiz answers, festival dates, or other sample content.

### 3. Start the backend

From the repository root, after filling in `.env`:

```powershell
mvn -f backend/pom.xml spring-boot:run
```

Health is at `http://localhost:8081/api/v1/health`, OpenAPI JSON at `http://localhost:8081/v3/api-docs`, and Swagger UI at `http://localhost:8081/swagger-ui.html`.

### 4. Start the frontend

In another terminal:

```powershell
cd frontend
npm install
npm run dev
```

Open `http://127.0.0.1:5173` or `http://localhost:5173`. In development, Vite forwards `/api` requests to Spring Boot at `http://127.0.0.1:8081`, so the browser uses one origin for the frontend, API, and refresh cookie. Change `VITE_API_BASE_URL` only when the frontend should call a separate API origin. Register from **Login / Register**. Admins can manage culture and learning content at `/admin/content`; the backend requires the `culture.manage` permission.

Password reset requests always return a neutral response. The reset email is sent only when SMTP settings are configured. The admin dashboard is seeded through environment configuration; there is no public role assignment endpoint.

## Phase 2–4 API outline

- `POST /api/v1/auth/register`, `/login`, `/refresh`, `/logout`
- `POST /api/v1/auth/forgot-password`, `/reset-password`
- `GET /api/v1/users/me`, `PUT /api/v1/users/me`, `GET /api/v1/users/{id}`
- `POST /api/v1/media/profile-photo` for an owner-private profile photo
- `POST /api/v1/media/photos` for a permission-checked private content photo
- `GET /api/v1/media/{id}` only returns public assets or the private asset’s owner
- `GET /api/v1/homepage/hero-slides`
- `GET /api/v1/admin/overview` requires the `admin.dashboard.read` permission
- `GET /api/v1/districts` and `/districts/{slug}`
- `GET /api/v1/districts/{slug}/places`
- `GET /api/v1/places` and `/places/{slug}`
- District and place listings accept `search`, `district`, `category`, `page`, and `size` as applicable.
- `/api/v1/admin/districts` and `/api/v1/admin/places` support permission-gated list, read, create, update, and deactivate operations. They require `locations.manage`, granted to ADMIN and SUPER_ADMIN.
- `GET /api/v1/culture/categories`, `/culture/topics`, and `/culture/comparisons` expose active, published culture content.
- `GET /api/v1/languages`, `/languages/{languageSlug}/categories`, and `/languages/{languageSlug}/lessons` expose published language and lesson content.
- `GET /api/v1/stories/categories` and `/stories` support category, language, search, and pagination filters.
- `/api/v1/admin/culture/categories`, `/culture/topics`, and `/culture/comparisons`; `/languages`, `/language-categories`, `/language-lessons`; and `/story-categories`, `/stories` support permission-gated content management. They require `culture.manage`, granted to ADMIN and SUPER_ADMIN.
- `POST /api/v1/media/audio` stores lesson audio using the existing local media adapter; audio is private until its lesson is published.
- `/api/v1/admin/culture/topics/simple` and `/api/v1/admin/stories/simple` accept short admin forms and generate internal slugs and metadata. Community story submissions continue to use their separate owner and moderation routes.
- `/api/v1/admin/gallery` manages administrator-owned gallery media. Photo and video records stay private until published and are not community submissions.
- `/api/v1/festivals` and `/api/v1/news` serve published records. Admin writes use `/api/v1/admin/festivals` and `/api/v1/admin/news`; festival dates are optional.
- `/api/v1/quizzes` exposes published questions and answer options without correct-answer fields. `/api/v1/quizzes/attempts` scores submissions on the server and stores an attempt snapshot; admin question writes use `/api/v1/admin/quizzes`.
- `GET /api/v1/community/gallery` filters the approved photo/video gallery by category and media type. Place context is shown on contributions without acting as a gallery category.
- `/api/v1/community/submissions` supports user contributions and regional stories, including optional audio and translations. Moderation actions are audited; only approved, published records are public.
- `/api/v1/community/gallery/{id}/like`, `/watchlist`, and `/api/v1/community/watchlist` provide persistent, authenticated video engagement with duplicate prevention.
- `/api/v1/community/places/{placeSlug}/experiences` lists approved visitor experiences attached to an existing place.
- `/api/v1/places?hidden=true` lists Hidden Places; normal place and district listings exclude them. Admins can create and edit Hidden Places from `/admin/locations`.

Administrators can manage districts and places at `/admin/locations`, media at `/admin/gallery`, and culture, learning, stories, quizzes, festivals, and news from the simplified Admin Desk. Place images use the existing `/api/v1/media/photos` upload endpoint and stay private until the place and its district are published. Public APIs return only active, published records.

The `DEMO_LOCATIONS_ENABLED` setting controls seeding of temporary, attributed location images. The seed catalog contains one place in each of Uttarakhand's 13 districts. These records are marked `NEEDS_REVIEW`; histories and travel instructions remain review placeholders, and only Baijnath has coordinates because its source is recorded. The source list is in `backend/src/main/resources/locations/DEMO_CONTENT_SOURCES.md`. Temporary images are general Uttarakhand photographs, visibly labeled as not verified views of the featured districts or places.

The map defaults to OpenStreetMap tiles. `VITE_MAP_TILE_URL` and `VITE_MAP_TILE_ATTRIBUTION` in the root `.env` configure another compatible public tile provider; Vite reads the root environment file while exposing only variables with the `VITE_` prefix to the frontend. Records without sourced coordinates show a map-unavailable explanation instead of an estimated pin.

The local filesystem is the active `MediaStorage` adapter. Generated storage keys are separate from original filenames. JPEG and PNG uploads are checked against extension, declared MIME, file signature, image decoding, byte limit, and pixel limit. MP3, M4A, OGG, WAV, and WebM audio and MP4/WebM video are checked against filename, normalized MIME, signature, and byte limit. Content uploads stay private until the associated published record makes them public. Homepage demo records are public and seeded only when the carousel table is empty.

The temporary hero and location photographs and their creator/license links are documented in `backend/src/main/resources/demo-media/ATTRIBUTION.md`. Slide text and location image references are stored in PostgreSQL, so admins can replace content without editing React source.

## Build and test

```powershell
cd frontend
npm run build
npm run typecheck
cd ..
mvn -f backend/pom.xml test
powershell -ExecutionPolicy Bypass -File backend/.verification/phase3-smoke.ps1
powershell -ExecutionPolicy Bypass -File backend/.verification/phase6-smoke.ps1
```

The Maven suite includes backend unit tests. The Phase 3 smoke script starts an isolated local PostgreSQL instance, applies all Flyway migrations, checks the APIs and admin permissions, and repeats the Phase 2 identity/media regression checks. The Phase 6 smoke script uses a disposable PostgreSQL 19 cluster to verify migration startup, profiles, search, wishlists, quiz scoring/history, lesson audio, video details, feedback moderation, and admin audit records, then removes its temporary database and media files. Flyway currently logs that its latest verified PostgreSQL major is 18.

## Boundaries

## Phase 6 account and stability features

- `GET /api/v1/search?q=...` returns up to 90 published results across destinations, districts, festivals, news, stories, language lessons, culture topics, admin gallery items, and approved community records using one database query.
- Authenticated users can manage `PLACE`, `STORY`, and `FESTIVAL` entries through `/api/v1/wishlist` and `/api/v1/wishlist/{type}/{id}`. The unique database key prevents duplicate saves.
- `GET /api/v1/users/me/activity` and `/users/me/quiz-history` return account activity and server-scored quiz history. Quiz achievements are derived from saved attempts; the high-score threshold is at least 90%. `/api/v1/quizzes/leaderboard` returns display names and score aggregates only.
- `POST /api/v1/feedback` accepts website feedback, reports of existing published content, and contact messages. The public endpoint limits each source address to five submissions per hour in the running application. Admin review and delete routes require `feedback.manage`.
- Profile updates support a display name. `POST /api/v1/users/me/password` checks the current password, rotates the password hash, and revokes active refresh sessions.
- Boli Sikho lessons and each lesson example can reference their own pronunciation audio. Admins can upload or record WebM audio, preview it, replace it, or remove it. Public lesson pages use explicit play controls and do not autoplay.
- Admin gallery videos support title, description, optional thumbnail, publication state, and public detail pages at `/videos/{id}`. Video storage remains local with existing MP4/WebM size and signature checks. The current media endpoint serves whole files and does not implement HTTP byte-range streaming or transcoding; playback is reliable for supported files within the configured upload limit.
- Admin writes under `/api/v1/admin/**` append actor, action, target and timestamp information to the existing `admin_audit_logs` table. Request bodies and credentials are not copied into the audit log.

### Reliable Windows startup

Use PowerShell from the repository root:

```powershell
Set-ExecutionPolicy -Scope Process Bypass
.\start-pahadika.ps1
```

The script checks the `postgresql-x64-19` service, detects owners of ports 8081 and 5173, reuses responding PahadiKa instances, waits for API health and the Vite page, and leaves unrelated port owners running. It stores only the PIDs and start times of processes it started under the ignored `var/startup` directory. Timestamped logs are also written there. To stop only those tracked backend and frontend process trees:

```powershell
.\stop-pahadika.ps1
```

PostgreSQL is left running. If a port is occupied by another process, the script identifies its process name and PID and exits without terminating it. The script does not set or replace environment variables; Spring Boot loads the root `.env` through `backend/src/main/resources/application.yml`.

Manual fallback, in separate PowerShell windows:

```powershell
Start-Service postgresql-x64-19
mvn -f backend/pom.xml spring-boot:run
```

```powershell
Set-Location frontend
npm run dev
```

Vite serves `http://127.0.0.1:5173` and proxies `/api` to `http://127.0.0.1:8081`. Backend readiness is `http://127.0.0.1:8081/api/v1/health`.

The current implementation covers Explore Uttarakhand, Pahadi Rang, Boli Sikho, Sanskriti Gyan, quizzes, festivals, news, accounts, search, wishlists, feedback and their admin/moderation workflows. V9 is additive; historical V1–V8 migrations remain unchanged.
