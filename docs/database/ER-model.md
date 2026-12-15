# SocietyScope – Conceptual Entity Relationship (ER) Model

**Project:** SocietyScope – Geospatial Rental Discovery and Housing Society Intelligence Platform  
**Phase:** Phase 2 – Database Engineering  
**Task:** 2.1 – Requirements Analysis, Entity Identification & ER Modeling  
**Status:** Accepted – Conceptual Model  
**Region:** Pune Metropolitan Region (PMR), Maharashtra, India  
**Coordinate Reference System:** WGS84 (SRID 4326)

---

# 1. Modeling Scope

## 1.1 Purpose

This document defines the conceptual data model for SocietyScope.

It identifies the core business entities, their responsibilities, attributes, candidate keys, relationships, cardinalities, and data-governance rules.

The model represents:

- Metropolitan regions and administrative geography.
- Housing societies and nearby geographic places.
- Data-source provenance and import history.
- Registered users and saved lists.
- Rental properties and private contact information.
- Listing reports and moderation history.
- Historical and verified price observations.

This document establishes the conceptual model and preliminary key strategy. Exact PostgreSQL data types, physical indexes, SQL constraints, and Flyway migrations are deferred to subsequent tasks.

## 1.2 Modeling Boundaries

SocietyScope uses four principal domain clusters:

1. **Provenance and Geography:** Geographic reference information, data sources, import history, societies, and nearby places.
2. **Identity and Bookmarks:** User accounts and saved societies or properties.
3. **Rental Listings and Moderation:** Property listings, private contact information, reports, and moderation history.
4. **Price Analytics:** Historical rent and sale observations.

Geographic reference information is logically distinguishable from independently submitted rental information.

OpenStreetMap-derived geographic data and independent rental listings must remain distinguishable for provenance and licensing analysis. This separation does not, by itself, settle every ODbL obligation arising from combined databases.

## 1.3 Modeling Levels

| Model | Responsibility | Phase |
|---|---|---|
| Conceptual | Entities, business meaning, relationships, cardinalities | Task 2.1 |
| Logical | Primary keys, foreign keys, associative entities, normalization, domain constraints | Task 2.2 |
| Physical | PostgreSQL/PostGIS types, indexes, constraints, SQL migrations | Tasks 2.3–2.4 |

No physical table definitions or SQL migrations are specified by this document.

## 1.4 Initial Geographic Scope

The initial application scope includes:

- Baner
- Wakad
- Hinjawadi
- Kharadi

These are localities within the broader Pune Metropolitan Region scope.

A locality, administrative jurisdiction, and metropolitan region are distinct geographic concepts. The model must not assume that all localities belong to the same municipal corporation.

---

# 2. Design Principles

## 2.1 Domain Separation

The model separates:

- Geographic reference data.
- Rental listing data.
- User identity data.
- Private contact information.
- Moderation and audit information.
- Historical price observations.

This reduces accidental coupling and makes future changes easier.

## 2.2 Data Provenance

Every externally sourced or submitted record should have an identifiable origin.

The `data_sources` entity describes the origin or provider.

The `import_batches` entity describes an individual retrieval or import operation.

A source and an import batch are not interchangeable.

For example:

- Data source: OpenStreetMap.
- Import batch: A particular OpenStreetMap extract retrieval.

## 2.3 Surrogate Primary Keys

Core domain entities use internal surrogate identifiers rather than external provider identifiers as their permanent identity.

The proposed internal key strategy is `BIGINT` identity-based keys.

Reasons:

- Internal identifiers remain stable when external identifiers change.
- Manual records do not require external IDs.
- Different providers may have overlapping identifier spaces.
- Internal relationships remain independent of external provider formats.
- Sequential integer keys are compact for relational joins and B-tree indexes.

The final physical key strategy will be confirmed during logical and physical modeling.

UUIDs or public slugs may be considered for externally exposed identifiers without replacing internal relational identity.

## 2.4 Natural and Candidate Keys

Natural identifiers and provider identifiers are preserved as alternate or candidate keys where their uniqueness rules are well-defined.

Examples:

- Normalized user email.
- Metropolitan region code.
- Administrative jurisdiction code within its regional scope.
- Locality code within its metropolitan region.
- Data source code.
- Provider feature identity.

An OpenStreetMap numeric ID alone is not a globally sufficient identity. The source and feature type must also be considered.

## 2.5 UNKNOWN, NONE, and NULL

These states have different meanings.

| State | Meaning | Example |
|---|---|---|
| UNKNOWN | Information has not been collected or verified | Carpet area not known |
| NONE | Information was explicitly verified as absent | Verified absence of parking |
| NULL | Optional relationship or value has no assigned value | Property has no identified society |

A nullable attribute does not automatically distinguish all these states.

Where the difference is important, the logical model must introduce an explicit information-status attribute or a suitable domain representation.

For example, carpet area may require:

- A nullable numeric value.
- A status such as `UNKNOWN` or `KNOWN`.

A verified absence of an amenity must not be inferred from a missing amenity entry.

## 2.6 Geographic Data

Geographic entities may have:

- A representative point.
- An optional boundary.
- A coordinate-accuracy classification.

A representative point is not necessarily the geometric centroid of an official boundary.

A missing boundary does not mean the entity does not exist.

The application must distinguish verified coordinates from approximate or unknown coordinates.

Coordinates use WGS84, SRID 4326. Coordinate tuples are expressed as longitude followed by latitude.

## 2.7 Privacy and Moderation

- Private contact information is separated from public listing information.
- Public property queries should not require access to private contact data.
- Sensitive information must be protected through application authorization and appropriate database access controls.
- Listings begin in `PENDING_REVIEW` unless a documented trusted-source workflow establishes another status.
- Moderation history must remain auditable.
- Account deactivation or anonymization is preferred over deleting historically referenced users.
- Only authenticated users can submit listing reports in the MVP.

