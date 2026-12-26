# SocietyScope

**Geospatial Rental Discovery and Housing Society Intelligence Platform**

SocietyScope is a full-stack geospatial rental discovery platform for the Pune Metropolitan Region (PMR), Maharashtra, India. It combines PostgreSQL + PostGIS spatial indexing, modular Spring Boot REST APIs, four-eyes moderation with append-only audit logs, transparent rent/sale price analytics (`PERCENTILE_CONT(0.5)` median and ₹/sq. ft.), and a Next.js App Router frontend with interactive Leaflet + OpenStreetMap views.

## Geographical Scope & Conventions

The initial target region is the **Pune Metropolitan Region (PMR)** across four localities:

- **Baner** (`PMC`)
- **Wakad** (`PCMC`)
- **Hinjawadi** (jurisdiction intentionally nullable pending authoritative verification)
- **Kharadi** (`PMC`)

**Jurisdictional Separation:** `locality`, `administrative_jurisdiction`, and `metropolitan_region` are modeled independently using composite foreign keys rather than assuming one municipal authority covers all PMR localities.

| Attribute                   | Standard              |
| --------------------------- | --------------------- |
| Currency                    | INR (₹)               |
| Rental period               | Monthly               |
| Area                        | Square feet (`sq. ft.`) |
| Distance                    | Kilometres (`km`)     |
| Spatial reference system | WGS84 (`SRID 4326`)   |
| Geographic coordinate order | `(longitude, latitude)` in PostGIS; `[latitude, longitude]` in Leaflet |

## Core Features

- **Geospatial Property Discovery**: Filter approved non-sample rentals by locality, monthly rent band (INR), room configuration (`BHK`, `1 RK`, `STUDIO`, `SHARED_ROOM`, `PG`), furnishing, tenant preference, and PostGIS `ST_DWithin` radius search sorted by distance (`km`).
- **Interactive OpenStreetMap Views**: Leaflet maps on Discovery (`/`), Property Detail (`/properties/[id]`), and Coordinate Pinning (`/submit`) with click-to-set WGS84 coordinates and dynamic radius circles.
- **Nearby Infrastructure & Provenance**: Distance queries for nearby verified places (hospitals, bus/metro stops, schools, tech parks) with OpenStreetMap `ODbL-1.0` attribution (`© OpenStreetMap contributors`).
- **Price Analytics**: PostgreSQL `PERCENTILE_CONT(0.5)` median, average, min/max, and `Avg ₹ / sq. ft.` benchmarks over verified non-sample `RENT` and `SALE` observations.
- **Protected Owner Contacts & Bookmarks**: Authenticated bookmarking for properties/societies and strict PII isolation (`property_contacts`) returning `401` for anonymous callers and `404` for hidden `PENDING_REVIEW` listings.
- **Governance, Four-Eyes Moderation & Audit Logs**: Submitted properties start in `PENDING_REVIEW` (submitters cannot self-approve), backed by a trigger-protected append-only `moderation_audit_logs` table and a role-gated `/moderation` console.

## Technology Stack

### Backend
- **Java 21**, **Spring Boot 4.2.0**
- Spring Web MVC, Spring Data JPA (`hibernate.ddl-auto: validate`), Spring JDBC (`NamedParameterJdbcTemplate`), Spring Security (stateless HS256 JWT + BCrypt), Bean Validation, Actuator
- **Flyway** (`V1`–`V4` managing 18 domain tables, indexes, and audit guards)

### Database
- **PostgreSQL 16** + **PostGIS 3.4** (`postgis/postgis:16-3.4`)
- Geometry & functional geography `GiST` indexes, partial verified analytics indexes, composite foreign keys, SQL `CHECK` constraints, and append-only audit trigger

### Frontend
- **Next.js 16.5.1** (App Router + Turbopack), **React 19.3.1**, **TypeScript 5** (strict mode)
- **Tailwind CSS 4**, **Leaflet** (`leaflet` + `@types/leaflet` with dynamic SSR-safe client loading)

### Infrastructure & CI
- Docker & Docker Compose (`infra/docker-compose.yml`)
- GitHub Actions CI ([.github/workflows/ci.yml](.github/workflows/ci.yml)) running backend Maven tests against PostGIS 16-3.4 and frontend TypeScript, ESLint, and Next.js build checks

## Architecture

SocietyScope is structured as a **Spring Boot modular monolith** ([ADR-001](docs/architecture/ADR-001-modular-monolith-and-postgis.md)). Modules own their domain entities and repositories and interact through service interfaces:

| Backend Package | Responsibility |
|---|---|
| `infrastructure` | Security config, HS256 JWT service/filter, JSON `401`/`403` handlers, `GlobalExceptionHandler`, `PageResponse`, base auditing entities |
| `user` | Registration, login, `/api/v1/auth/me`, role & account lifecycle (`USER`, `MODERATOR`, `ADMIN`) |
| `geospatial` | PMR regions, jurisdictions, localities, coordinate validation, OSM `nearby_places` + PostGIS search |
| `society` | Housing societies with locality composite FK integrity and PostGIS coordinates |
| `property` | Property listings, amenities (`1NF` normalized), `KNOWN`/`UNKNOWN` carpet area invariants, private `property_contacts` |
| `search` | Native SQL + PostGIS `ST_DWithin` / `ST_Distance` discovery queries over approved non-sample properties |
| `moderation` | Property/society/nearby-place/report workflows, four-eyes rules, trigger-guarded `moderation_audit_logs` |
| `bookmark` | `saved_properties` and `saved_societies` user shortlists with uniqueness & visibility enforcement |
| `analytics` | Verified `price_records` ingestion, moderation, and `PERCENTILE_CONT(0.5)` / `₹ per sq. ft.` aggregations |
| `dataimport` | `data_sources` provenance & licence lookup (`OPENSTREETMAP`, `USER_SUBMISSION`, `ADMIN_ENTRY`) |

## Monorepo Structure

```text
SocietyScope/
├── .github/workflows/ci.yml      # GitHub Actions CI (backend + PostGIS, frontend build)
├── backend/                      # Spring Boot 4 / Java 21 REST API + Flyway migrations (V1-V4)
├── frontend/                     # Next.js 16 App Router + Tailwind + Leaflet UI
├── infra/
│   ├── docker-compose.yml        # PostgreSQL 16 + PostGIS 3.4 container
│   └── scripts/                  # Repeatable PMR demo seed SQL & PowerShell runner
├── docs/
│   ├── architecture/             # ADR-001 modular monolith & PostGIS decisions
│   ├── data-governance/          # PMR scope, units, and ODbL-1.0 attribution rules
│   └── database/                 # ER model, logical model, and physical schema plan
├── LICENSE
└── README.md
```

## REST API Overview

