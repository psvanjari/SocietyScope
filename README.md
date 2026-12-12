
# SocietyScope

**Geospatial Rental Discovery and Housing Society Intelligence Platform**

SocietyScope is a geospatial platform designed to help people explore housing societies, discover rental properties, understand nearby infrastructure, and analyze residential areas across the Pune Metropolitan Region. It combines interactive mapping, location-based discovery, structured property information, and rental analytics to make housing decisions more transparent and data-driven.

## Initial Scope

The initial geographical focus is the Pune Metropolitan Region, Maharashtra, India.

### Initial Localities

- Baner
- Wakad
- Hinjawadi
- Kharadi

**Important geographical distinction:** A locality and its administrative jurisdiction are separate concepts. SocietyScope will store them independently rather than assuming that every locality belongs to the same municipal corporation or administrative authority.

### Regional Units and Conventions

| Attribute | Standard |
|---|---|
| Currency | INR (₹) |
| Rental period | Monthly |
| Area | Square feet (sq. ft.) |
| Distance | Kilometres (km) |
| Coordinate reference system | WGS84 |
| Geographic coordinates | Latitude and longitude |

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
- PostgreSQL
- PostGIS
- GiST spatial indexes
- Native SQL for specialized geospatial queries

### Frontend
- Next.js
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
│   └── Architecture, database design,
│       API documentation, and project notes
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

| Directory | Responsibility |
|---|---|
| `backend/` | REST APIs, business logic, security, and geospatial operations |
| `frontend/` | User interface, maps, search, and property discovery |
| `infra/` | Docker Compose and infrastructure configuration |
| `docs/` | Architecture decisions, database design, and technical documentation |
| `data/` | Local geospatial datasets and import-related resources |

The application will initially follow a **modular monolith architecture** rather than introducing microservices prematurely.

## Data Governance and Licensing

### OpenStreetMap Data

SocietyScope may use OpenStreetMap (OSM) data for geographic information such as roads, buildings, amenities, and points of interest, subject to data availability and licensing.

OpenStreetMap data is distributed under the **Open Database License (ODbL-1.0)**.

Requirements include:

- Provide appropriate OpenStreetMap attribution wherever required.
- Respect ODbL obligations when using or distributing OSM-derived databases.
- Track data sources, import dates, versions, and applicable licences.
- Avoid unauthorized scraping of property portals or third-party services.
- Respect service usage policies, rate limits, and data-provider terms.

**Important licensing distinction:** The SocietyScope source code is licensed under Apache License 2.0. OpenStreetMap geographic data remains subject to its own ODbL-1.0 licensing requirements. The source-code licence does not replace or override the data licence.

### Data Quality Standards

Missing information must never be silently interpreted as a confirmed absence.

- `UNKNOWN`: Information has not been collected or verified.
- `NONE`: Information has been checked and confirmed to be absent.

Where applicable, records will distinguish verified, imported-unverified, approximate, unknown, and rejected data.

### Property Listing Governance

- Owner-submitted listings must undergo an administrative approval process before becoming publicly visible.
- Listing information should have traceable sources.
- Users should be able to report inaccurate or suspicious listings.
- Private owner information must be protected.
- Property data must be collected through authorized submissions, licensed providers, or permitted sources.

## Development Status

<text-placeholder></text-placeholder>

**Current stage:** Phase 1 – Project Foundation

- [x] Phase 0 – Planning and architecture decisions
- [ ] Task 1.1 – Development environment verification
- [ ] Task 1.2 – Docker Compose and PostgreSQL/PostGIS setup
- [ ] Task 1.3 – Backend project foundation
- [ ] Task 1.4 – Frontend project foundation
- [ ] Task 1.5 – Environment configuration
- [ ] Task 1.6 – Initial integration and health checks

Detailed local Docker, backend, and frontend setup instructions will be added progressively during Tasks 1.2–1.6.

## Project Principles

1. Build with strong Java and Spring fundamentals.
2. Prefer maintainable architecture over unnecessary complexity.
3. Use PostgreSQL and PostGIS for structured and geospatial data.
4. Maintain data provenance, accuracy, and licensing compliance.
5. Protect user information and secure application endpoints.
6. Build incrementally with testing and documentation.

## License

The SocietyScope source code is licensed under the Apache License 2.0.

See the `LICENSE` file for the complete licence text.

Geographic datasets obtained from OpenStreetMap remain subject to ODbL-1.0 and applicable attribution requirements.
