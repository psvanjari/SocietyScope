# SocietyScope – Physical Database Schema Plan

**File:** `docs/database/physical-schema-plan.md`  
**Project:** SocietyScope – Geospatial Rental Discovery and Housing Society Intelligence Platform  
**Branch:** `feat/phase-2-database-design`  
**Database:** PostgreSQL 16 + PostGIS 3.4  
**Status:** Accepted – Physical Schema Plan  
**Scope:** Phase 2, Task 2.3 – Physical Schema Planning

---

## 1. Purpose and Scope

This document translates the accepted conceptual ER model and logical relational model into a PostgreSQL-oriented physical database specification.

It defines:

- PostgreSQL data types and naming standards.
- PostGIS geometry types, SRID, and spatial integrity rules.
- Physical columns and constraints for all 18 tables.
- Primary-key and foreign-key behaviour.
- Indexes for common relational, search, and geospatial queries.
- Audit-log immutability and database permissions.
- Flyway migration packaging for the next implementation task.

**This document is a design specification, not executable SQL.** No Flyway migration files should be created as part of Task 2.3.

### 1.1 Design principles

1. PostgreSQL is the system of record.
2. PostGIS owns spatial storage and spatial operations.
3. Flyway owns schema evolution.
4. Hibernate uses `ddl-auto: validate`; it must not modify the schema.
5. All primary keys use generated `BIGINT` identity values.
6. Foreign keys enforce relational integrity.
7. `VARCHAR + CHECK` is the default strategy for controlled vocabularies.
8. `TIMESTAMPTZ` is used for timestamps representing real-world instants.
9. Unknown data must not be represented as verified absence.
10. Imported records retain source and batch provenance.
11. Public search indexes should favour approved, non-archived records.
12. Audit history must be protected against ordinary application modification.

### 1.2 Tables covered

The physical design covers these 18 tables:

| No. | Table |
|---:|---|
| 1 | `data_sources` |
| 2 | `import_batches` |
| 3 | `metropolitan_regions` |
| 4 | `administrative_jurisdictions` |
| 5 | `localities` |
| 6 | `users` |
| 7 | `amenities` |
| 8 | `societies` |
| 9 | `society_source_references` |
| 10 | `nearby_places` |
| 11 | `properties` |
| 12 | `property_contacts` |
| 13 | `property_amenities` |
| 14 | `saved_societies` |
| 15 | `saved_properties` |
| 16 | `listing_reports` |
| 17 | `moderation_audit_logs` |
| 18 | `price_records` |

---

## 2. PostgreSQL Type Standards

### 2.1 Primary keys

Every table uses:

`BIGINT GENERATED ALWAYS AS IDENTITY`

Standard:

- Column name: `id`.
- Type: `BIGINT GENERATED ALWAYS AS IDENTITY`.
- Constraint: `PRIMARY KEY`.
- Identity generation is handled by PostgreSQL.
- Application code must not supply arbitrary primary-key values during ordinary inserts.

The `ALWAYS` identity mode is intentional: it prevents ordinary application inserts from overriding generated identifiers.

Junction tables also use a surrogate `id`. Their natural relationship pairs are protected by unique constraints.

### 2.2 Numeric and monetary types

| Domain value | PostgreSQL type | Rule |
|---|---|---|
| Monthly rent | `NUMERIC(12,2)` | Greater than zero when supplied |
| Sale price | `NUMERIC(12,2)` | Greater than zero when supplied |
| Observed price | `NUMERIC(12,2)` | Greater than zero |
| Carpet area | `NUMERIC(10,2)` | Greater than zero when known |
| Coordinate accuracy | `NUMERIC(10,2)` | Zero or greater |
| Latitude / longitude | Not separate numeric columns for spatial features | Store in PostGIS geometry |

Money must not use `REAL`, `DOUBLE PRECISION`, or floating-point Java types.

Java mapping recommendation:

- `NUMERIC(12,2)` → `BigDecimal`.
- `NUMERIC(10,2)` → `BigDecimal`.

Use `BigDecimal` for calculations involving rent, sale price, and area.

### 2.3 Timestamp types

Use `TIMESTAMPTZ` for all timestamps.

Examples:

- `created_at`
- `updated_at`
- `retrieval_date`
- `observed_at`
- `published_at`
- `email_verified_at`
- `anonymized_at`
- `reviewed_at`

Default for creation timestamps:

`DEFAULT NOW()`

Default for update timestamps:

- `created_at` is assigned by PostgreSQL on insertion.
- `updated_at` is assigned on insertion and maintained by application service logic or a dedicated database trigger.
- Do not assume `DEFAULT NOW()` automatically updates a row during `UPDATE`.

`TIMESTAMPTZ` represents an absolute instant. PostgreSQL stores the instant consistently and renders it using the connection/session time zone.

The application should use Java `Instant` for these fields.

### 2.4 String types and recommended lengths

The following are physical design limits, not arbitrary UI validation limits.

| Column purpose | Type |
|---|---|
| Short codes | `VARCHAR(50)` |
| Source code | `VARCHAR(50)` |
| External feature type | `VARCHAR(50)` |
| External ID | `VARCHAR(255)` |
| Batch identifier | `VARCHAR(100)` |
| Dataset version | `VARCHAR(100)` |
| Region name | `VARCHAR(150)` |
| Jurisdiction name | `VARCHAR(150)` |
| Locality name | `VARCHAR(150)` |
| Society name | `VARCHAR(200)` |
| Property title | `VARCHAR(200)` |
| Listing reference | `VARCHAR(100)` |
| User name | `VARCHAR(150)` |
| Normalized email | `VARCHAR(254)` |
| Phone number | `VARCHAR(20)` |
| Password hash | `VARCHAR(255)` |
| Amenity name | `VARCHAR(100)` |
| Amenity code | `VARCHAR(50)` |
| Currency code | `CHAR(3)` |
| Country code | `CHAR(2)` |
| Checksum | `VARCHAR(128)` |
| Moderation action | `VARCHAR(50)` |
| Status / category | `VARCHAR(30)` |
| Contact preference | `VARCHAR(20)` |

Long descriptions and moderation reasons use `TEXT`, with sensible application-level length limits.

### 2.5 Normalized email storage

Use one canonical email column:

`email_normalized VARCHAR(254)`

Rules:

1. Trim surrounding whitespace before persistence.
2. Normalize consistently in the application, at minimum using a locale-independent lowercase transformation.
3. Validate the email format before persistence.
4. Enforce uniqueness using a unique index.
5. Do not rely on frontend validation for uniqueness or correctness.
6. Do not store plaintext passwords. Store an adaptive password hash only.

Email normalization is an application responsibility supported by database uniqueness. It is not sufficient to create a unique index over unnormalized email strings.

### 2.6 Controlled vocabularies

Use `VARCHAR(N)` with named `CHECK` constraints for initial controlled vocabularies rather than PostgreSQL native ENUM types.

Reasons:

- Vocabulary changes can be deployed through ordinary migrations.
- The values remain visible in the relational schema.
- Java enums can map to strings.
- The design avoids tightly coupling application releases to PostgreSQL enum alteration behaviour.

Java must persist enum names consistently. Do not persist enum ordinals.

### 2.7 Boolean defaults

Use explicit defaults where the business meaning is clear:

- `is_sample_data BOOLEAN NOT NULL DEFAULT FALSE`
- Other boolean flags must be assigned a default only after their semantics are established.

A missing verification result must not be converted into `FALSE` if `FALSE` would imply that something was actually checked and found absent.

---

## 3. PostGIS Spatial Column Plan

### 3.1 Coordinate reference standard

All geographic features use:

