# SocietyScope

**Geospatial Rental Discovery and Housing Society Intelligence Platform**

SocietyScope is a geospatial platform designed to help people explore housing societies, discover rental properties, understand nearby infrastructure, and analyze residential areas across the Pune Metropolitan Region. It combines interactive mapping, location-based discovery, structured property information, and rental analytics to make housing decisions more transparent and data-driven.

## Initial Scope

The initial geographical focus is the Pune Metropolitan Region (PMR), Maharashtra, India.

### Initial Localities

- Baner
- Wakad
- Hinjawadi
- Kharadi

**Important geographical distinction:** A locality and its administrative jurisdiction are separate concepts. SocietyScope will store `locality`, `administrative_jurisdiction`, and `metropolitan_region` independently rather than assuming that every locality belongs to the same municipal corporation or administrative authority.

### Regional Units and Conventions

| Attribute                   | Standard              |
| --------------------------- | --------------------- |
| Currency                    | INR (₹)               |
| Rental period               | Monthly               |
| Area                        | Square feet (sq. ft.) |
| Distance                    | Kilometres (km)       |
| Coordinate reference system | WGS84 (SRID 4326)     |
| Geographic coordinate order | Longitude, latitude   |

## Core Features

- Interactive housing society exploration.
- Location-based discovery of nearby infrastructure.
- Rental property discovery and listing management.
- Society and property comparison.
- Geospatial searches and distance calculations.
- Rental price statistics and historical trends.
- Data import, validation, and quality management.
- User accounts, saved properties, and role-based administration.

## Technology Stack

### Backend

- Java 21
- Spring Boot
- Spring Web MVC
- Spring Data JPA
- Hibernate
- Spring Security
- Bean Validation
- Flyway

### Database

- PostgreSQL 16
- PostGIS 3.4
- GiST spatial indexes
- Spring JDBC and native SQL for specialized geospatial queries

### Frontend

- Next.js App Router
- React
- TypeScript (strict mode)
- Tailwind CSS
- MapLibre GL JS

### Infrastructure and Development Tools

- Docker
- Docker Compose
- Git
- GitHub
- IntelliJ IDEA

## Architecture

SocietyScope follows a **modular monolith architecture** rather than introducing microservices prematurely.

The planned backend modules are:

- `infrastructure`
- `user`
- `society`
- `property`
- `search`
- `geospatial`
- `moderation`
- `analytics`
- `dataimport`

Each module owns its domain logic and persistence responsibilities. Cross-module repository access is not permitted; modules communicate through explicitly exposed service interfaces or application-level contracts.

PostgreSQL and PostGIS provide relational and spatial persistence. Spring Data JPA handles ordinary domain persistence, while Spring JDBC and native SQL support specialized spatial and analytical operations. Flyway manages database schema migrations.

The frontend communicates with the backend through versioned REST APIs using JSON and GeoJSON where appropriate.

See [ADR-001: Modular Monolith and PostGIS](docs/architecture/ADR-001-modular-monolith-and-postgis.md) for the accepted architectural decisions.

## Monorepo Structure

The project follows a monorepo architecture to keep the backend, frontend, infrastructure, documentation, and data-related guidance organized in one repository.

```text
SocietyScope/
│
├── backend/
│   └── Java Spring Boot application
│
├── frontend/
│   └── Next.js application
│
├── infra/
│   └── Docker and infrastructure configuration
│
├── docs/
│   ├── architecture/
│   │   └── ADR-001-modular-monolith-and-postgis.md
│   └── data-governance/
│       └── pune-scope-and-licensing.md
│
├── data/
│   └── Local geospatial datasets
│       (not committed to Git)
│
├── .gitignore
├── LICENSE
└── README.md
```

### Directory Responsibilities

| Directory   | Responsibility                                                       |
| ----------- | -------------------------------------------------------------------- |
| `backend/`  | REST APIs, business logic, security, and geospatial operations       |
| `frontend/` | User interface, maps, search, and property discovery                 |
| `infra/`    | Docker Compose and infrastructure configuration                      |
| `docs/`     | Architecture decisions, database design, and technical documentation |
| `data/`     | Local geospatial datasets and import-related resources               |

## Data Governance and Licensing

### OpenStreetMap Data

SocietyScope may use OpenStreetMap (OSM) data for geographic information such as roads, buildings, amenities, and points of interest, subject to data availability and licensing.

OpenStreetMap data is distributed under the **Open Database License (ODbL-1.0)**.

Requirements include:

- Provide appropriate OpenStreetMap attribution wherever required.
- Use the attribution text `© OpenStreetMap contributors` on maps and applicable user interfaces and CSV exports.
- Respect ODbL obligations when using or distributing OSM-derived databases.
- Track data sources, retrieval dates, dataset versions, and applicable licences.
- Avoid unauthorized scraping of property portals or third-party services.
- Respect service usage policies, rate limits, and data-provider terms.

**Important licensing distinction:** The SocietyScope source code is licensed under Apache License 2.0. OpenStreetMap geographic data remains subject to its own ODbL-1.0 licensing requirements. The source-code licence does not replace or override the data licence.