---

# 3. Primary Key Strategy

## 3.1 Internal Primary Keys

The proposed primary-key strategy is an internal surrogate `BIGINT` identifier for core entities.

Examples:

- `societies.id`
- `properties.id`
- `users.id`
- `localities.id`
- `price_records.id`

The exact physical generation mechanism will be decided during schema implementation.

## 3.2 Why OSM IDs Are Not Society Primary Keys

OpenStreetMap features have different feature types:

- NODE
- WAY
- RELATION

The same numeric identifier may occur in different feature-type namespaces.

An external feature identity therefore requires at least:

`(data_source_id, external_feature_type, external_id)`

A feature may also be replaced or re-represented during editing.

For example, a society initially represented by an OSM node may later be represented by a way or relation.

A society's internal identity must remain stable even if its external representation changes.

Manual society creation and administrator-entered records must also be supported without requiring an OSM identifier.

## 3.3 External Identity and Provenance

The `society_source_references` entity stores external references separately from the internal society identity.

Candidate uniqueness:

`(data_source_id, external_feature_type, external_id)`

The `nearby_places` entity also retains source-specific external identity.

Candidate uniqueness:

`(data_source_id, external_feature_type, external_id)`

These uniqueness rules apply to records with an actual external identifier. Records without external identifiers require separate duplicate-prevention rules appropriate to their creation workflow.

## 3.4 User Identity

Users have an internal identifier.

Email is a candidate unique key subject to normalization and account-verification rules.

The password hash is authentication data, not a natural key.

Unauthenticated visitors are not represented as persistent user accounts merely because they browse the platform.

---

# 4. Entity Catalog

## 4.1 Cluster 1 – Provenance and Geography

### 4.1.1 DATA_SOURCES

**Purpose:** Identifies the origin of imported, submitted, or administratively entered information.

**Primary key:** `id`

**Candidate unique key:** `source_code`

**Key attributes:**

- `source_name`
- `source_code`
- `source_type`
- `licence`
- `source_url`
- `attribution_text`
- `description`
- `is_active`

**Nullable or optional information:**

- `source_url` may be unknown or unavailable.
- `licence` must be documented or explicitly marked as requiring review before the source is used.
- Attribution information may require further legal or licensing review.

**Standardized source types:**

- `OPENSTREETMAP`
- `OFFICIAL_GOVERNMENT_DATA`
- `AUTHORIZED_PROVIDER`
- `USER_SUBMISSION`
- `ADMIN_ENTRY`

**Relationships:**

- One data source can have many import batches.
- One data source can provide many society source references.
- One data source can provide many nearby places.
- One data source can originate many properties.
- One data source can originate many price records.

### 4.1.2 IMPORT_BATCHES

**Purpose:** Records individual dataset retrieval or import operations for reproducibility and provenance.

**Primary key:** `id`

**Candidate unique key:** `(data_source_id, batch_identifier)`

**Key attributes:**

- `data_source_id`
- `batch_identifier`
- `retrieval_date`
- `dataset_version`
- `checksum`
- `import_status`
- `record_count`
- `started_at`
- `completed_at`

**Nullable attributes:**

- `dataset_version` may be unknown when the provider does not publish a version.
- `checksum` may be NULL if no checksum is available.
- `completed_at` may be NULL while an import is running.
- `record_count` may be unknown before processing finishes.

**Relationships:**

- One data source can have many import batches.
- An import batch may be associated with many imported source references or geographic records.
- A user-submitted record does not require an import batch.

The exact batch references on individual records are defined in the logical model.

### 4.1.3 METROPOLITAN_REGIONS

**Purpose:** Represents broad metropolitan planning or geographic regions.

**Primary key:** `id`

**Candidate unique key:** `region_code`

**Key attributes:**

- `region_name`
- `region_code`
- `state_name`
- `country_name`
- `description`
- `boundary`
- `centroid`

**Nullable attributes:**

- `boundary` may be NULL when an authoritative boundary is unavailable.
- `centroid` may be NULL until a representative point is verified.

**Relationships:**

- One metropolitan region has many administrative jurisdictions.
- One metropolitan region includes many localities.

### 4.1.4 ADMINISTRATIVE_JURISDICTIONS

**Purpose:** Represents government or planning authorities responsible for administering geographic areas.

**Primary key:** `id`

**Candidate unique key:** `(metropolitan_region_id, jurisdiction_code)`

**Key attributes:**

- `metropolitan_region_id`
- `jurisdiction_name`
- `jurisdiction_code`
- `jurisdiction_type`
- `official_website`
- `boundary`
- `centroid`

**Nullable attributes:**

- `official_website` may be unknown.
- `boundary` may be unavailable or not yet verified.
- `centroid` may be unknown.

**Standardized jurisdiction types:**

- `MUNICIPAL_CORPORATION`
- `MUNICIPAL_COUNCIL`
- `PLANNING_AUTHORITY`
- `GRAM_PANCHAYAT`
- `OTHER`

`PLANNING_AUTHORITY` is included because metropolitan planning authorities may be relevant independently of municipal corporations.

**Relationships:**

- One metropolitan region has many administrative jurisdictions.
- One administrative jurisdiction may be assigned as the primary jurisdiction for many localities in the MVP.

### 4.1.5 LOCALITIES

**Purpose:** Represents commonly recognized geographic areas used for property discovery and location-based filtering.

**Primary key:** `id`

**Candidate unique key:** `(metropolitan_region_id, locality_code)`

**Key attributes:**

- `metropolitan_region_id`
- `administrative_jurisdiction_id`
- `locality_name`
- `locality_code`
- `boundary`
- `centroid`
- `description`