**SRID 4326 – WGS 84**

Coordinate order:

- X = longitude.
- Y = latitude.

For example, a point near Pune must be represented as:

`POINT(longitude latitude)`

Never reverse the coordinate order.

### 3.2 Spatial column inventory

| Table | Column | PostGIS type | Nullable | Purpose |
|---|---|---|---|---|
| `metropolitan_regions` | `boundary` | `geometry(MultiPolygon,4326)` | Yes | Metropolitan boundary |
| `administrative_jurisdictions` | `boundary` | `geometry(MultiPolygon,4326)` | Yes | Administrative boundary |
| `localities` | `centroid` | `geometry(Point,4326)` | Yes | Approximate locality centre |
| `localities` | `boundary` | `geometry(MultiPolygon,4326)` | Yes | Locality boundary |
| `societies` | `location` | `geometry(Point,4326)` | Yes | Society map location |
| `societies` | `boundary` | `geometry(MultiPolygon,4326)` | Yes | Society boundary |
| `nearby_places` | `location` | `geometry(Point,4326)` | Yes | Place location |
| `nearby_places` | `boundary` | `geometry(MultiPolygon,4326)` | Yes | Place boundary, where applicable |
| `properties` | `location` | `geometry(Point,4326)` | Yes | Property map location |

Nullable spatial columns are intentional. A pending submission or incomplete reference record may not yet have a verified coordinate or boundary.

Publicly discoverable records must satisfy the applicable publication requirements. A record must not be published as a geographically searchable listing when its required location is missing.

### 3.3 Geometry versus geography

Use `geometry` for storage and geometry-based operations.

Use the geography representation for distance calculations that need meaningful earth-surface distances in metres.

Example conceptual query:

`ST_DWithin(location::geography, search_point::geography, radius_metres)`

This avoids interpreting EPSG:4326 coordinate differences as metres.

Do not use plain `ST_Distance(geometry_4326, geometry_4326)` as a distance in metres. It returns a result in the coordinate system's units, which are degrees for this SRID.

### 3.4 Spatial validity rules

For polygonal columns, apply named validity checks:

- `metropolitan_regions.boundary`: `ST_IsValid(boundary)` when non-null.
- `administrative_jurisdictions.boundary`: `ST_IsValid(boundary)` when non-null.
- `localities.boundary`: `ST_IsValid(boundary)` when non-null.
- `societies.boundary`: `ST_IsValid(boundary)` when non-null.
- `nearby_places.boundary`: `ST_IsValid(boundary)` when non-null.

Use the logical form:

`boundary IS NULL OR ST_IsValid(boundary)`

Recommended constraint names:

- `ck_metropolitan_regions_boundary_valid`
- `ck_administrative_jurisdictions_boundary_valid`
- `ck_localities_boundary_valid`
- `ck_societies_boundary_valid`
- `ck_nearby_places_boundary_valid`

Points use the declared `geometry(Point,4326)` type. Add coordinate-range checks only if the implementation exposes longitude and latitude as separate generated or application-validated values. Do not attempt to apply polygon validity semantics to points.

For polygon imports:

1. Validate the geometry before accepting it.
2. Check the source SRID.
3. Transform data to SRID 4326 when required.
4. Reject or quarantine invalid geometry.
5. Do not silently repair geometry without recording the transformation process.

### 3.5 GiST index strategy

Use ordinary spatial GiST indexes for geometry operations:

- `idx_metropolitan_regions_boundary_gist`
- `idx_administrative_jurisdictions_boundary_gist`
- `idx_localities_centroid_gist`
- `idx_localities_boundary_gist`
- `idx_societies_location_gist`
- `idx_societies_boundary_gist`
- `idx_nearby_places_location_gist`
- `idx_nearby_places_boundary_gist`
- `idx_properties_location_gist`

For distance and radius searches using geography casts, create functional GiST indexes:

- `idx_societies_location_geography_gist`
- `idx_nearby_places_location_geography_gist`
- `idx_properties_location_geography_gist`

The functional expression must match the query expression:

`USING GIST ((location::geography))`

Use a partial condition excluding null locations.

The query must use the same cast expression to make the functional index eligible for use.

Do not create duplicate spatial indexes without a query-plan or workload justification.

---

## 4. Physical Table-by-Table Column Specification

### 4.1 Conventions

- `PK` = primary key.
- `FK` = foreign key.
- `NN` = `NOT NULL`.
- `NULL` = nullable.
- `UQ` = unique constraint or unique index.
- `DEFAULT NOW()` = database-generated insertion timestamp.
- All FKs use `MATCH SIMPLE` unless explicitly stated otherwise.
- All FKs use the listed `ON DELETE` action.
- All tables have `id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY`.
- All tables use `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()` unless otherwise specified.
- Tables with mutable data also have `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`.

`MATCH SIMPLE` is PostgreSQL's default composite-FK behaviour: if any referencing column is null, the composite FK check is not required. For cross-region jurisdiction integrity, both columns must be non-null whenever a jurisdiction is assigned.

### 4.2 Dependency order

The planned table creation order is:

1. `data_sources`
2. `import_batches`
3. `metropolitan_regions`
4. `administrative_jurisdictions`
5. `localities`
6. `users`
7. `amenities`
8. `societies`
9. `society_source_references`
10. `nearby_places`
11. `properties`
12. `property_contacts`
13. `property_amenities`
14. `saved_societies`
15. `saved_properties`
16. `listing_reports`
17. `moderation_audit_logs`
18. `price_records`

This order ensures that referenced tables exist before their dependent tables are created.

### 4.3 `data_sources`

Purpose: identifies the provenance of geographic, property, and price data.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `source_code` | `VARCHAR(50)` | NN | UQ |
| `source_name` | `VARCHAR(150)` | NN | |
| `source_type` | `VARCHAR(40)` | NN | Controlled vocabulary |
| `source_url` | `TEXT` | NULL | |
| `licence_name` | `VARCHAR(100)` | NULL | |
| `attribution_text` | `TEXT` | NULL | |
| `is_active` | `BOOLEAN` | NN, default `TRUE` | |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

`ck_data_sources_source_type` allowed values:

- `OPENSTREETMAP`
- `OFFICIAL_GOVERNMENT_DATA`
- `AUTHORIZED_PROVIDER`
- `USER_SUBMISSION`
- `ADMIN_ENTRY`

The source code identifies a source consistently. Do not use a display name as the source's unique identifier.

### 4.4 `import_batches`

Purpose: tracks a particular import or ingestion batch.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `data_source_id` | `BIGINT` | NN | FK → `data_sources.id`, RESTRICT |
| `batch_identifier` | `VARCHAR(100)` | NN | Unique within source |
| `retrieval_date` | `TIMESTAMPTZ` | NN | |
| `dataset_version` | `VARCHAR(100)` | NULL | |
| `checksum` | `VARCHAR(128)` | NULL | |
| `import_status` | `VARCHAR(30)` | NN | Controlled vocabulary |
| `record_count` | `BIGINT` | NN, default `0` | Non-negative |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

Unique rules:

- `UNIQUE (data_source_id, batch_identifier)`
- `UNIQUE (id, data_source_id)` *(supports `MATCH SIMPLE` composite foreign keys from imported child tables)*

`ck_import_batches_status`:

- `PENDING`
- `RUNNING`
- `COMPLETED`
- `FAILED`
- `PARTIALLY_COMPLETED`

`ck_import_batches_record_count`:

`record_count >= 0`

The batch identifier is a SocietyScope-controlled identifier. It is not assumed to be supplied by an external provider.

### 4.5 `metropolitan_regions`