OSM-derived geographic reference data will be logically separated from independent user-submitted rental listings. This separation supports provenance and licensing review; it does not automatically determine the licensing obligations of a combined database.

### Data Quality Standards

Missing information must never be silently interpreted as a confirmed absence.

- `UNKNOWN`: Information has not been collected or verified.
- `NONE`: Information has been checked and confirmed to be absent.

Where applicable, records will distinguish verified, imported-unverified, approximate, unknown, and rejected data.

Approximate coordinates must be explicitly identified. Demonstration records must be identifiable through an `is_sample_data` flag or an equivalent mechanism.

### Property Listing Governance

- Owner-submitted listings must undergo an administrative approval process before becoming publicly visible.
- New submissions must use the `PENDING_REVIEW` moderation state.
- Listing information should have traceable sources.
- Users should be able to report inaccurate or suspicious listings.
- Private owner information must be protected and minimized.
- Property data must be collected through authorized submissions, licensed providers, or permitted sources.
- Rental prices and availability must not be invented or presented as verified facts.

See [Pune Scope and Data Governance](docs/data-governance/pune-scope-and-licensing.md) for the detailed data policies.

## Development Status

**Current stage:** Phase 1 – Project Foundation

### Phase 0 – Planning and Architecture

- [x] Project scope and initial geographical boundaries.
- [x] Technology stack selection.
- [x] Modular monolith architecture decision.
- [x] Database and PostGIS technology decision.
- [x] Data governance and licensing principles.

### Phase 1 – Environment and Project Foundation

- [x] Task 1.1 – Development environment and toolchain verification.
- [x] Task 1.2 – Docker Compose and PostgreSQL/PostGIS setup.
- [x] Task 1.3 – Spring Boot backend foundation.
- [x] Task 1.4 – Next.js frontend foundation.
- [x] Task 1.5 – Environment configuration.
- [x] Task 1.6 – Initial backend, database, and frontend integration.

Tasks 1.3–1.6 will be marked complete after their respective implementation and verification checkpoints pass.

## Local Development Setup

### Prerequisites

Install the following tools:

- Java 21 JDK
- Docker Desktop with Docker Compose
- Node.js and npm
- Git
- Maven Wrapper included in the backend repository

### 1. Database – PostgreSQL and PostGIS

Open PowerShell in the repository root:

```powershell
cd infra
Copy-Item .env.example .env
```

Edit `infra/.env` and configure the database name, username, password, and host port.

If Windows already reserves port `5432`, choose an available port, such as:

```properties
POSTGRES_PORT=5433
```

Start the database:

```powershell
docker compose up -d
docker compose ps
```

Verify that the PostgreSQL service reports `healthy` before proceeding.

### 2. Backend – Spring Boot

Open another PowerShell terminal in the repository root:

```powershell
cd backend
Copy-Item .env.example .env
```

Edit `backend/.env`:

- Set `DB_PORT` to match `POSTGRES_PORT` in `infra/.env`.
- Set `DB_PASSWORD` to match the PostgreSQL password in `infra/.env`.
- Ensure the database name and username match the database configuration.

Start the Spring Boot application using the Maven Wrapper:

```powershell
.\mvnw.cmd spring-boot:run
```

Verify the following endpoints:

- Custom application health: [http://localhost:8080/api/v1/health](http://localhost:8080/api/v1/health)
- Spring Boot Actuator health: [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)

The custom health endpoint should report the backend, database, and PostGIS status.

### 3. Frontend – Next.js

Open a third PowerShell terminal in the repository root:

```powershell
cd frontend
Copy-Item .env.example .env.local
```

Verify that `frontend/.env.local` contains:

```properties
NEXT_PUBLIC_API_BASE_URL=http://localhost:8080
```

Install dependencies and start the development server:

```powershell
npm install
npm run dev
```

Open the application:

[http://localhost:3000](http://localhost:3000)

The frontend should load and display the backend health status.

### Environment and Security Notes

- Never commit `.env`, `.env.local`, passwords, API keys, or other secrets.
- Keep `.env.example` files updated with placeholder values only.
- `POSTGRES_PORT` is the host-side port. PostgreSQL listens on port `5432` inside its container.
- When the backend runs directly on Windows, it connects through `127.0.0.1` and the configured host port.
- If the backend is later containerized, it should connect through the PostgreSQL Compose service name and internal port `5432`.
- Restart the Next.js development server after changing frontend environment variables.
- Do not use development credentials in production.

## Project Principles

1. Build with strong Java and Spring fundamentals.
2. Prefer maintainable architecture over unnecessary complexity.
3. Use PostgreSQL and PostGIS for structured and geospatial data.
4. Maintain data provenance, accuracy, and licensing compliance.
5. Protect user information and secure application endpoints.
6. Build incrementally with testing and documentation.
7. Keep architectural decisions explicit and reviewable.
8. Never represent unverified or sample data as factual information.

## License
git 
The SocietyScope source code is licensed under the Apache License 2.0.

See the `LICENSE` file for the complete licence text.

Geographic datasets obtained from OpenStreetMap remain subject to ODbL-1.0 and applicable attribution requirements.