**Nullable attributes:**

- `boundary` may be NULL if an authoritative or sufficiently reliable boundary is unavailable.
- `centroid` may be NULL until a representative location is established.
- `administrative_jurisdiction_id` may be NULL until the primary jurisdiction is identified and verified.

**Relationships:**

- One metropolitan region includes many localities.
- One primary administrative jurisdiction may be assigned to many localities.
- One locality contains many societies.
- One locality contains many properties.
- One locality may be associated with many nearby places.
- One locality has many price records.

**Geographic decision:**

The MVP supports one primary administrative jurisdiction per locality when known. This is a simplification, not a claim that real-world localities can never cross jurisdictional boundaries.

The locality's representative point and boundary are independent pieces of information.

### 4.1.6 SOCIETIES

**Purpose:** Represents housing societies and residential communities.

**Primary key:** `id`

**Candidate natural or unique keys:**

- A verified internal society code, if introduced.
- No universal external provider key is assumed to identify the real-world society permanently.

**Key attributes:**

- `locality_id`
- `society_name`
- `location`
- `boundary`
- `coordinate_accuracy`
- `verification_status`
- `description`

**Nullable attributes:**

- `boundary` may be NULL when no reliable polygon is available.
- `location` may be NULL if the society has not yet been geographically located.
- `coordinate_accuracy` may be UNKNOWN.
- `description` may be NULL.

**Relationships:**

- One locality contains many societies.
- One society may have many source references.
- One society may be associated with many properties.
- One society may have many price records.
- One society may be saved by many users through `saved_societies`.

A society is internally identified independently of its OSM feature identity.

### 4.1.7 SOCIETY_SOURCE_REFERENCES

**Purpose:** Maintains one or more external source references for an internally identified society.

**Primary key:** `id`

**Candidate unique key:**

`(data_source_id, external_feature_type, external_id)`

**Key attributes:**

- `society_id`
- `data_source_id`
- `external_feature_type`
- `external_id`
- `import_batch_id`
- `observed_at`
- `reference_status`

**Nullable attributes:**

- `import_batch_id` may be NULL for references entered manually or obtained outside a batch import.
- `external_id` is mandatory for an actual external source reference.
- `observed_at` may be unknown if the source does not provide observation metadata.

**Relationships:**

- One society can have many source references.
- One data source can provide many society source references.
- One import batch can contribute many references.

**Deletion policy:** A society with source-reference history must not be physically deleted through a cascading operation. The relationship uses `RESTRICT` so provenance history is preserved.

### 4.1.8 NEARBY_PLACES

**Purpose:** Represents geographic points or areas useful for nearby discovery.

Examples:

- Hospitals
- Schools
- Colleges
- Metro stations
- Bus stops
- Parks
- Shopping centres
- Restaurants
- Other relevant geographic features

**Primary key:** `id`

**Candidate unique key for externally identified features:**

`(data_source_id, external_feature_type, external_id)`

**Key attributes:**

- `data_source_id`
- `locality_id`
- `place_name`
- `category`
- `location`
- `boundary`
- `external_feature_type`
- `external_id`
- `verification_status`

**Nullable attributes:**

- `locality_id` is optional because a nearby place can be outside locality boundaries or near multiple localities.
- `boundary` may be NULL for point-based places.
- `external_feature_type` and `external_id` may be NULL for independently entered places.
- `location` must be available for a record to participate in spatial searches; otherwise the record remains incomplete and must not be published as a usable geographic result.

**Relationships:**

- One data source can provide many nearby places.
- One locality can be associated with many nearby places.
- A nearby place may have no assigned locality.

The optional locality association must not prevent a hospital or metro station near a locality boundary from appearing in spatial searches.

---

## 4.2 Cluster 2 – Identity and Bookmarks

### 4.2.1 USERS

**Purpose:** Represents registered SocietyScope accounts.

**Primary key:** `id`

**Candidate unique key:** Normalized `email`

**Key attributes:**

- `email`
- `password_hash`
- `display_name`
- `role`
- `account_status`
- `email_verified_at`
- `created_at`
- `updated_at`

**Nullable attributes:**

- `display_name` may be optional depending on registration requirements.
- `email_verified_at` may be NULL until verification succeeds.

**Roles:**

- `USER`
- `MODERATOR`
- `ADMIN`

`VISITOR` is not a registered account role. Unauthenticated visitors are not automatically stored as users.

**Account states:**

- `ACTIVE`
- `DEACTIVATED`
- `SUSPENDED`
- `ANONYMIZED`

`ANONYMIZED` represents an account whose identifying personal information has been removed or replaced under the documented retention policy while its historical relationships are retained.

**Relationships:**

- One user can save many societies.
- One user can save many properties.
- One user may submit many properties.
- One user may review many properties.
- One user can submit many listing reports.
- One user can perform many moderation actions.

### 4.2.2 SAVED_SOCIETIES

**Purpose:** Resolves the many-to-many relationship between users and societies.

**Primary key:** `id`

**Candidate unique key:** `(user_id, society_id)`

**Key attributes:**

- `user_id`
- `society_id`
- `created_at`
- `note`

**Nullable attributes:**

- `note` is optional.

**Relationships:**

- One user can have many saved society records.
- One society can be saved by many users.

The associative entity prevents duplicate bookmarks and supports additional bookmark metadata.

### 4.2.3 SAVED_PROPERTIES

**Purpose:** Resolves the many-to-many relationship between users and properties.

**Primary key:** `id`

**Candidate unique key:** `(user_id, property_id)`

**Key attributes:**

- `user_id`
- `property_id`
- `created_at`
- `note`

**Nullable attributes:**

- `note` is optional.

**Relationships:**

- One user can have many saved property records.
- One property can be saved by many users.