Purpose: represents a metropolitan planning or geographic region.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `region_code` | `VARCHAR(50)` | NN | UQ |
| `region_name` | `VARCHAR(150)` | NN | |
| `state_name` | `VARCHAR(100)` | NN | |
| `country_code` | `CHAR(2)` | NN | ISO 3166-1 alpha-2 |
| `country_name` | `VARCHAR(100)` | NN | |
| `boundary` | `geometry(MultiPolygon,4326)` | NULL | Valid polygon when present |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

Constraint:

`ck_metropolitan_regions_boundary_valid`

Rule: boundary is null or `ST_IsValid(boundary)`.

### 4.6 `administrative_jurisdictions`

Purpose: represents the administrative or planning authority associated with a locality.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `metropolitan_region_id` | `BIGINT` | NN | FK → `metropolitan_regions.id`, RESTRICT |
| `jurisdiction_code` | `VARCHAR(50)` | NN | Unique within region |
| `jurisdiction_name` | `VARCHAR(150)` | NN | |
| `jurisdiction_type` | `VARCHAR(40)` | NN | Controlled vocabulary |
| `boundary` | `geometry(MultiPolygon,4326)` | NULL | Valid polygon when present |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

Unique rules:

- `UNIQUE (metropolitan_region_id, jurisdiction_code)`
- `UNIQUE (id, metropolitan_region_id)` *(supports `MATCH SIMPLE` composite foreign key from `localities`)*

`ck_administrative_jurisdictions_type`:

- `MUNICIPAL_CORPORATION`
- `MUNICIPAL_COUNCIL`
- `PLANNING_AUTHORITY`
- `GRAM_PANCHAYAT`
- `OTHER`

Constraint:

`ck_administrative_jurisdictions_boundary_valid`

Rule: boundary is null or `ST_IsValid(boundary)`.

### 4.7 `localities`

Purpose: represents a named locality within a metropolitan region.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `metropolitan_region_id` | `BIGINT` | NN | FK → `metropolitan_regions.id`, RESTRICT |
| `administrative_jurisdiction_id` | `BIGINT` | NULL | Optional jurisdiction FK |
| `locality_code` | `VARCHAR(50)` | NN | Unique within region |
| `locality_name` | `VARCHAR(150)` | NN | |
| `centroid` | `geometry(Point,4326)` | NULL | Approximate centre |
| `boundary` | `geometry(MultiPolygon,4326)` | NULL | Valid polygon when present |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

Unique rule:

`UNIQUE (metropolitan_region_id, locality_code)`

Composite FK:

`(administrative_jurisdiction_id, metropolitan_region_id)` references `administrative_jurisdictions(id, metropolitan_region_id)` using `MATCH SIMPLE`, `ON DELETE RESTRICT`.

The referenced pair must have a corresponding unique constraint.

Because `administrative_jurisdiction_id` is nullable, a locality can exist while its jurisdiction is unknown or not yet verified. When it is populated, the composite FK ensures the jurisdiction belongs to the same metropolitan region.

Constraints:

- `ck_localities_boundary_valid`: boundary is null or valid.
- Any coordinate-range validation is applied consistently at ingestion/application boundaries.

### 4.8 `users`

Purpose: stores registered user accounts.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `full_name` | `VARCHAR(150)` | NULL | May be cleared during anonymization |
| `email_normalized` | `VARCHAR(254)` | NN | Unique |
| `password_hash` | `VARCHAR(255)` | NULL | Null for anonymized/disabled credentials |
| `phone_number` | `VARCHAR(20)` | NULL | PII |
| `role` | `VARCHAR(20)` | NN, default `'USER'` | Controlled vocabulary |
| `account_status` | `VARCHAR(20)` | NN, default `'ACTIVE'` | Controlled vocabulary |
| `email_verified_at` | `TIMESTAMPTZ` | NULL | |
| `anonymized_at` | `TIMESTAMPTZ` | NULL | |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

`ck_users_role`:

- `USER`
- `MODERATOR`
- `ADMIN`

`ck_users_account_status`:

- `ACTIVE`
- `DEACTIVATED`
- `SUSPENDED`
- `ANONYMIZED`

`ck_users_anonymized_consistency`:

- If `account_status = 'ANONYMIZED'`, `anonymized_at` must be non-null.
- If `account_status = 'ANONYMIZED'`, authentication credentials must be unusable.
- An anonymized account must not retain unnecessary personal data.

Unique index:

`uq_users_email_normalized`

The anonymization workflow must also handle the email identifier consistently. If the email is erased, replace it with a unique non-identifying value or adopt a carefully designed nullable-email policy and corresponding partial unique index. Do not leave a real personal email in an anonymized account.

### 4.9 `amenities`

Purpose: central catalogue of available property amenities.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `amenity_code` | `VARCHAR(50)` | NN | UQ |
| `amenity_name` | `VARCHAR(100)` | NN | |
| `category` | `VARCHAR(50)` | NN | |
| `description` | `TEXT` | NULL | |
| `is_active` | `BOOLEAN` | NN, default `TRUE` | |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

Amenity values are maintained in one catalogue. A property does not store an uncontrolled comma-separated list of amenities.

### 4.10 `societies`

Purpose: represents a housing society or residential complex.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `locality_id` | `BIGINT` | NN | FK → `localities.id`, RESTRICT |
| `society_name` | `VARCHAR(200)` | NN | |
| `location` | `geometry(Point,4326)` | NULL | |
| `boundary` | `geometry(MultiPolygon,4326)` | NULL | |
| `coordinate_accuracy_m` | `NUMERIC(10,2)` | NULL | Non-negative |
| `verification_status` | `VARCHAR(30)` | NN, default `'PENDING'` | Controlled vocabulary |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

Unique rule:

`UNIQUE (id, locality_id)` *(supports `MATCH SIMPLE` composite foreign key from `properties`)*

`ck_societies_coordinate_accuracy`:

`coordinate_accuracy_m IS NULL OR coordinate_accuracy_m >= 0`

`ck_societies_verification_status`:

- `PENDING`
- `VERIFIED`
- `REJECTED`
- `UNVERIFIED`

`ck_societies_boundary_valid`:

Boundary is null or `ST_IsValid(boundary)`.

Do not assume every society has a verified point or boundary.

### 4.11 `society_source_references`

Purpose: records external source identities associated with a society.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `society_id` | `BIGINT` | NN | FK → `societies.id`, RESTRICT |
| `data_source_id` | `BIGINT` | NN | FK → `data_sources.id`, RESTRICT |
| `import_batch_id` | `BIGINT` | NULL | FK → `import_batches.id`, RESTRICT |
| `external_feature_type` | `VARCHAR(50)` | NN | |
| `external_id` | `VARCHAR(255)` | NN | |
| `observed_at` | `TIMESTAMPTZ` | NN | |
| `reference_status` | `VARCHAR(30)` | NN | Controlled vocabulary |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

Unique rule:

`UNIQUE (data_source_id, external_feature_type, external_id)`

The source identity is unique even if the source reference is associated with a society later. Reassignments must preserve an auditable history rather than silently replacing provenance.

`ck_society_source_references_status`:

- `ACTIVE`
- `SUPERSEDED`
- `REVOKED`

The `import_batch_id`, when populated, must belong to the same `data_source_id`. Enforce this using a composite FK to a unique key on `import_batches(id, data_source_id)` or an equivalent validated database constraint. Both columns are non-null together when a batch is supplied.

### 4.12 `nearby_places`

