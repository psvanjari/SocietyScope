# ADR-001: Modular Monolith and PostGIS

- **Status:** Accepted
- **Date:** 2026-12-15
- **Decision owners:** SocietyScope project

## 1. Context

SocietyScope is a geospatial rental discovery and housing intelligence
platform targeting the Pune Metropolitan Region (PMR), Maharashtra, India.

The platform needs to support:

- Strong relational integrity across users, societies, properties,
  listings, and imported geographic data.
- Meter-accurate spatial distance and geographic relationship queries.
- Spatial indexing for efficient location-based discovery.
- Reliable data migrations and predictable database schemas.
- A maintainable architecture suitable for a solo developer and
  learning-first development.
- A clear separation between domain responsibilities as the platform grows.

The initial implementation prioritizes correctness, maintainability,
and a working end-to-end system over distributed infrastructure.

## 2. Decisions

### 2.1 Application Architecture: Modular Monolith

SocietyScope will use a modular monolith implemented with Java 21
and Spring Boot.

The initial logical modules are:

- `infrastructure`
- `user`
- `society`
- `property`
- `search`
- `geospatial`
- `moderation`
- `analytics`
- `dataimport`

Each module owns its domain logic and persistence responsibilities.

Module boundaries must be respected:

- A module must not directly access another module's repositories.
- Cross-module operations must use explicitly exposed service interfaces
  or application-level contracts.
- Domain entities and internal persistence details should not become
  unrestricted cross-module dependencies.
- Shared infrastructure must not become a place for unrelated domain logic.

The application will initially be deployed as one Spring Boot application.

### 2.2 Database: PostgreSQL and PostGIS

The primary database will be PostgreSQL 16 with PostGIS 3.4.

Spatial data will use the WGS84 coordinate reference system
(SRID 4326), with coordinates represented as
`(longitude, latitude)`.

Spatial indexes will use GiST where appropriate.

Persistence responsibilities are divided as follows:

- **Spring Data JPA / Hibernate:** Domain entities, relationships,
  ordinary CRUD operations, and relational persistence.
- **Spring JDBC / native SQL:** Specialized spatial queries,
  PostGIS functions, and analytics queries where direct SQL is more
  appropriate or efficient.
- **Flyway:** Version-controlled, deterministic database migrations.

Hibernate schema generation will use validation rather than automatic
schema mutation. Database structure will be managed through Flyway
migrations.

### 2.3 Frontend and API Architecture

The frontend will use:

- Next.js App Router
- React
- TypeScript with strict mode
- Tailwind CSS
- MapLibre GL JS

The frontend will communicate with Spring Boot through versioned
REST APIs using JSON and GeoJSON representations where appropriate.

The API will use an explicit CORS origin allowlist for approved frontend
origins. CORS is a browser-origin policy and is not a substitute for
authentication or authorization.

API contracts should be explicit, versioned, and independent of
internal persistence entity structures.

## 3. Alternatives Considered and Rejected

### 3.1 Microservices

**Rejected for the initial implementation.**

Microservices would introduce distributed communication, service
discovery, deployment coordination, distributed observability, and
additional operational complexity.

Those costs are not justified for the current project size or
solo-development context.

Module boundaries will be established now so that future extraction
remains possible if independently deployable services become necessary.

### 3.2 MongoDB

**Rejected as the primary database.**

SocietyScope has important relational requirements involving users,
societies, properties, ownership references, moderation, and data
provenance.

PostgreSQL provides relational constraints and transactional behavior,
while PostGIS provides mature spatial types, functions, and indexes.

### 3.3 MySQL

**Rejected as the initial spatial database platform.**

MySQL offers relational and spatial capabilities, but PostgreSQL with
PostGIS is selected for this project's spatial-query requirements,
geospatial ecosystem, and integration with the planned data model.

This decision is based on project fit, not a claim that MySQL has no
spatial indexing or ACID transaction support.

### 3.4 Hibernate `ddl-auto=update`

**Rejected.**

Automatic schema mutation is not an acceptable source of truth for
versioned production-style database structures.

It does not provide the explicit, reviewable migration history required
for controlled schema evolution, particularly when PostGIS-specific
types, indexes, constraints, and SQL functions are involved.

Flyway migrations will own schema changes. Hibernate will validate
entity mappings against the database schema.

## 4. Consequences

### 4.1 Positive Consequences

- One deployable application keeps initial development and operations
  manageable.
- Relational transactions can cover operations within the application.
- Module boundaries establish a foundation for future growth.
- PostgreSQL and PostGIS provide relational and spatial capabilities
  in one database platform.
- Flyway provides an auditable and repeatable schema migration history.
- Specialized spatial queries can use PostGIS directly without forcing
  every query through ORM abstractions.

### 4.2 Trade-offs

- Modules share one application deployment and runtime.
- A failure or resource issue in the application can affect multiple
  modules.
- Module boundaries require discipline because the Java compiler does
  not automatically enforce all architectural rules.
- Some complex spatial operations will require SQL knowledge and
  database-specific implementation.
- The team cannot scale individual modules independently at deployment
  time.

### 4.3 Deferred Decisions

The following are intentionally deferred:

- Redis caching.
- Background job infrastructure.
- Independent deployment of selected modules.
- Microservice extraction.
- Additional database or search infrastructure.

These decisions will be revisited only when profiling, operational
requirements, or demonstrated scale justify the additional complexity.
Potential evaluation is deferred to Phase 11 or later.

## 5. Revisit Triggers

Review this ADR if one or more of the following occur:

- Measured application performance cannot meet requirements after
  query and index optimization.
- A module needs independent deployment or scaling.
- Background processing becomes too resource-intensive for the
  main application.
- Operational requirements demand separate failure or security
  boundaries.
- The database workload demonstrates a concrete need for additional
  infrastructure.

Any change to these decisions should be documented in a new ADR or
a clearly recorded superseding decision.