---

## 4.3 Cluster 3 – Rental Listings and Private Contact Information

### 4.3.1 PROPERTIES

**Purpose:** Represents rental property listings, including independent houses, apartments, and properties associated with housing societies.

**Primary key:** `id`

**Candidate unique key:**

- An internal listing reference or public identifier, if introduced.
- External source identity where applicable, using source-specific identifiers.

**Key attributes:**

- `locality_id`
- `society_id`
- `data_source_id`
- `import_batch_id`
- `submitted_by_user_id`
- `reviewed_by_user_id`
- `property_name_or_reference`
- `location`
- `coordinate_accuracy`
- `property_type`
- `room_configuration`
- `bhk`
- `monthly_rent_inr`
- `carpet_area_sqft`
- `carpet_area_status`
- `furnishing`
- `tenant_preference`
- `status`
- `is_sample_data`
- `created_at`
- `updated_at`

**Nullable attributes and relationships:**

- `society_id` is optional because an independent apartment or house may not belong to a named society.
- `import_batch_id` is optional for records created without an import operation.
- `submitted_by_user_id` may be NULL for an externally sourced or administrator-entered listing.
- `reviewed_by_user_id` is NULL until a moderator reviews the listing.
- `carpet_area_sqft` is NULL when the area is unknown.
- `location` may be absent for an incomplete draft, but a listing must have a usable location before public discovery.
- `coordinate_accuracy` may be UNKNOWN.
- Optional property attributes must not be fabricated when the source does not provide them.

**Room-configuration decision:**

The model distinguishes a BHK configuration from other accommodation types.

Examples include:

- `BHK`
- `RK`
- `STUDIO`
- `SHARED_ROOM`
- `PG`
- `OTHER`

The `bhk` number is meaningful only when the configuration is `BHK`. For configurations such as `RK` and `STUDIO`, `bhk` is NULL rather than zero.

**Domain statuses:**

- `PENDING_REVIEW`
- `APPROVED`
- `REJECTED`
- `ARCHIVED`

**Important decisions:**

- `locality_id` is mandatory.
- `society_id` is optional.
- `data_source_id` is mandatory.
- `import_batch_id` is optional.
- `submitted_by_user_id` is optional for non-user-originated records.
- `reviewed_by_user_id` is optional until review.
- Sample listings must be distinguishable from real-world listings.

A listing's source and its submitting user represent different concepts.

### 4.3.2 PROPERTY_CONTACTS

**Purpose:** Stores private contact information associated with a property listing.

**Primary key:** `property_id`, which also identifies the associated property.

**Candidate unique key:** `property_id`

**Key attributes:**

- `property_id`
- `contact_name`
- `contact_phone`
- `contact_email`

**Nullable attributes:**

- `contact_name` may be unknown.
- `contact_phone` may be unavailable.
- `contact_email` may be unavailable.

The contact record must not be assumed to have every contact method populated.

**Relationships:**

- A property may have zero or one private contact record.
- Each property contact record belongs to exactly one property.

This is an optional one-to-one relationship.

**Security decision:**

Public property queries should not need to load this entity.

Application authorization, service-layer access control, auditability, and appropriate database permissions must protect the contact data. Separate tables reduce accidental exposure but do not independently guarantee confidentiality.

### 4.3.3 LISTING_REPORTS

**Purpose:** Records user-submitted reports about inaccurate, suspicious, or inappropriate listings.

**Primary key:** `id`

**Candidate unique key:** No global natural key is assumed. Duplicate-report prevention and rate limits will be defined in the logical/security design.

**Key attributes:**

- `property_id`
- `reporter_user_id`
- `reason_category`
- `description`
- `report_status`
- `created_at`
- `resolved_at`

**Nullable attributes:**

- `description` may be optional if a structured report category is sufficient.
- `resolved_at` is NULL until resolution.

**Relationships:**

- One property can receive many reports.
- One registered user can submit many reports.

**MVP decision:**

Only authenticated users can submit reports. `reporter_user_id` is mandatory and must reference an existing registered user.

Anonymous reporting is deferred until rate limiting, abuse prevention, privacy handling, and retention requirements are designed.

### 4.3.4 MODERATION_AUDIT_LOGS

**Purpose:** Preserves a historical record of moderation actions.

**Primary key:** `id`

**Candidate unique key:** No natural key is assumed.

**Key attributes:**

- `actor_user_id`
- `target_type`
- `target_id`
- `previous_status`
- `new_status`
- `reason`
- `created_at`

**Nullable attributes:**

- `previous_status` may be NULL when a new record is first created and has no previous state.
- `reason` may be optional for automated or system-defined transitions if policy permits.

**Relationships:**

- One user can perform many moderation actions.
- A moderation log refers to one target using a polymorphic target reference in this conceptual model.

**Polymorphic-reference limitation:**

`target_type` and `target_id` may refer to different entity types.

A conventional single foreign key cannot enforce referential integrity against multiple target tables conditionally.

This is a deliberate conceptual design trade-off. The logical model evaluates a target-specific foreign-key design instead.

Audit records must be append-only from the application's perspective. Corrections should be represented through additional records rather than silently rewriting historical decisions.

---

## 4.4 Cluster 4 – Price Analytics

### 4.4.1 PRICE_RECORDS

**Purpose:** Stores historical, verified rent or sale observations independently of active rental listings.

**Primary key:** `id`

**Candidate unique key:** No universal natural key is assumed. Duplicate detection will consider source identity and observation metadata.

**Key attributes:**

- `locality_id`
- `society_id`
- `data_source_id`
- `import_batch_id`
- `record_type`
- `room_configuration`
- `bhk`
- `price_inr`
- `area_sqft`
- `area_status`
- `observed_at`
- `created_at`
- `verification_status`
- `is_sample_data`