Purpose: stores geographic features near societies and properties.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `locality_id` | `BIGINT` | NULL | FK → `localities.id`, SET NULL |
| `data_source_id` | `BIGINT` | NN | FK → `data_sources.id`, RESTRICT |
| `import_batch_id` | `BIGINT` | NULL | FK → `import_batches.id`, RESTRICT |
| `external_feature_type` | `VARCHAR(50)` | NULL | |
| `external_id` | `VARCHAR(255)` | NULL | |
| `place_name` | `VARCHAR(200)` | NN | |
| `place_category` | `VARCHAR(50)` | NN | |
| `location` | `geometry(Point,4326)` | NULL | |
| `boundary` | `geometry(MultiPolygon,4326)` | NULL | |
| `verification_status` | `VARCHAR(30)` | NN, default `'PENDING'` | |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

`ck_nearby_places_boundary_valid`:

Boundary is null or `ST_IsValid(boundary)`.

`ck_nearby_places_external_identity`:

External identity fields must either both be populated or both be null.

External identifiers are unique per source and feature type only when present. This is implemented using a partial unique index.

`ck_nearby_places_verification_status`:

- `PENDING`
- `VERIFIED`
- `REJECTED`
- `UNVERIFIED`

When `import_batch_id` is supplied, enforce `(import_batch_id, data_source_id) REFERENCES import_batches(id, data_source_id)` using `MATCH SIMPLE`, `ON DELETE RESTRICT`.

### 4.13 `properties`

Purpose: stores property listings submitted by users, administrators, or authorized providers.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `locality_id` | `BIGINT` | NN | FK → `localities.id`, RESTRICT |
| `society_id` | `BIGINT` | NULL | FK → `societies.id`, RESTRICT |
| `data_source_id` | `BIGINT` | NN | FK → `data_sources.id`, RESTRICT |
| `import_batch_id` | `BIGINT` | NULL | FK → `import_batches.id`, RESTRICT |
| `submitted_by_user_id` | `BIGINT` | NULL | FK → `users.id`, RESTRICT |
| `reviewed_by_user_id` | `BIGINT` | NULL | FK → `users.id`, RESTRICT |
| `property_title` | `VARCHAR(200)` | NN | |
| `listing_reference` | `VARCHAR(100)` | NULL | |
| `property_type` | `VARCHAR(30)` | NN | Controlled vocabulary |
| `room_configuration` | `VARCHAR(30)` | NN | Controlled vocabulary |
| `bhk` | `SMALLINT` | NULL | Positive for BHK |
| `carpet_area_status` | `VARCHAR(20)` | NN | Controlled vocabulary |
| `carpet_area_sqft` | `NUMERIC(10,2)` | NULL | Positive when known |
| `monthly_rent_inr` | `NUMERIC(12,2)` | NULL | Positive when supplied |
| `furnishing_status` | `VARCHAR(30)` | NULL | Controlled vocabulary |
| `tenant_preference` | `VARCHAR(30)` | NULL | Controlled vocabulary |
| `description` | `TEXT` | NULL | |
| `location` | `geometry(Point,4326)` | NULL | |
| `coordinate_accuracy_m` | `NUMERIC(10,2)` | NULL | Non-negative |
| `listing_status` | `VARCHAR(30)` | NN, default `'PENDING_REVIEW'` | Controlled vocabulary |
| `is_sample_data` | `BOOLEAN` | NN, default `FALSE` | |
| `published_at` | `TIMESTAMPTZ` | NULL | |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

`ck_properties_room_configuration`:

- `BHK`
- `RK`
- `STUDIO`
- `SHARED_ROOM`
- `PG`
- `OTHER`

`ck_properties_bhk_consistency`:

- `room_configuration = 'BHK'` requires `bhk > 0`.
- Any non-BHK room configuration requires `bhk IS NULL`.

`ck_properties_carpet_area_consistency`:

- `carpet_area_status = 'KNOWN'` requires `carpet_area_sqft > 0`.
- `carpet_area_status = 'UNKNOWN'` requires `carpet_area_sqft IS NULL`.

`ck_properties_carpet_area_status`:

- `KNOWN`
- `UNKNOWN`

`ck_properties_rent_positive`:

`monthly_rent_inr IS NULL OR monthly_rent_inr > 0`

`ck_properties_coordinate_accuracy`:

`coordinate_accuracy_m IS NULL OR coordinate_accuracy_m >= 0`

`ck_properties_listing_status`:

- `PENDING_REVIEW`
- `APPROVED`
- `REJECTED`
- `ARCHIVED`

`ck_properties_furnishing_status`:

- `FURNISHED`
- `SEMI_FURNISHED`
- `UNFURNISHED`
- `UNKNOWN`

`ck_properties_tenant_preference`:

- `FAMILY`
- `BACHELOR`
- `ANY`
- `OTHER`

`ck_properties_property_type`:

- `APARTMENT`
- `INDEPENDENT_HOUSE`
- `VILLA`
- `PENTHOUSE`
- `OTHER`

Composite FKs (`MATCH SIMPLE`, `ON DELETE RESTRICT`):

- `(society_id, locality_id)` references `societies(id, locality_id)` — allows `society_id IS NULL` for independent homes, and guarantees any assigned society belongs to the same locality.
- `(import_batch_id, data_source_id)` references `import_batches(id, data_source_id)` — allows `import_batch_id IS NULL` for manual submissions, and guarantees any assigned batch belongs to `data_source_id`.

`ck_properties_approved_requirements` (Publication invariant):

`listing_status <> 'APPROVED' OR (monthly_rent_inr IS NOT NULL AND location IS NOT NULL)`

An `APPROVED` public listing must have both a valid rent and a usable location. A `PENDING_REVIEW` draft may omit them until completed/verified.

The `data_source_id` is mandatory. The submitter is optional because an imported or administrator-entered record may not have a registered submitting user.

### 4.14 `property_contacts`

Purpose: stores private contact information associated with a property.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `property_id` | `BIGINT` | NN | FK → `properties.id`, CASCADE; unique |
| `contact_name` | `VARCHAR(150)` | NN | PII |
| `phone_number` | `VARCHAR(20)` | NULL | PII |
| `email` | `VARCHAR(254)` | NULL | PII |
| `preferred_contact_method` | `VARCHAR(20)` | NN | Controlled vocabulary |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

Unique rule:

`UNIQUE (property_id)`

`ck_property_contacts_preferred_method`:

- `PHONE`
- `EMAIL`
- `EITHER`

Contact details must not be returned in public property search responses. Authorization must be enforced in the service layer and API.

### 4.15 `property_amenities`

Purpose: resolves the many-to-many relationship between properties and amenities.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `property_id` | `BIGINT` | NN | FK → `properties.id`, CASCADE |
| `amenity_id` | `BIGINT` | NN | FK → `amenities.id`, RESTRICT |
| `verification_status` | `VARCHAR(30)` | NN, default `'PENDING'` | Controlled vocabulary |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

Unique rule:

`UNIQUE (property_id, amenity_id)`

`ck_property_amenities_verification_status`:

- `PENDING`
- `VERIFIED`
- `REJECTED`
- `UNVERIFIED`

A property with no rows in this table does not automatically mean it has no amenities. It can mean amenities have not been collected or verified.

### 4.16 `saved_societies`

Purpose: stores a user's saved society bookmarks.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `user_id` | `BIGINT` | NN | FK → `users.id`, CASCADE |
| `society_id` | `BIGINT` | NN | FK → `societies.id`, CASCADE |
| `note` | `VARCHAR(500)` | NULL | |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

Unique rule:

`UNIQUE (user_id, society_id)`

### 4.17 `saved_properties`

Purpose: stores a user's saved property bookmarks.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `user_id` | `BIGINT` | NN | FK → `users.id`, CASCADE |
| `property_id` | `BIGINT` | NN | FK → `properties.id`, CASCADE |
| `note` | `VARCHAR(500)` | NULL | |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

