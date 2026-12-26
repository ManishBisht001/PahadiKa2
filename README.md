# PahadiKa

**Apno Pahad, Apni Pehchaan.** A cultural knowledge and community platform for Uttarakhand.

Phase 2 adds account identity, server-side permissions, private media storage, an admin shell, and a database-backed homepage photo carousel. Cultural feature modules and actual wishlist/admin CRUD remain placeholders for later approved phases.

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
│       │   ├── media/            # Storage adapter, validation, private assets
│       │   └── security/         # JWT, Argon2, CORS, permission checks
│       └── main/resources/
│           ├── db/migration/     # V1 baseline and V2 identity/media schema
│           └── demo-media/       # Five attributed homepage images
├── frontend/
│   └── src/
│       ├── app/                  # Routes and app shell
│       ├── auth/                 # Session state and route guards
│       ├── components/           # Responsive navigation and UI primitives
│       ├── pages/                # Account, admin, wishlist, and feature placeholders
│       └── styles/               # Existing design tokens and Phase 2 styles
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

PowerShell does not load `.env` automatically. Set the remaining backend variables in the terminal before starting Spring Boot. At minimum set `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, and `JWT_SECRET_BASE64`. The sample also documents optional SMTP and bootstrap-admin values.

To create the first super administrator, set both `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` before the first backend start. The password must be at least 12 characters. Bootstrap creates a SUPER_ADMIN only when that email does not already exist; it does not promote an existing account.

### 2. Start PostgreSQL

```powershell
docker compose up -d postgres
docker compose ps
```

PostgreSQL listens on `localhost:5432` by default. Flyway applies V2 at backend startup.

### 3. Start the backend

From the repository root, after setting the values above:

```powershell
$env:DATABASE_URL = 'jdbc:postgresql://localhost:5432/pahadika'
$env:DATABASE_USERNAME = 'pahadika'
$env:DATABASE_PASSWORD = 'your-local-password'
$env:FRONTEND_ORIGIN = 'http://localhost:5173'
$env:SERVER_PORT = '8080'
mvn -f backend/pom.xml spring-boot:run
```

Use `http://localhost` for the frontend and API in the browser so the refresh cookie is same-site. Health is at `http://localhost:8080/api/v1/health`, OpenAPI JSON at `http://localhost:8080/v3/api-docs`, and Swagger UI at `http://localhost:8080/swagger-ui.html`.

### 4. Start the frontend

In another terminal:

```powershell
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. Register from **Login / Register**. The account returns to the profile page. A logged-in USER can open **My Profile** and the wishlist placeholder. An account with an administrative role can open **Admin foundation** at `/admin`; its dashboard API additionally checks the database permission `admin.dashboard.read`.

Password reset requests always return a neutral response. The reset email is sent only when SMTP settings are configured. The admin dashboard is seeded through environment configuration; there is no public role assignment endpoint.

## Phase 2 API outline

- `POST /api/v1/auth/register`, `/login`, `/refresh`, `/logout`
- `POST /api/v1/auth/forgot-password`, `/reset-password`
- `GET /api/v1/users/me`, `PUT /api/v1/users/me`, `GET /api/v1/users/{id}`
- `POST /api/v1/media/profile-photo` for an owner-private profile photo
- `POST /api/v1/media/photos` for a permission-checked private content photo
- `GET /api/v1/media/{id}` only returns public assets or the private asset’s owner
- `GET /api/v1/homepage/hero-slides`
- `GET /api/v1/admin/overview` requires the `admin.dashboard.read` permission

The local filesystem is the active `MediaStorage` adapter. Generated storage keys are separate from original filenames. JPEG and PNG uploads are checked against extension, declared MIME, file signature, image decoding, byte limit, and pixel limit. New uploads stay private until a later permitted publication step. Homepage demo records are public and seeded only when the carousel table is empty.

The five temporary hero photos and their creator/license links are documented in `backend/src/main/resources/demo-media/ATTRIBUTION.md`. Slide text, order, and image references are stored in `homepage_hero_slides`, so a later content tool can replace them without editing React source.

## Build and test

```powershell
cd frontend
npm run build
cd ..
mvn -f backend/pom.xml test
mvn -f backend/pom.xml package
git diff --check
```

Backend unit tests run without PostgreSQL. For full Flyway/API verification, start the backend against a local PostgreSQL database. Docker Compose is the intended local infrastructure path.

## Boundaries

This phase does not include email verification, an S3 storage implementation, gallery/community upload flows, admin CRUD, cultural content, quizzes, wishlist behavior, or points/rewards behavior. Those remain for a later approved phase.