**Nullable attributes:**

- `society_id` is optional for standalone properties or observations not associated with a named society.
- `import_batch_id` is optional when the observation did not originate from a batch import.
- `area_sqft` may be NULL when the area is unknown.
- `bhk` is NULL for configurations that do not use a BHK count.
- `area_status` records whether the area is known or unknown.

**Record types:**

- `RENT`
- `SALE`

**Timestamp semantics:**

- `observed_at` is mandatory and represents when the rent or sale price was observed or recorded by the source.
- `created_at` represents when SocietyScope stored the observation.
- These timestamps are not interchangeable.
- An observation without a reliable observation date must not be assigned a fabricated date. It must remain outside this entity's valid time-series dataset until a reliable observation date is established, or be handled through a separately designed undated-data workflow.

**Relationships:**

- One locality has many price records.
- One society may have many price records.
- One data source can originate many price records.
- One import batch may contribute many price records.

Price records are historical observations, not necessarily active property listings.

Sample records must be excluded from real-world market analytics by default.

---

# 5. Relationships and Cardinalities

## 5.1 Geography

| Parent | Child | Cardinality | Meaning |
|---|---|---|---|
| Metropolitan region | Administrative jurisdiction | 1:N | A region includes multiple authorities |
| Metropolitan region | Locality | 1:N | A region includes multiple localities |
| Administrative jurisdiction | Locality | 0..1:N | A locality may have one verified primary jurisdiction in the MVP |
| Locality | Society | 1:N | A locality contains multiple societies |
| Locality | Property | 1:N | Every property belongs to a locality |
| Locality | Nearby place | 0..1:N | A nearby place may have no assigned locality |
| Locality | Price record | 1:N | Every price observation belongs to a locality |

## 5.2 Provenance

| Parent | Child | Cardinality | Meaning |
|---|---|---|---|
| Data source | Import batch | 1:N | One source can have multiple imports |
| Data source | Society source reference | 1:N | A source can identify many societies |
| Society | Society source reference | 1:N | A society can have multiple source references |
| Data source | Nearby place | 1:N | A source can provide many nearby places |
| Data source | Property | 1:N | A source can originate many listings |
| Data source | Price record | 1:N | A source can originate many price observations |
| Import batch | Society source reference | 0..1:N | A reference may originate from a particular import batch |
| Import batch | Property | 0..1:N | A property may originate from a batch import |
| Import batch | Price record | 0..1:N | A price record may originate from a batch import |

The direct data-source-to-society relationship is represented through `society_source_references`, not through a single permanent source FK on the society.

## 5.3 Identity and Bookmarks

| Parent | Child | Cardinality | Meaning |
|---|---|---|---|
| User | Saved society | 1:N | A user saves multiple societies |
| Society | Saved society | 1:N | A society can be saved by multiple users |
| User | Saved property | 1:N | A user saves multiple properties |
| Property | Saved property | 1:N | A property can be saved by multiple users |

The conceptual M:N relationships are resolved through associative entities.

## 5.4 Listings and Contact Information

| Parent | Child | Cardinality | Meaning |
|---|---|---|---|
| Locality | Property | 1:N | Every property belongs to a locality |
| Society | Property | 0..1:N | A property may or may not belong to a named society |
| Data source | Property | 1:N | Every property has an identifiable origin |
| Import batch | Property | 0..1:N | A property may originate from an import batch |
| User (submitter) | Property | 0..1:N | A property may have a registered submitter |
| User (reviewer) | Property | 0..1:N | A property may have a reviewer after moderation |
| Property | Property contact | 0..1:1 | A property may have one private contact record |

The submitter and reviewer are separate relationships to the same user entity.

## 5.5 Moderation and Reporting

| Parent | Child | Cardinality | Meaning |
|---|---|---|---|
| Property | Listing report | 1:N | A property can receive multiple reports |
| User | Listing report | 1:N | A registered user must submit each report |
| User | Moderation audit log | 1:N | A user can perform multiple moderation actions |
| Moderation audit log | Target entity | Polymorphic in conceptual model | A log references a target using type and identifier |

Anonymous reporting is not supported in the initial model.

## 5.6 Price Analytics

| Parent | Child | Cardinality | Meaning |
|---|---|---|---|
| Locality | Price record | 1:N | Every price record belongs to a locality |
| Society | Price record | 0..1:N | A price observation may be associated with a society |
| Data source | Price record | 1:N | Every price observation has an origin |
| Import batch | Price record | 0..1:N | A price observation may originate from a batch |

---

# 6. ON DELETE Decision Matrix

Deletion policies are selected according to ownership, auditability, provenance, and historical integrity.

The default policy for important reference and governance parents is RESTRICT. Records should normally be archived or deactivated instead of physically deleted.