Unique rule:

`UNIQUE (user_id, property_id)`

### 4.18 `listing_reports`

Purpose: records authenticated user reports about property listings.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `property_id` | `BIGINT` | NN | FK → `properties.id`, RESTRICT |
| `reporter_user_id` | `BIGINT` | NN | FK → `users.id`, RESTRICT |
| `report_reason` | `VARCHAR(50)` | NN | Controlled vocabulary |
| `description` | `TEXT` | NULL | |
| `report_status` | `VARCHAR(30)` | NN, default `'OPEN'` | Controlled vocabulary |
| `reviewed_by_user_id` | `BIGINT` | NULL | FK → `users.id`, RESTRICT |
| `reviewed_at` | `TIMESTAMPTZ` | NULL | |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |
| `updated_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

`reporter_user_id` is mandatory. Anonymous reporting is not part of the initial MVP.

`ck_listing_reports_status`:

- `OPEN`
- `UNDER_REVIEW`
- `RESOLVED`
- `REJECTED`
- `CLOSED`

`ck_listing_reports_reason`:

- `INCORRECT_INFORMATION`
- `DUPLICATE_LISTING`
- `FAKE_LISTING`
- `UNAVAILABLE_PROPERTY`
- `INAPPROPRIATE_CONTENT`
- `OTHER`

### 4.19 `moderation_audit_logs`

Purpose: preserves an immutable record of moderation and administrative actions.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `actor_user_id` | `BIGINT` | NN | FK → `users.id`, RESTRICT |
| `property_id` | `BIGINT` | NULL | FK → `properties.id`, RESTRICT |
| `listing_report_id` | `BIGINT` | NULL | FK → `listing_reports.id`, RESTRICT |
| `society_id` | `BIGINT` | NULL | FK → `societies.id`, RESTRICT |
| `nearby_place_id` | `BIGINT` | NULL | FK → `nearby_places.id`, RESTRICT |
| `action` | `VARCHAR(50)` | NN | |
| `reason` | `TEXT` | NULL | |
| `old_status` | `VARCHAR(30)` | NULL | |
| `new_status` | `VARCHAR(30)` | NULL | |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

The design uses explicit nullable foreign keys instead of a polymorphic `target_type` / `target_id` pair.

`ck_moderation_audit_logs_exactly_one_target`:

Exactly one of the following must be non-null:

- `property_id`
- `listing_report_id`
- `society_id`
- `nearby_place_id`

The actor is mandatory. Target rows cannot be physically deleted while referenced by audit history.

The audit record must not store unnecessary personal information or plaintext credentials.

### 4.20 `price_records`

Purpose: stores observed rental and sale price data for locality-level and society-level analytics.

| Column | Type | Nullability / default | Key / rule |
|---|---|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY` | NN | PK |
| `locality_id` | `BIGINT` | NN | FK → `localities.id`, RESTRICT |
| `society_id` | `BIGINT` | NULL | FK → `societies.id`, RESTRICT |
| `data_source_id` | `BIGINT` | NN | FK → `data_sources.id`, RESTRICT |
| `import_batch_id` | `BIGINT` | NULL | FK → `import_batches.id`, RESTRICT |
| `transaction_type` | `VARCHAR(20)` | NN | `RENT` or `SALE` |
| `price_inr` | `NUMERIC(12,2)` | NN | Positive |
| `area_status` | `VARCHAR(20)` | NN | `KNOWN` or `UNKNOWN` |
| `area_sqft` | `NUMERIC(10,2)` | NULL | Positive when known |
| `room_configuration` | `VARCHAR(30)` | NULL | Controlled vocabulary |
| `bhk` | `SMALLINT` | NULL | Positive for BHK |
| `observed_at` | `TIMESTAMPTZ` | NN | Actual market observation time |
| `verification_status` | `VARCHAR(30)` | NN, default `'PENDING'` | |
| `is_sample_data` | `BOOLEAN` | NN, default `FALSE` | |
| `created_at` | `TIMESTAMPTZ` | NN, default `NOW()` | |

`ck_price_records_transaction_type`:

- `RENT`
- `SALE`

`ck_price_records_price_positive`:

`price_inr > 0`

`ck_price_records_area_consistency`:

- `area_status = 'KNOWN'` requires `area_sqft > 0`.
- `area_status = 'UNKNOWN'` requires `area_sqft IS NULL`.

`ck_price_records_bhk_consistency`:

- `room_configuration = 'BHK'` requires `bhk > 0`.
- A non-BHK configuration requires `bhk IS NULL`.
- If room configuration is unknown, both room configuration and `bhk` may be null.

`ck_price_records_verification_status`:

- `PENDING`
- `VERIFIED`
- `REJECTED`
- `UNVERIFIED`

The semantics of `price_inr` depend on `transaction_type`:

- `RENT`: monthly rent in INR.
- `SALE`: total sale price in INR.

`observed_at` is the time the underlying price was observed, not the time SocietyScope inserted the row. `created_at` is the insertion time.

Never fabricate `observed_at`. If the observation date is unknown, the record must not be inserted as a valid analytics observation. It should be held in an appropriate staging or quarantine process until its observation time can be established.

If `import_batch_id` is populated, enforce `(import_batch_id, data_source_id) REFERENCES import_batches(id, data_source_id)` using `MATCH SIMPLE`, `ON DELETE RESTRICT`.

---

## 5. Foreign-Key and Deletion Policy

### 5.1 General policy

Use `ON DELETE RESTRICT` for relationships where deletion would destroy provenance, moderation history, or meaningful domain records.

Use `ON DELETE CASCADE` only for dependent records that have no independent lifecycle.

### 5.2 Deletion matrix

| Parent | Child | ON DELETE | Reason |
|---|---|---|---|
| `data_sources` | `import_batches` | RESTRICT | Preserve source provenance |
| `data_sources` | `society_source_references` | RESTRICT | Preserve external identity |
| `data_sources` | `nearby_places` | RESTRICT | Preserve source history |
| `data_sources` | `properties` | RESTRICT | Preserve listing provenance |
| `data_sources` | `price_records` | RESTRICT | Preserve price provenance |
| `metropolitan_regions` | `administrative_jurisdictions` | RESTRICT | Preserve geography |
| `metropolitan_regions` | `localities` | RESTRICT | Preserve geography |
| `administrative_jurisdictions` | `localities` | RESTRICT | Preserve jurisdiction history |
| `localities` | `societies` | RESTRICT | Preserve locality relationships |
| `localities` | `properties` | RESTRICT | Preserve listing geography |
| `localities` | `nearby_places` | SET NULL | Preserve place independently of locality deletion |
| `localities` | `price_records` | RESTRICT | Preserve analytics |
| `societies` | `society_source_references` | RESTRICT | Preserve source history |
| `societies` | `properties` | RESTRICT | Preserve property relationships |
| `societies` | `price_records` | RESTRICT | Preserve analytics |
| `users` | `saved_societies` | CASCADE | Dependent bookmark |
| `users` | `saved_properties` | CASCADE | Dependent bookmark |
| `users` | `properties` submitter/reviewer | RESTRICT | Preserve accountability |
| `users` | `listing_reports` | RESTRICT | Preserve report history |
| `users` | `moderation_audit_logs` actor | RESTRICT | Preserve audit history |
| `properties` | `property_contacts` | CASCADE | Private dependent detail |
| `properties` | `property_amenities` | CASCADE | Dependent association |
| `properties` | `saved_properties` | CASCADE | Dependent bookmark |
| `properties` | `listing_reports` | RESTRICT | Preserve report history |
| `properties` | `moderation_audit_logs` | RESTRICT | Preserve audit history |
| `amenities` | `property_amenities` | RESTRICT | Preserve catalogue integrity |
| `listing_reports` | `moderation_audit_logs` | RESTRICT | Preserve audit history |
| `nearby_places` | `moderation_audit_logs` | RESTRICT | Preserve audit history |
| `import_batches` | imported records | RESTRICT | Preserve ingestion lineage |