| Domain | Endpoints | Access |
|---|---|---|
| **Health** | `GET /api/v1/health`, `GET /actuator/health` | Public (`show-details: when_authorized`) |
| **Auth** | `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `GET /api/v1/auth/me` | Public register/login; JWT for `/me` |
| **Geography & Nearby Places** | `GET /api/v1/regions`, `GET /api/v1/localities/**`, `GET /api/v1/nearby-places/**`, `POST /api/v1/nearby-places` | Public GET; `MODERATOR`/`ADMIN` POST |
| **Societies** | `GET /api/v1/societies/**`, `POST /api/v1/societies`, `PATCH /api/v1/societies/**`, `PUT /api/v1/societies/*/location` | Public GET; Auth POST; `MODERATOR`/`ADMIN` PATCH/location |
| **Properties & Contacts** | `GET /api/v1/amenities`, `GET /api/v1/properties/{id}`, `/nearby-places`, `POST /api/v1/properties`, `GET /api/v1/properties/mine`, `PUT /api/v1/properties/{id}/location`, `PUT`/`GET /api/v1/properties/{id}/contact` | Public approved reads; Auth for `/mine`, `/contact`, submit; Owner/Mod edit |
| **Search** | `GET /api/v1/search/properties` | Public (returns `APPROVED`, `is_sample_data = false` only) |
| **Bookmarks** | `GET`/`POST`/`DELETE /api/v1/bookmarks/properties/**`, `/societies/**` | Authenticated |
| **Analytics** | `GET /api/v1/analytics/localities/{code}/summary`, `/societies/{id}/summary`, `POST /api/v1/analytics/price-records` | Public summary GET; `MODERATOR`/`ADMIN` POST |
| **Moderation** | `GET`/`POST /api/v1/moderation/{properties,societies,nearby-places,price-records,reports}/**`, `POST /api/v1/properties/{id}/reports` | Auth for reporting; `MODERATOR`/`ADMIN` for all `/moderation/**` |

## Development Status

- [x] **Phase 0**: Architecture (`ADR-001`), PMR governance & ODbL-1.0 policy
- [x] **Phase 1**: Monorepo foundation, Docker PostGIS, Spring Boot health probe, Next.js foundation
- [x] **Phase 2**: PostgreSQL + PostGIS schema (`V1`–`V4`), GiST indexes, append-only audit triggers, PMR seed data
- [x] **Phase 3**: Core modular monolith (`geospatial`, `society`, `property`, `dataimport`) + Mockito/WebMvcTest suite
- [x] **Phase 4**: Stateless HS256 JWT authentication, ownership checks, visibility controls & RBAC
- [x] **Phase 5**: Moderation queues, listing reports, four-eyes approval, native PostGIS coordinate persistence
- [x] **Phase 6**: PostGIS property radius search, OSM nearby places attribution & SQL integration tests
- [x] **Phase 7**: Saved bookmarks, private `property_contacts` PII isolation & `PERCENTILE_CONT(0.5)` price analytics
- [x] **Phase 8**: Next.js 16 frontend (`/`, `/login`, `/register`, `/properties/[id]`, `/submit`, `/dashboard`, `/bookmarks`, `/moderation`), interactive Leaflet + OpenStreetMap maps, PMR demo seed scripts, and GitHub Actions CI

## Local Development Setup

### Prerequisites
- Java 21 JDK
- Docker Desktop with Docker Compose
- Node.js 20+ (Node 22 recommended) and `npm`
- Git

### 1. Database — PostgreSQL & PostGIS

```powershell
cd infra
Copy-Item .env.example .env
```

Edit `infra/.env` (set `POSTGRES_PASSWORD`, and set `POSTGRES_PORT=5433` if port `5432` is already occupied on Windows), then start the database:

```powershell
docker compose up -d
docker compose ps
```

Wait until `societyscope-postgres` shows `healthy`.

### 2. Backend — Spring Boot

```powershell
cd backend
Copy-Item .env.example .env
```

Edit `backend/.env`:
- Match `DB_PORT`, `DB_NAME`, `DB_USERNAME`, and `DB_PASSWORD` to `infra/.env`.
- Set `JWT_SECRET` to a **Base64-encoded 256-bit (32+ byte) secret** (HS256 startup validation enforces >= 32 decoded bytes). You can generate one in PowerShell:

```powershell
[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))
```

Start the API server (Flyway automatically applies `V1`–`V4` on startup):

```powershell
.\mvnw.cmd spring-boot:run
```

Verify health at [http://localhost:8080/api/v1/health](http://localhost:8080/api/v1/health).

### 3. Optional: Seed Realistic PMR Demo Data

Once the backend has applied `V1`–`V4`, populate sample Baner/Wakad/Hinjawadi/Kharadi societies, properties, contacts, OSM nearby places, price observations, and an open listing report:

```powershell
cd infra
.\scripts\seed-demo-data.ps1
```

### 4. Frontend — Next.js

```powershell
cd frontend
Copy-Item .env.example .env.local
npm install
npm run dev
```

Open **`http://localhost:3000`**.

### 5. Promoting a Local User to `MODERATOR` or `ADMIN`

`POST /api/v1/auth/register` always creates `USER` accounts. To test `/moderation`:
1. Register an account via **`http://localhost:3000/register`**.
2. Update the role directly in PostgreSQL from `infra\`:

```powershell
docker compose exec postgres psql -U societyscope_user -d societyscope -c "UPDATE users SET role = 'MODERATOR' WHERE email_normalized = 'mod@societyscope.dev';"
```

*(Use `'ADMIN'` for administrator access.)*
3. Sign out and sign back in at `/login` so a fresh JWT containing the new role claim is issued.

## Verification & Testing

- **Backend (151 unit, WebMvc slice, and PostgreSQL/PostGIS integration tests)** — requires `societyscope-postgres` running:

```powershell
cd backend
.\mvnw.cmd clean test
```

- **Frontend checks**:

```powershell
cd frontend
npx tsc --noEmit
npm run lint
npm run build
```

## Data Governance & Licensing

- **Source code**: Licensed under **Apache License 2.0** ([LICENSE](LICENSE)).
- **OpenStreetMap data & tiles**: Distributed under the **Open Database License (ODbL-1.0)**. UI screens displaying OSM nearby places or Leaflet map tiles visibly display `© OpenStreetMap contributors`.
- **No fabricated missing values**: Unknown carpet areas stay `carpetAreaStatus = 'UNKNOWN'` (`carpet_area_sqft IS NULL`) and render as `Area not available`, never `0 sq. ft.`.

See [Pune Scope and Data Governance](docs/data-governance/pune-scope-and-licensing.md) for full policy details.