| Parent entity | Child entity | Proposed ON DELETE policy | Reason |
|---|---|---|---|
| Metropolitan region | Administrative jurisdictions | RESTRICT | Preserve geographic reference integrity |
| Metropolitan region | Localities | RESTRICT | A region must not disappear while localities depend on it |
| Administrative jurisdiction | Localities | RESTRICT | Preserve jurisdiction assignments |
| Locality | Societies | RESTRICT | Preserve geographic classification |
| Locality | Properties | RESTRICT | Preserve listing location integrity |
| Locality | Nearby places | SET NULL | A nearby place may remain useful without its locality classification |
| Locality | Price records | RESTRICT | Preserve geographic analytics history |
| Society | Properties | RESTRICT | Prevent loss of property association history |
| Society | Saved societies | CASCADE | Bookmark records have no independent value after society deletion |
| Property | Saved properties | CASCADE | Personal bookmarks have no independent value after property deletion |
| User | Saved societies | CASCADE | A user's personal bookmarks are dependent records |
| User | Saved properties | CASCADE | A user's personal bookmarks are dependent records |
| Society | Society source references | RESTRICT | Preserve external provenance history |
| Data source | Import batches | RESTRICT | Preserve dataset lineage |
| Data source | Society source references | RESTRICT | Preserve source attribution |
| Data source | Nearby places | RESTRICT | Preserve geographic source provenance |
| Data source | Properties | RESTRICT | Preserve listing provenance |
| Data source | Price records | RESTRICT | Preserve analytics provenance |
| Property | Property contacts | CASCADE | Private contact data belongs to its property |
| Property | Listing reports | RESTRICT | Preserve moderation and reporting history |
| Property | Moderation audit logs | RESTRICT in the target-specific logical design | Preserve moderation history |
| User | Properties (submitter) | RESTRICT | Preserve listing attribution |
| User | Properties (reviewer) | RESTRICT | Preserve moderation accountability |
| User | Listing reports | RESTRICT | Preserve report attribution |
| User | Moderation audit logs | RESTRICT | Preserve historical actor accountability |

## 6.1 Deactivation Instead of Deletion

Users should normally be deactivated, suspended, or anonymized rather than physically deleted.

This preserves:

- Listing attribution.
- Report history.
- Moderation history.
- Historical accountability.

Sensitive personal information should be minimized or anonymized according to a documented retention policy.

## 6.2 Archival Instead of Deletion

Societies, properties, localities, jurisdictions, data sources, and price records should generally be archived or marked inactive when they are no longer current.

Historical analytics and provenance must not disappear merely because a record is no longer publicly visible.

## 6.3 CASCADE Scope

CASCADE is intentionally limited to dependent records with no independent historical or governance value:

- User bookmarks.
- Property contacts when the parent property is legitimately deleted.

CASCADE must not be used to erase moderation evidence, source attribution, or historical price information.

---

# 7. Complete Mermaid ER Diagram

The diagram below shows the proposed conceptual entities and their principal relationships.

```mermaid
erDiagram
    METROPOLITAN_REGIONS ||--o{ ADMINISTRATIVE_JURISDICTIONS : governs
    METROPOLITAN_REGIONS ||--o{ LOCALITIES : includes
    ADMINISTRATIVE_JURISDICTIONS o|--o{ LOCALITIES : primary_jurisdiction

    LOCALITIES ||--o{ SOCIETIES : contains
    LOCALITIES ||--o{ PROPERTIES : contains
    LOCALITIES o|--o{ NEARBY_PLACES : classifies
    LOCALITIES ||--o{ PRICE_RECORDS : has_records

    DATA_SOURCES ||--o{ IMPORT_BATCHES : has_batches
    DATA_SOURCES ||--o{ SOCIETY_SOURCE_REFERENCES : provides
    SOCIETIES ||--o{ SOCIETY_SOURCE_REFERENCES : has_references
    IMPORT_BATCHES o|--o{ SOCIETY_SOURCE_REFERENCES : imports

    DATA_SOURCES ||--o{ NEARBY_PLACES : originates
    DATA_SOURCES ||--o{ PROPERTIES : originates
    DATA_SOURCES ||--o{ PRICE_RECORDS : originates

    IMPORT_BATCHES o|--o{ PROPERTIES : imports
    IMPORT_BATCHES o|--o{ PRICE_RECORDS : imports

    USERS ||--o{ SAVED_SOCIETIES : saves
    SOCIETIES ||--o{ SAVED_SOCIETIES : bookmarked_in

    USERS ||--o{ SAVED_PROPERTIES : saves
    PROPERTIES ||--o{ SAVED_PROPERTIES : bookmarked_in

    SOCIETIES o|--o{ PROPERTIES : associated_with

    USERS o|--o{ PROPERTIES : submits
    USERS o|--o{ PROPERTIES : reviews

    PROPERTIES ||--o| PROPERTY_CONTACTS : has_private_contact

    PROPERTIES ||--o{ LISTING_REPORTS : receives
    USERS ||--o{ LISTING_REPORTS : submits

    USERS ||--o{ MODERATION_AUDIT_LOGS : performs

    SOCIETIES o|--o{ PRICE_RECORDS : has_records
```

## 7.1 Mermaid Cardinality Legend

| Mermaid notation | Meaning |
|---|---|
| `||` | Exactly one |
| `o|` | Zero or one |
| `o{` | Zero or many |
| `|{` | One or many |

The diagram describes conceptual relationships. It does not replace the detailed deletion matrix or all logical constraints.

## 7.2 Diagram Limitations

The diagram does not fully represent:

- The target-specific foreign keys selected in the logical model for moderation audit records.
- Unique candidate keys.
- Conditional uniqueness for optional external identifiers.
- All domain statuses.
- Every nullable attribute.
- Database access-control policies.

These are documented separately because an ER diagram is not a complete database specification.

---

# 8. Governance Alignment

## 8.1 OpenStreetMap and Licensing

OpenStreetMap-derived geographic reference data must preserve source attribution and licensing information.

Required governance principles:

- Record the source.
- Record its licence.
- Preserve attribution text.
- Track retrieval date and dataset version where available.
- Track checksums when available.
- Keep OSM-derived reference information logically distinguishable from independently submitted rental listings.
- Review ODbL obligations when creating or distributing combined or derived databases.

Map attribution:

`© OpenStreetMap contributors`

The presence of separate entities does not automatically determine the legal status of a combined database.

## 8.2 Geographic Classification

The model distinguishes:

- Metropolitan region.
- Administrative jurisdiction.
- Locality.

These concepts must not be merged into a single free-text location field.

The initial model uses one primary administrative jurisdiction per locality when known and verified. This is an MVP simplification, not a universal geographic rule.