The preferred operational approach is archival, deactivation, or anonymization rather than hard deletion of important business records.

### 5.3 Composite foreign keys and MATCH SIMPLE

For locality jurisdiction consistency:

`localities(administrative_jurisdiction_id, metropolitan_region_id)` references the matching jurisdiction and region pair.

Use `MATCH SIMPLE`.

When `administrative_jurisdiction_id` is null, the optional relationship is absent. When it is non-null, both the jurisdiction ID and metropolitan region ID must match a referenced row.

For property–society locality consistency:

`properties(society_id, locality_id)` references `societies(id, locality_id)` using `MATCH SIMPLE`, `ON DELETE RESTRICT`. When `society_id` is null, independent properties are allowed; when non-null, both `society_id` and `locality_id` must match an existing society row.

For provenance consistency, imported child records (`society_source_references`, `nearby_places`, `properties`, `price_records`) use `MATCH SIMPLE` composite foreign keys `(import_batch_id, data_source_id)` referencing `import_batches(id, data_source_id)` with `ON DELETE RESTRICT`.

---

## 6. Complete Index Design Catalog

### 6.1 Index conventions

Naming:

- `uq_...` = unique index.
- `idx_...` = non-unique B-Tree index.
- `idx_..._gist` = spatial GiST index.
- `idx_..._geography_gist` = functional geography GiST index.

Primary keys and ordinary unique constraints create their own indexes. Those automatically created indexes are not repeated in the non-PK catalog below.

PostgreSQL does not automatically create indexes on the referencing side of every foreign key. Add the necessary B-Tree indexes explicitly.

### 6.2 Unique indexes

| Index | Table / columns | Query or integrity purpose |
|---|---|---|
| `uq_data_sources_source_code` | `data_sources(source_code)` | Resolve source by stable code |
| `uq_import_batches_source_identifier` | `import_batches(data_source_id, batch_identifier)` | Prevent duplicate batch identifiers per source |
| `uq_metropolitan_regions_region_code` | `metropolitan_regions(region_code)` | Resolve metropolitan region |
| `uq_administrative_jurisdictions_region_code` | `administrative_jurisdictions(metropolitan_region_id, jurisdiction_code)` | Unique jurisdiction code within region |
| `uq_localities_region_code` | `localities(metropolitan_region_id, locality_code)` | Unique locality code within region |
| `uq_users_email_normalized` | `users(email_normalized)` | Unique normalized account email |
| `uq_amenities_amenity_code` | `amenities(amenity_code)` | Resolve amenity by code |
| `uq_society_source_identity` | `society_source_references(data_source_id, external_feature_type, external_id)` | Prevent duplicate source identities |
| `uq_nearby_places_external_identity` | `nearby_places(data_source_id, external_feature_type, external_id)` where external identity is populated | Prevent duplicate imported place identity |
| `uq_property_contacts_property` | `property_contacts(property_id)` | Enforce one contact record per property |
| `uq_property_amenities_pair` | `property_amenities(property_id, amenity_id)` | Prevent duplicate amenity assignment |
| `uq_saved_societies_user_society` | `saved_societies(user_id, society_id)` | Prevent duplicate saved society |
| `uq_saved_properties_user_property` | `saved_properties(user_id, property_id)` | Prevent duplicate saved property |

Partial unique index predicate for nearby places:

`external_feature_type IS NOT NULL AND external_id IS NOT NULL`

The external identity check constraint ensures both values are either present together or absent together.

### 6.3 Foreign-key B-Tree indexes

| Index | Table / columns | Query pattern |
|---|---|---|
| `idx_import_batches_data_source_id` | `import_batches(data_source_id)` | List batches for a source |
| `idx_administrative_jurisdictions_region_id` | `administrative_jurisdictions(metropolitan_region_id)` | List authorities in a region |
| `idx_localities_region_id` | `localities(metropolitan_region_id)` | List localities by region |
| `idx_localities_jurisdiction_region` | `localities(administrative_jurisdiction_id, metropolitan_region_id)` | Find localities assigned to a jurisdiction |
| `idx_societies_locality_id` | `societies(locality_id)` | List societies in a locality |
| `idx_society_source_references_society_id` | `society_source_references(society_id)` | Retrieve a society's source references |
| `idx_society_source_references_batch_id` | `society_source_references(import_batch_id)` | Inspect batch-derived society references |
| `idx_nearby_places_locality_id` | `nearby_places(locality_id)` | List nearby places in a locality |
| `idx_nearby_places_data_source_id` | `nearby_places(data_source_id)` | Filter places by source |
| `idx_nearby_places_import_batch_id` | `nearby_places(import_batch_id)` | Inspect imported places by batch |
| `idx_properties_locality_id` | `properties(locality_id)` | Filter properties by locality |
| `idx_properties_society_id` | `properties(society_id)` | List properties in a society |
| `idx_properties_data_source_id` | `properties(data_source_id)` | Filter listings by provenance |
| `idx_properties_import_batch_id` | `properties(import_batch_id)` | Retrieve batch-imported properties |
| `idx_properties_submitted_by_user_id` | `properties(submitted_by_user_id)` | Retrieve user submissions |
| `idx_properties_reviewed_by_user_id` | `properties(reviewed_by_user_id)` | Retrieve moderator-reviewed listings |
| `idx_property_amenities_amenity_id` | `property_amenities(amenity_id)` | Find properties with a selected amenity |
| `idx_saved_societies_society_id` | `saved_societies(society_id)` | Find users who saved a society |
| `idx_saved_properties_property_id` | `saved_properties(property_id)` | Find users who saved a property |
| `idx_listing_reports_property_id` | `listing_reports(property_id)` | Retrieve reports for a listing |
| `idx_listing_reports_reporter_user_id` | `listing_reports(reporter_user_id)` | Retrieve a user's reports |
| `idx_listing_reports_reviewed_by_user_id` | `listing_reports(reviewed_by_user_id)` | Retrieve reports reviewed by a moderator |
| `idx_moderation_audit_logs_actor_user_id` | `moderation_audit_logs(actor_user_id)` | Retrieve actions performed by a user |
| `idx_moderation_audit_logs_property_id` | `moderation_audit_logs(property_id)` where non-null | Property audit history |
| `idx_moderation_audit_logs_listing_report_id` | `moderation_audit_logs(listing_report_id)` where non-null | Report audit history |
| `idx_moderation_audit_logs_society_id` | `moderation_audit_logs(society_id)` where non-null | Society audit history |
| `idx_moderation_audit_logs_nearby_place_id` | `moderation_audit_logs(nearby_place_id)` where non-null | Nearby-place audit history |
| `idx_price_records_locality_id` | `price_records(locality_id)` | Locality-level price analytics |
| `idx_price_records_society_id` | `price_records(society_id)` where non-null | Society-level price analytics |
| `idx_price_records_data_source_id` | `price_records(data_source_id)` | Price provenance filtering |
| `idx_price_records_import_batch_id` | `price_records(import_batch_id)` | Batch-level price provenance |

*(Note: `property_contacts(property_id)`, `saved_societies(user_id)`, `saved_properties(user_id)`, and `property_amenities(property_id)` do not need separate non-unique B-Tree indexes because their `UNIQUE` constraints in Section 6.2 already maintain B-Tree indexes with those exact leftmost columns.)*