## 8.3 UNKNOWN Versus NONE

Unknown information must not be reported as verified absence.

| Domain | UNKNOWN | NONE |
|---|---|---|
| Carpet area | Area not supplied or verified | Not applicable only when explicitly established by business rules |
| Parking | Parking status not verified | Verified absence of parking |
| Furnishing | Not known | Explicitly verified unfurnished |
| Amenities | Not collected or verified | Explicitly verified absence of a specific amenity |

A missing value alone must not be interpreted as proof that something is absent.

## 8.4 Coordinate Accuracy

Geographic records must distinguish:

- `VERIFIED`
- `APPROXIMATE`
- `UNKNOWN`

Approximate coordinates must not be presented as surveyed or verified coordinates.

A missing boundary does not mean the geographic entity does not exist.

## 8.5 Moderation

New user-submitted property listings begin in `PENDING_REVIEW`.

Only approved listings should be exposed through public listing discovery, subject to the application's publication rules.

Moderation decisions must be recorded in the audit history.

## 8.6 PII Minimization

Private contact information belongs in `property_contacts`.

Public property responses must not automatically include private contact data.

Application authorization and suitable database access restrictions are required. Physical table separation is a defense-in-depth measure, not a complete security mechanism.

## 8.7 Sample Data

All demonstration or generated rental and price records must be explicitly identified through `is_sample_data`.

Sample data must be excluded from real-world analytics by default.

---

# 9. Design Trade-Off Notes

## 9.1 Nullable Society Relationship on Properties

A property must belong to a locality, but it does not necessarily belong to a named housing society.

Examples:

- Independent house.
- Standalone apartment building.
- Rental unit in a small building without a recognized society.
- Listing where the society identity has not yet been verified.

Therefore:

- `locality_id` is mandatory.
- `society_id` is optional.

An optional society relationship must not make the locality relationship optional.

## 9.2 Property Contact Isolation

Contact information is stored separately from public property information.

Benefits:

- Reduces accidental PII exposure.
- Allows public property queries without retrieving private contact details.
- Creates a clearer authorization boundary.
- Supports separate auditing of sensitive contact access.

Trade-off:

The application needs an authorized operation to retrieve contact details.

The separation alone does not prevent an unrestricted database account from querying the contact table.

## 9.3 Price Records Separate from Properties

Properties represent rental listings and their current lifecycle.

Price records represent historical observations used for market analysis.

A listing may be archived, but a verified historical rent observation can remain relevant.

Combining these concepts would make it harder to represent:

- Historical rents.
- Sale prices.
- Observations from external datasets.
- Verified market references without active listings.
- Time-based price trends.

Therefore, price records are maintained independently.

## 9.4 UNKNOWN Versus NONE

A missing value is not necessarily a verified absence.

The logical design must determine which attributes require:

- Nullable values.
- Explicit information-status attributes.
- Domain enumerations.
- Verification metadata.

For example, `carpet_area_sqft` may be nullable, with an accompanying `carpet_area_status` distinguishing UNKNOWN from a known value.

## 9.5 Data Source Versus Import Batch

A source describes where information originates.

A batch describes one particular retrieval or processing event.

One source may have many batches.

A manually submitted listing can have a source of `USER_SUBMISSION` without an import batch.

This separation improves traceability and avoids duplicating source metadata across every imported record.

## 9.6 Mandatory Data Source on Properties and Price Records

Every property and price observation must have an identifiable origin.

Standard source categories include:

- `OPENSTREETMAP`
- `OFFICIAL_GOVERNMENT_DATA`
- `AUTHORIZED_PROVIDER`
- `USER_SUBMISSION`
- `ADMIN_ENTRY`

The source does not necessarily identify the person who submitted the listing.

`submitted_by_user_id` is a separate optional relationship.

The same distinction applies to price observations.

## 9.7 Multiple Society Source References

A society can have multiple external representations or source references.

The internal society identity remains stable even if an external feature is replaced or updated.

The source-reference entity allows multiple providers and observations to be associated with one internal society.

## 9.8 Optional Nearby Place Locality

A nearby place may fall outside a locality boundary while still being useful to someone searching within that locality.

Therefore, its locality association is optional.

Spatial proximity, not the locality foreign key alone, determines whether a nearby place is relevant to a search.

## 9.9 Authenticated Listing Reports

The MVP requires registered users to submit reports.

`reporter_user_id` is mandatory.

This simplifies accountability and abuse prevention.

Anonymous reporting is deferred until a suitable privacy, abuse-prevention, rate-limiting, and retention model is defined.

## 9.10 Moderation Audit Actor Retention

The actor user reference must not cascade-delete audit records.

Account deactivation or anonymization is preferred to physical deletion.

Historical decisions must remain traceable.

## 9.11 Polymorphic Audit Target

The conceptual model initially uses `target_type` and `target_id`.

This is flexible but does not provide conventional foreign-key enforcement for every target type.

The logical model replaces this with explicit target-specific foreign keys and an exclusive-target invariant.

## 9.12 Observation Time Versus Storage Time

A price observation's `observed_at` represents when the source observed the price.

`created_at` represents when SocietyScope stored it.

These values must not be conflated. A database insertion timestamp is not evidence of when a rent or sale price was observed.

---

# 10. Open Questions, Assumptions, and Scenario Walkthrough

## 10.1 Locality and Administrative Jurisdiction

**MVP assumption:** One primary administrative jurisdiction is assigned to a locality when the relationship is known and verified.

The jurisdiction reference may remain NULL while verification is pending.

**Future consideration:** A locality may cross administrative boundaries or need multiple authority relationships.

If verified requirements establish this need, introduce an associative entity such as `locality_jurisdictions`, potentially with:

- Locality reference.
- Jurisdiction reference.
- Relationship type.
- Effective start date.
- Effective end date.
- Verification source.

Do not introduce this complexity without a demonstrated requirement, but do not treat the current single-primary-jurisdiction assumption as a universal geographic truth.

## 10.2 Import Batch Association

Import batches are separate from data sources.

The logical model defines optional batch references on imported properties and price records, and on society source references.

Manually submitted records do not require import batches.

## 10.3 External Identifier Uniqueness

For society source references and externally identified nearby places, candidate uniqueness is:

`(data_source_id, external_feature_type, external_id)`

External identifiers may be absent for manually entered records.

The final database design must ensure that records without external IDs do not create invalid or misleading uniqueness behavior.

## 10.4 Society and Property Geometry

A society may have:

- A representative point.
- An optional boundary.

A property may have an independent location and coordinate-accuracy status.

A property location must not automatically inherit the society's location.

## 10.5 Carpet Area Status

A carpet area that has not been supplied is UNKNOWN.

The value should not be replaced with zero because zero would incorrectly represent a known numeric measurement.

The logical model defines the exact representation of value and information status.

## 10.6 Account Deletion and Listing Attribution

A user who submitted or reviewed a listing may be referenced by historical records.

The initial policy is to deactivate or anonymize accounts rather than physically delete referenced users.

The logical model addresses how personal information is minimized during anonymization without destroying audit history.

## 10.7 Visitor Reporting

The initial version requires authentication to submit listing reports.

Anonymous reporting is not included in the MVP.

## 10.8 Sample Data in Analytics

Sample records must remain distinguishable from real-world observations.

Default market analytics exclude sample data.

Any analytics that intentionally include samples must label that choice clearly.

## 10.9 Wakad Independent Apartment – Scenario Walkthrough

### Scenario

A registered user submits a rental listing for an independent apartment in Wakad.

Known facts:

- The locality is Wakad.
- The apartment has no identified named housing society.
- Carpet area has not been supplied or verified.
- The information originates from a user submission.
- The submitting user is known.
- No reviewer has been assigned.
- The listing is awaiting moderation.

No additional facts should be invented.

### Conceptual entity records

**A. PROPERTIES**

| Attribute | Conceptual value | Explanation |
|---|---|---|
| `id` | Assigned internal identifier | Generated by the application/database |
| `locality_id` | Wakad locality reference | Known locality |
| `society_id` | NULL | No identified named society |
| `data_source_id` | USER_SUBMISSION source reference | Origin is known |
| `import_batch_id` | NULL | Direct user submission does not require an import |
| `submitted_by_user_id` | Registered submitter's user reference | Submitter is known |
| `reviewed_by_user_id` | NULL | No reviewer assigned |
| `carpet_area_sqft` | NULL | Measurement unknown |
| `carpet_area_status` | UNKNOWN | Explicit information state |
| `status` | PENDING_REVIEW | Awaiting moderation |
| `is_sample_data` | FALSE | It is a real user submission, not demonstration data |
| `location` | Not assumed | No exact coordinates were supplied in the scenario |
| `coordinate_accuracy` | UNKNOWN | Location accuracy has not been established |

**B. DATA_SOURCES**

| Attribute | Conceptual value |
|---|---|
| Source category | USER_SUBMISSION |
| Source identity | Existing USER_SUBMISSION source record |

The listing references the existing source record. No import batch is required for a normal direct user submission.

**C. USERS**

| Relationship | Conceptual value |
|---|---|
| Submitter | Existing registered user |
| Reviewer | No reviewer assigned |

The submitting user must be an existing registered account.

**D. PROPERTY_CONTACTS**

| Attribute | Conceptual value |
|---|---|
| Property relationship | Optional contact record |
| Contact name | UNKNOWN unless supplied |
| Contact phone | UNKNOWN unless supplied |
| Contact email | UNKNOWN unless supplied |

The scenario does not establish that any contact details were provided. They must not be invented.

### Relationship summary

```text
METROPOLITAN_REGION
        |
        | 1:N
        |
LOCALITY: WAKAD
        |
        | 1:N
        |
PROPERTY
        |
        | 0..1 society relationship
        |
        NULL (no identified society)

PROPERTY
   |
   | 1:N data-source origin relationship
   |
DATA_SOURCE: USER_SUBMISSION

USER
   |
   | 0..1 submitter relationship per property
   |
PROPERTY

PROPERTY
   |
   | reviewer relationship is currently absent
   |
NULL

PROPERTY
   |
   | 0..1
   |
PROPERTY_CONTACTS (not assumed to exist)
```

### Scenario validation

The design must accept this record without:

- Creating a fictitious housing society.
- Assigning a false carpet area.
- Setting unknown carpet area to zero.
- Assigning a fabricated reviewer.
- Creating an unnecessary import batch.
- Inventing geographic coordinates.
- Treating missing contact details as verified absence.

The listing can exist as a pending record even when optional information is unknown.

A public discovery query must not return the listing as an approved public listing while its status remains `PENDING_REVIEW`.

## 10.10 Task 2.1 Completion Conditions

Task 2.1 is accepted when:

- All conceptual entities are documented.
- Entity purposes and candidate keys are defined.
- Nullable and UNKNOWN attributes are explained.
- Relationships and cardinalities are justified.
- The ON DELETE matrix is documented.
- Provenance and licensing boundaries are represented.
- PII separation is documented.
- Moderation and reporting policies are documented.
- The combined Mermaid ER diagram is present.
- The Wakad independent apartment scenario is represented consistently.
- No SQL schema or Flyway migration has been created.

**Next task:** Task 2.2 – Normalization (1NF–3NF), Constraints, and Logical Relational Schema Design.

No physical PostgreSQL schema should be generated until the logical model has been reviewed and approved.