### 6.4 Partial search indexes

Public listing queries should not scan pending, rejected, or archived records unnecessarily.

Recommended property search indexes:

| Index | Definition concept | Accelerates |
|---|---|---|
| `idx_properties_public_locality_rent` | B-Tree on `(locality_id, monthly_rent_inr)` where `listing_status = 'APPROVED'` | Approved property search by locality and rent range |
| `idx_properties_public_society` | B-Tree on `(society_id)` where `listing_status = 'APPROVED' AND society_id IS NOT NULL` | Approved listings in a society |
| `idx_properties_pending_review` | B-Tree on `(created_at)` where `listing_status = 'PENDING_REVIEW'` | Moderator review queue |
| `idx_properties_public_bhk` | B-Tree on `(locality_id, bhk)` where `listing_status = 'APPROVED' AND bhk IS NOT NULL` | Approved BHK filtering |

Recommended price analytics indexes:

| Index | Definition concept | Accelerates |
|---|---|---|
| `idx_price_records_locality_observed` | B-Tree on `(locality_id, observed_at DESC)` | Time-series locality analysis |
| `idx_price_records_society_observed` | B-Tree on `(society_id, observed_at DESC)` where `society_id IS NOT NULL` | Society-level price history |
| `idx_price_records_verified_rent` | B-Tree on `(locality_id, observed_at DESC, price_inr)` where `transaction_type = 'RENT' AND verification_status = 'VERIFIED' AND is_sample_data = FALSE` | Verified rental analytics |
| `idx_price_records_verified_sale` | B-Tree on `(locality_id, observed_at DESC, price_inr)` where `transaction_type = 'SALE' AND verification_status = 'VERIFIED' AND is_sample_data = FALSE` | Verified sale-price analytics |

Do not include sample data in real-market analytics unless the query explicitly requests it.

### 6.5 Spatial GiST indexes

| Index | Table / expression | Query pattern |
|---|---|---|
| `idx_metropolitan_regions_boundary_gist` | `metropolitan_regions(boundary)` | Region containment/intersection |
| `idx_administrative_jurisdictions_boundary_gist` | `administrative_jurisdictions(boundary)` | Jurisdiction containment/intersection |
| `idx_localities_centroid_gist` | `localities(centroid)` | Locality-centre spatial filtering |
| `idx_localities_boundary_gist` | `localities(boundary)` | Locality polygon intersection |
| `idx_societies_location_gist` | `societies(location)` | Point-based map viewport queries |
| `idx_societies_boundary_gist` | `societies(boundary)` | Society polygon intersection |
| `idx_nearby_places_location_gist` | `nearby_places(location)` | Nearby-place map queries |
| `idx_nearby_places_boundary_gist` | `nearby_places(boundary)` | Nearby-place polygon intersection |
| `idx_properties_location_gist` | `properties(location)` | Property viewport and intersection queries |

### 6.6 Functional geography GiST indexes

| Index | Expression | Query pattern |
|---|---|---|
| `idx_societies_location_geography_gist` | `societies((location::geography))` | Society radius search in metres |
| `idx_nearby_places_location_geography_gist` | `nearby_places((location::geography))` | Nearby facilities within a radius |
| `idx_properties_location_geography_gist` | `properties((location::geography))` | Nearby property discovery in metres |

Use partial indexes with `WHERE location IS NOT NULL`.

The query expression must match the indexed expression. For example, a query using `location::geography` should use the corresponding functional geography index.

### 6.7 Index design discipline

Indexes have costs:

- Additional disk space.
- Slower inserts and updates.
- Additional maintenance and vacuum work.
- More complex query planning.

The catalogue is the initial design, not a guarantee that every index will remain necessary forever.

After implementation, verify important queries with:

`EXPLAIN (ANALYZE, BUFFERS)`

Do not claim an index is being used without examining the query plan.

---

## 7. Audit Immutability and Permission Plan

### 7.1 Security objective

`moderation_audit_logs` records who performed a moderation or administrative action and what changed.

The application must not allow ordinary users or moderators to rewrite historical audit events.

### 7.2 Option A – Database trigger protection

Create a database trigger that rejects:

- `UPDATE` on `moderation_audit_logs`.
- `DELETE` on `moderation_audit_logs`.

The trigger raises an exception when either operation is attempted.

Advantages:

- Protection remains active even if an application code path accidentally issues an update or delete.
- The rule is enforced inside PostgreSQL.
- It provides a second line of defence beyond service-layer restrictions.

Limitations:

- A sufficiently privileged database owner or superuser can alter or disable the trigger.
- Trigger functions and trigger definitions must be maintained through migrations.
- The trigger does not prevent privileged users from bypassing the application role model.

### 7.3 Option B – Database role privilege separation

Use separate database roles:

| Role | Responsibility |
|---|---|
| `societyscope_owner` | Owns schema and objects; used only for migrations |
| `societyscope_app` | Runtime application access |
| `societyscope_readonly` | Restricted reporting/read-only access |

The runtime application role must not receive:

- `UPDATE` on `moderation_audit_logs`.
- `DELETE` on `moderation_audit_logs`.
- Ownership of the audit table.
- Permission to alter or drop the audit table or its trigger.

The migration owner role should not be used by the running application.

Advantages:

- Strong separation between schema ownership and runtime application access.
- Prevents ordinary application SQL from modifying or deleting audit records.
- Supports least-privilege database access.

Limitations:

- Incorrect grants can weaken the separation.
- A migration owner or database administrator can still change audit history.
- Role management adds deployment and operational complexity.

### 7.4 Recommended approach – Defence in depth

Use both:

1. Runtime role separation.
2. A database trigger rejecting audit `UPDATE` and `DELETE`.

This is stronger than relying on either application code or a trigger alone.

The application inserts audit records through a controlled service. The runtime role receives only the required `INSERT` and `SELECT` privileges on the audit table.

The migration owner remains separate.

### 7.5 Audit event transaction behaviour

Audit insertion should occur in the same transaction as the moderation state change whenever both operations represent one atomic business action.

For example:

1. Moderator approves a property.
2. Property status changes to `APPROVED`.
3. An audit event records the actor and transition.
4. Both operations commit together.

If audit insertion fails, the moderation change should fail rather than silently losing its audit record.

Do not use a separate asynchronous audit write for critical moderation actions unless the system introduces a durable outbox or equivalent mechanism.

---

## 8. Flyway Migration Packaging Plan

### 8.1 Migration directory

Task 2.4 will create versioned SQL files under:

`backend/src/main/resources/db/migration/`

Flyway versioned migration naming:

`V<version>__<description>.sql`

Use double underscores between the version and description.

### 8.2 Proposed migration split

| Migration | File | Responsibility |
|---|---|---|
| V1 | `V1__enable_postgis_and_geo_reference.sql` | Enable PostGIS and establish spatial prerequisites |
| V2 | `V2__create_core_domain_tables.sql` | Create all 18 tables, primary keys, foreign keys, checks, and required unique constraints |
| V3 | `V3__create_indexes_and_audit_guards.sql` | Create non-PK indexes, spatial/functional GiST indexes, audit trigger, and runtime privilege grants where environment policy permits |
| V4 | `V4__seed_pmr_reference_data.sql` | Insert approved Pune Metropolitan Region and initial reference geography data |

### 8.3 V1 – PostGIS and spatial prerequisites

Responsibilities:

- Enable the PostGIS extension.
- Confirm PostGIS is available.
- Establish any required database-level spatial prerequisites.

Expected extension:

`CREATE EXTENSION IF NOT EXISTS postgis;`

The extension must be enabled in the target database before creating geometry columns.

The application must not be responsible for enabling extensions at runtime.

### 8.4 V2 – Core domain tables

Responsibilities:

- Create tables in dependency order.
- Define identity primary keys.
- Define exact physical column types.
- Define `NOT NULL` and default rules.
- Define named `CHECK` constraints.
- Define foreign keys and deletion policies.
- Define composite FK integrity.
- Define required unique constraints.

Do not mix large reference-data imports into this migration.

Keep the table creation migration readable and grouped by domain.

### 8.5 V3 – Indexes and audit guards

Responsibilities:

- Create explicit foreign-key B-Tree indexes.
- Create partial unique indexes.
- Create partial search indexes.
- Create ordinary spatial GiST indexes.
- Create functional geography GiST indexes.
- Create audit immutability trigger and function (`BEFORE UPDATE OR DELETE ON moderation_audit_logs`).
- Defer environment-specific database role creation (`societyscope_owner` / `societyscope_app`) and least-privilege `REVOKE`/`GRANT` statements to deployment/Phase 12 provisioning rather than hardcoding roles or credentials inside Flyway SQL (local Docker dev runs migrations and app under `societyscope_user`).

### 8.6 V4 – PMR reference data

Responsibilities:

- Insert the metropolitan-region record.
- Insert verified administrative jurisdiction records.
- Insert locality records for the initial pilot scope:
    - Baner
    - Wakad
    - Hinjawadi
    - Kharadi
- Associate localities with jurisdictions only when the assignment is verified.
- Preserve source attribution and licensing information.
- Avoid fabricated boundaries, centroids, coordinates, or jurisdiction assignments.

Reference data should be deterministic and safe to re-run through Flyway's migration history.

Use stable natural codes for reference records rather than assuming identity values will always be identical between environments.

### 8.7 Flyway execution rules

1. Flyway is the only schema migration authority.
2. Hibernate must use `ddl-auto: validate`.
3. Do not edit a migration that has already been applied in a shared environment.
4. Add a new versioned migration to change an existing schema.
5. Test migrations against a clean database.
6. Test the upgrade path against a database containing previous migration versions.
7. Verify PostGIS extension availability before spatial table creation.
8. Keep seed data separate from table creation.
9. Never commit credentials or environment-specific secrets.
10. Capture migration results and database verification evidence.

---

## 9. Data Integrity and Publication Invariants

The following invariants must be enforced through database constraints where possible and application services where a constraint alone cannot express the complete business rule.

| Invariant | Enforcement |
|---|---|
| A locality belongs to one metropolitan region | Mandatory FK |
| A locality's assigned jurisdiction belongs to the same region | Composite FK |
| A property has one mandatory locality | FK + `NOT NULL` |
| A property may exist without a society association | Nullable FK |
| A property has a mandatory data source | FK + `NOT NULL` |
| A batch belongs to one source | FK + unique composite key |
| Imported child data cannot use a batch from another source | Composite FK |
| A property has a valid BHK value only for BHK configuration | Named `CHECK` |
| Known carpet area must be positive | Named `CHECK` |
| Unknown carpet area must not contain a fabricated numeric value | Named `CHECK` |
| A monthly rent, when supplied, must be positive | Named `CHECK` |
| A published listing must have a valid location | Publication validation |
| A published listing must be approved | Service and query policy |
| A price observation has a real observation timestamp | `NOT NULL` + ingestion validation |
| A price record has positive price | Named `CHECK` |
| A report has an authenticated reporter | FK + `NOT NULL` |
| A moderation audit event has exactly one target | Exclusive-target `CHECK` |
| Audit history cannot be updated or deleted by the runtime role | Trigger + permissions |
| Invalid polygon geometry cannot be stored | Named `ST_IsValid` checks |

---

## 10. Security and Privacy Considerations

### 10.1 User accounts

- Store password hashes, never plaintext passwords.
- Normalize email before persistence.
- Enforce uniqueness in PostgreSQL.
- Apply authorization in Spring Security and service-layer rules.
- Preserve historical foreign-key integrity when accounts are deactivated or anonymized.

### 10.2 Property contacts

- Keep contact information separate from public property attributes.
- Do not expose contact fields in ordinary property search responses.
- Apply explicit authorization to contact retrieval.
- Avoid unnecessary duplication of owner or tenant personal information.

### 10.3 Anonymization

Anonymization must be a controlled business operation.

It should:

- Disable authentication.
- Remove or irreversibly anonymize personal identifiers.
- Preserve the internal user identifier needed by historical records.
- Preserve audit history.
- Avoid leaving personal information in moderation reasons or free-text fields.

### 10.4 Audit records

- Record the actor and action.
- Record the affected target.
- Record relevant status transitions.
- Avoid plaintext secrets and unnecessary PII.
- Deny runtime update/delete privileges.
- Protect audit history using a database trigger.

---

## 11. Physical Design Verification Plan

Before Task 2.4 is considered complete, verify:

### 11.1 PostgreSQL

- PostgreSQL 16 is running.
- PostGIS 3.4 is installed.
- `PostGIS_Version()` returns a valid version.
- Database and schema permissions are correct.

### 11.2 Relational integrity

- All 18 tables exist.
- Every primary key uses the agreed identity type.
- All mandatory FKs are present.
- Composite FKs reject cross-region or cross-source references.
- All named checks reject invalid values.
- All required deletion policies behave as intended.

### 11.3 Spatial integrity

- Geometry columns use SRID 4326.
- Point columns reject incompatible geometry types.
- Polygon columns reject invalid geometry.
- Null geometry is permitted for incomplete records.
- Geography distance queries return metres.
- GiST indexes are present and query plans are inspected.

### 11.4 Search and analytics

- Approved property search uses the intended partial indexes where appropriate.
- Pending moderation queues are efficient.
- Locality-level price history can be retrieved by observation time.
- Sample data is excluded from real-market analytics by default.
- Spatial radius queries use geography-aware distance logic.

### 11.5 Audit security

- Runtime application role cannot update audit records.
- Runtime application role cannot delete audit records.
- Trigger blocks direct audit updates/deletes.
- Audit insertion and moderation state changes are transactionally consistent.

### 11.6 Flyway

- Clean database migration succeeds.
- Existing database migration succeeds.
- Migration history is recorded.
- Hibernate validation succeeds after migrations.
- No Hibernate schema generation or automatic schema updates occur.

---

## 12. Design Decisions Requiring Final Review

Before writing Task 2.4 SQL, confirm the following against the accepted logical model:

1. The exact `property_type`, furnishing, tenant-preference, report-reason, and verification-status vocabularies.
2. The exact source-to-import-batch composite FK implementation.
3. Whether all initial PMR locality jurisdiction assignments have authoritative evidence.
4. Whether the selected PMR boundary and locality datasets permit the intended use and redistribution.
5. The precise database role and privilege provisioning method for each deployment environment.
6. Whether any proposed index is redundant after reviewing actual query patterns.
7. Whether the initial property publication rules require additional mandatory fields.

Do not silently resolve a disagreement between the ER model, logical model, and physical plan. Update the relevant design documents together.

---

## 13. Task Boundary

**Task 2.3 – Physical Schema Plan**

Deliverable:

`docs/database/physical-schema-plan.md`

Expected outcome:

- All 18 tables have a physical column specification.
- PostgreSQL types and defaults are documented.
- Spatial storage and indexing strategy is documented.
- Foreign-key and deletion rules are documented.
- Index design is documented with query purposes.
- Audit protection is designed.
- Flyway migration boundaries are planned.

