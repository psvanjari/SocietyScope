# SocietyScope – Logical Relational Database Model

**Project:** SocietyScope – Geospatial Rental Discovery and Housing Society Intelligence Platform  
**Phase:** Phase 2 – Database Engineering  
**Task:** 2.2 – Normalization, Constraints, and Logical Relational Schema Design  
**Status:** Accepted – Logical Model  
**Region:** Pune Metropolitan Region (PMR), Maharashtra, India  
**Database target:** PostgreSQL 16 + PostGIS 3.4  
**Coordinate Reference System:** WGS84 (SRID 4326)

---

# 1. Purpose and Scope

## 1.1 Purpose

This document translates the conceptual entities and relationships in `ER-model.md` into a normalized logical relational design.

It defines:

- Relational tables and their responsibilities.
- Primary keys and candidate keys.
- Foreign-key relationships.
- Required and optional attributes.
- Functional dependencies.
- Normalization decisions through 1NF, 2NF, and 3NF.
- Controlled vocabularies.
- Cross-column invariants.
- Provenance and import-batch relationships.
- Moderation audit-target integrity.
- Privacy and retention requirements.
- Referential actions and dependency order.

This document is a logical design specification. It does not define PostgreSQL `CREATE TABLE` statements, concrete PostGIS column types, indexes, or Flyway migrations. Those belong to subsequent physical-design tasks.

## 1.2 Design Principles

1. Every entity has a stable internal primary key.
2. External identifiers do not replace internal primary keys.
3. Every property and price observation has a data-source reference.
4. Import batches are optional and represent a specific import operation.
5. A locality is distinct from its metropolitan region and administrative jurisdiction.
6. Optional relationships remain nullable rather than being represented by fabricated records.
7. Unknown information is not represented as zero or as verified absence.
8. User-submitted listing reports require an authenticated user in the MVP.
9. Audit and provenance history must not be silently deleted.
10. Flyway owns schema evolution; Hibernate must validate rather than automatically modify the schema.

## 1.3 Relationship to the Conceptual Model

`ER-model.md` defines the business entities and conceptual relationships.

This document refines those relationships into relational structures.

If a logical decision changes a conceptual relationship, both documents must be updated together. The two documents must not describe different nullability, vocabulary, timestamp, or deletion policies.

---

# 2. Normalization Audit

## 2.1 First Normal Form (1NF)

A relation is in 1NF when each attribute contains an atomic value and there are no repeating groups or nested collections represented as multiple values in one relational field.

### Property amenities

A property may have multiple amenities:

- Parking
- Lift
- Gym
- Swimming pool
- Security
- Power backup

Storing these values in one comma-separated column creates problems:

- Searching for a particular amenity becomes unreliable.
- Adding or removing one amenity requires string manipulation.
- Referential integrity cannot be enforced for individual values.
- Duplicate or inconsistent spellings can occur.

**Decision:** Amenities are normalized into an amenity catalogue and a property-to-amenity junction relation.

### Saved records

A user can save multiple societies and multiple properties.

These are represented by separate associative relations rather than arrays of identifiers on the user record.

### External references

A society can have multiple source references. These references are represented as separate rows in `society_source_references`.

### Conclusion

The logical design does not store repeating groups or comma-separated multi-value relationships in relational columns.

## 2.2 Second Normal Form (2NF)

A relation is in 2NF when it is in 1NF and every non-key attribute depends on the whole candidate key, not only part of a composite candidate key.

### Bookmark relations

The logical design uses these composite candidate keys:

- `saved_societies(user_id, society_id)`
- `saved_properties(user_id, property_id)`
- `property_amenities(property_id, amenity_id)`

Attributes such as `created_at` and `note` describe the complete relationship between the two referenced entities.

They do not depend on only one component of the composite key.

### Society source references

The candidate external identity is:

`(data_source_id, external_feature_type, external_id)`

Attributes describing the reference belong to that complete external identity, not just the source or external ID in isolation.

### Conclusion

Associative relations use composite uniqueness to represent complete relationships. A surrogate primary key may also be used where operationally useful, but it does not remove the requirement to enforce the natural composite uniqueness rule.

## 2.3 Third Normal Form (3NF)

A relation is in 3NF when it is in 2NF and non-key attributes do not depend transitively on a candidate key through another non-key attribute.

### Geographic example

An unnormalized locality relation might contain:

```text
localities(
    id,
    locality_name,
    metropolitan_region_name,
    metropolitan_region_code,
    administrative_jurisdiction_name,
    jurisdiction_code
)
```

This duplicates region and jurisdiction information across many localities.

A functional dependency could be:

```text
locality_id -> metropolitan_region_id
metropolitan_region_id -> metropolitan_region_name, region_code
```

The region name and region code depend on the region identifier, not directly on the locality identifier.

Similarly, jurisdiction details belong to the jurisdiction relation.

**Decision:** Metropolitan regions, administrative jurisdictions, and localities are separate relations.

### Source example

Source name, licence, attribution, and URL belong to `data_sources`, not to every property, price observation, or source reference.

### User example

User account attributes belong to `users`, not to saved bookmark or report rows.

### Conclusion

The design separates independently managed entities and avoids storing their descriptive attributes redundantly in dependent relations.

## 2.4 Normalization Versus Controlled Denormalization

The logical model is normalized by default.

Future denormalization may be considered for read performance only after:

- A query bottleneck is measured.
- The duplicated data is clearly identified.
- An update strategy is documented.
- Consistency can be tested.
- The source of truth remains explicit.

No denormalization is required for the initial schema.

---

# 3. Logical Table Dictionary

## 3.1 Key Notation

- **PK:** Primary key.
- **FK:** Foreign key.
- **UQ:** Unique candidate key or uniqueness constraint.
- **NN:** NOT NULL.
- **NULL:** Optional value.
- **CHECK:** Domain or cross-column invariant.
- **RESTRICT:** Parent deletion is prevented while dependent rows exist.
- **CASCADE:** Dependent rows are deleted with the parent.
- **SET NULL:** Optional reference is cleared when its parent is deleted.

All core entity tables use an internal surrogate `BIGINT` primary key unless a composite primary key is explicitly specified.

The exact PostgreSQL identity-generation syntax will be defined in physical design.

## 3.2 Provenance and Geography

### 3.2.1 `data_sources`

**Purpose:** Stores the identity and governance information for each information source.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal source identifier |
| `source_code` | UQ, NN | Stable internal source code |
| `source_name` | NN | Human-readable source name |
| `source_type` | NN | Controlled source category |
| `licence` | NN, reviewable value | Licence identifier or documented review state |
| `source_url` | NULL | Source website or documentation URL |
| `attribution_text` | NULL | Required attribution wording, when applicable |
| `description` | NULL | Source description |
| `is_active` | NN | Whether the source may be used for new ingestion |
| `created_at` | NN | Creation timestamp |
| `updated_at` | NN | Last update timestamp |

**Candidate keys:**

- `id`
- `source_code`

**Relationships:**

- One source has many import batches.
- One source has many society source references.
- One source has many nearby places.
- One source has many properties.
- One source has many price records.

**Deletion:** RESTRICT when referenced by provenance records. Deactivate sources instead of deleting them.

### 3.2.2 `import_batches`

**Purpose:** Records individual retrieval, ingestion, or import operations for reproducibility.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal batch identifier |
| `data_source_id` | FK, NN | Source being imported |
| `batch_identifier` | NN | Source-specific or internally assigned batch identifier |
| `retrieval_date` | NN | Date the dataset was retrieved |
| `dataset_version` | NULL | Provider dataset version, if supplied |
| `checksum` | NULL | Checksum when available |
| `import_status` | NN | Import lifecycle state |
| `record_count` | NULL | Processed record count when known |
| `started_at` | NN | Import start timestamp |
| `completed_at` | NULL | Import completion timestamp |
| `created_at` | NN | Record creation timestamp |

**Candidate keys:**

- `id`
- `(data_source_id, batch_identifier)`

**Foreign keys:**

- `data_source_id -> data_sources.id`

**Relationships:**

- One data source has many import batches.
- One import batch may be referenced by many society source references, properties, and price records.

**Rules:**

- A batch belongs to exactly one source.
- A direct user submission does not require an import batch.
- A completed batch must have a completion timestamp.
- A running batch may have `completed_at = NULL`.
- A missing dataset version or checksum must not be fabricated.

**Deletion:** RESTRICT when referenced by imported records.

### 3.2.3 `metropolitan_regions`

**Purpose:** Stores metropolitan or broader planning regions.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal identifier |
| `region_code` | UQ, NN | Stable region code |
| `region_name` | NN | Region name |
| `state_name` | NN | State |
| `country_name` | NN | Country |
| `description` | NULL | Description |
| `boundary` | NULL | Geographic boundary |
| `centroid` | NULL | Representative point |
| `created_at` | NN | Creation timestamp |
| `updated_at` | NN | Last update timestamp |

**Candidate keys:**

- `id`
- `region_code`

**Relationships:**

- One region has many administrative jurisdictions.
- One region has many localities.

**Deletion:** RESTRICT while dependent jurisdictions or localities exist.

### 3.2.4 `administrative_jurisdictions`

**Purpose:** Represents administrative or planning authorities.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal identifier |
| `metropolitan_region_id` | FK, NN | Parent metropolitan region |
| `jurisdiction_name` | NN | Authority name |
| `jurisdiction_code` | NN | Authority code within region |
| `jurisdiction_type` | NN | Controlled authority category |
| `official_website` | NULL | Official website |
| `boundary` | NULL | Geographic boundary |
| `centroid` | NULL | Representative point |
| `created_at` | NN | Creation timestamp |
| `updated_at` | NN | Last update timestamp |

**Candidate keys:**

- `id`
- `(metropolitan_region_id, jurisdiction_code)`

**Foreign keys:**

- `metropolitan_region_id -> metropolitan_regions.id`

**Controlled `jurisdiction_type` values:**

- `MUNICIPAL_CORPORATION`
- `MUNICIPAL_COUNCIL`
- `PLANNING_AUTHORITY`
- `GRAM_PANCHAYAT`
- `OTHER`

`PLANNING_AUTHORITY` is required in the vocabulary. A planning authority and a municipal corporation are not interchangeable categories.

**Relationships:**

- One metropolitan region has many jurisdictions.
- One jurisdiction may be the primary jurisdiction for many localities.

**Deletion:** RESTRICT while localities reference the jurisdiction.

### 3.2.5 `localities`

**Purpose:** Represents recognized geographic areas used for discovery and filtering.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal identifier |
| `metropolitan_region_id` | FK, NN | Parent metropolitan region |
| `administrative_jurisdiction_id` | FK, NULL | Verified primary jurisdiction, when known |
| `locality_name` | NN | Locality name |
| `locality_code` | NN | Region-scoped locality code |
| `boundary` | NULL | Optional boundary |
| `centroid` | NULL | Optional representative point |
| `description` | NULL | Description |
| `created_at` | NN | Creation timestamp |
| `updated_at` | NN | Last update timestamp |

**Candidate keys:**

- `id`
- `(metropolitan_region_id, locality_code)`

**Foreign keys:**

- `metropolitan_region_id -> metropolitan_regions.id`
- `administrative_jurisdiction_id -> administrative_jurisdictions.id`

**Cross-column rule:**

If `administrative_jurisdiction_id` is populated, the referenced jurisdiction must belong to the same metropolitan region as the locality.

This can be enforced through a composite foreign key using the region identifier and jurisdiction identifier.

**Nullability decision:**

- `metropolitan_region_id` is mandatory.
- `administrative_jurisdiction_id` is nullable until the primary jurisdiction is identified and verified.

The MVP permits one primary jurisdiction per locality. This does not claim that every real-world locality lies entirely within one authority boundary.

**Relationships:**

- One region has many localities.
- One jurisdiction may be associated with many localities.
- One locality has many societies, properties, and price records.
- One locality may be associated with nearby places.

**Deletion:** RESTRICT while dependent records exist.

### 3.2.6 `societies`

**Purpose:** Represents internally identified housing societies and residential communities.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal society identifier |
| `locality_id` | FK, NN | Parent locality |
| `society_name` | NN | Society name |
| `location` | NULL | Representative geographic point |
| `boundary` | NULL | Optional boundary |
| `coordinate_accuracy` | NN | Coordinate-accuracy state |
| `verification_status` | NN | Verification state |
| `description` | NULL | Description |
| `created_at` | NN | Creation timestamp |
| `updated_at` | NN | Last update timestamp |

**Candidate keys:**

- `id`
- An optional verified internal society code if introduced later.

No universal external provider identifier is treated as the permanent identity of a society.

**Foreign keys:**

- `locality_id -> localities.id`

**Relationships:**

- One locality has many societies.
- One society has many source references.
- One society may be associated with many properties.
- One society may have many price records.
- One society may be saved by many users.

**Deletion:** RESTRICT while source references, properties, bookmarks, or historical records depend on the society. Archive or deactivate instead.

### 3.2.7 `society_source_references`

**Purpose:** Stores external identities and provenance references for internally identified societies.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal reference identifier |
| `society_id` | FK, NN | Referenced society |
| `data_source_id` | FK, NN | Originating source |
| `import_batch_id` | FK, NULL | Import batch, if applicable |
| `external_feature_type` | NN | External feature namespace |
| `external_id` | NN | External identifier |
| `observed_at` | NULL | Source observation time, if known |
| `reference_status` | NN | Reference validity state |
| `created_at` | NN | Creation timestamp |

**Candidate keys:**

- `id`
- `(data_source_id, external_feature_type, external_id)`

**Foreign keys:**

- `society_id -> societies.id`
- `data_source_id -> data_sources.id`
- `import_batch_id -> import_batches.id`

**Rules:**

- External feature identity is source-specific.
- For OSM, feature types include `NODE`, `WAY`, and `RELATION`.
- `external_id` is mandatory for an actual source reference.
- Manually created societies without external identities do not need a row here.
- `import_batch_id` is optional for manually entered or individually obtained references.
- If an import batch is supplied, it must belong to the same data source as the reference.

**Deletion:**

- Society: RESTRICT.
- Data source: RESTRICT.
- Import batch: RESTRICT when referenced.

This preserves provenance history. Society deletion must not cascade-delete source-reference history.

### 3.2.8 `nearby_places`

**Purpose:** Stores geographic features used for nearby discovery.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal identifier |
| `data_source_id` | FK, NN | Originating source |
| `import_batch_id` | FK, NULL | Import batch, if applicable |
| `locality_id` | FK, NULL | Optional locality classification |
| `place_name` | NN | Place name |
| `category` | NN | Place category |
| `location` | NULL during ingestion | Geographic point |
| `boundary` | NULL | Optional area boundary |
| `external_feature_type` | NULL | External feature namespace |
| `external_id` | NULL | External identifier |
| `verification_status` | NN | Verification state |
| `created_at` | NN | Creation timestamp |
| `updated_at` | NN | Last update timestamp |

**Candidate keys:**

- `id`
- `(data_source_id, external_feature_type, external_id)` when an external identity exists.

**Foreign keys:**

- `data_source_id -> data_sources.id`
- `import_batch_id -> import_batches.id`
- `locality_id -> localities.id`

**Rules:**

- A nearby place must have a source.
- Its locality association is optional.
- External identity fields are either both present or both absent.
- If an import batch is supplied, it must belong to the same source.
- A record without usable geometry must not be published as a spatial-search result.

**Deletion:**

- Data source: RESTRICT.
- Import batch: RESTRICT.
- Locality: SET NULL, preserving the nearby place.

---

## 3.3 Identity and Bookmarks

### 3.3.1 `users`

**Purpose:** Stores registered user accounts.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal user identifier |
| `email` | UQ, NN | Normalized email address |
| `password_hash` | NN | Secure password hash |
| `display_name` | NULL | Display name |
| `role` | NN | Account role |
| `account_status` | NN | Account state |
| `email_verified_at` | NULL | Verification timestamp |
| `created_at` | NN | Creation timestamp |
| `updated_at` | NN | Last update timestamp |

**Candidate keys:**

- `id`
- Normalized `email`

**Controlled `role` values:**

- `USER`
- `MODERATOR`
- `ADMIN`

Unauthenticated visitors are not stored as user accounts.

**Controlled `account_status` values:**

- `ACTIVE`
- `DEACTIVATED`
- `SUSPENDED`
- `ANONYMIZED`

`ANONYMIZED` must be supported by the implementation.

**Anonymization rule:**

Anonymization must remove or replace identifying personal information while retaining the internal user identifier and historical relationships required for accountability.

If `display_name` is anonymized, it must be nullable or replaced with a neutral non-identifying value. A real person's identity must not be retained merely to satisfy a NOT NULL constraint.

Email anonymization must also preserve the uniqueness rule without retaining the original personal email address.

**Relationships:**

- One user has many bookmarks.
- One user may submit many properties.
- One user may review many properties.
- One user submits many listing reports.
- One user may perform many moderation actions.

**Deletion:** RESTRICT while referenced by properties, reports, or audit records. Deactivate or anonymize instead.

### 3.3.2 `saved_societies`

**Purpose:** Resolves the user-to-society many-to-many relationship.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal bookmark identifier |
| `user_id` | FK, NN | User |
| `society_id` | FK, NN | Society |
| `created_at` | NN | Bookmark timestamp |
| `note` | NULL | Optional user note |

**Candidate keys:**

- `id`
- `(user_id, society_id)`

**Foreign keys:**

- `user_id -> users.id`
- `society_id -> societies.id`

**Deletion:** CASCADE from user or society because a bookmark has no independent historical value.

### 3.3.3 `saved_properties`

**Purpose:** Resolves the user-to-property many-to-many relationship.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal bookmark identifier |
| `user_id` | FK, NN | User |
| `property_id` | FK, NN | Property |
| `created_at` | NN | Bookmark timestamp |
| `note` | NULL | Optional user note |

**Candidate keys:**

- `id`
- `(user_id, property_id)`

**Foreign keys:**

- `user_id -> users.id`
- `property_id -> properties.id`

**Deletion:** CASCADE from user or property because a bookmark has no independent historical value.

---

## 3.4 Rental Listings and Moderation

### 3.4.1 `properties`

**Purpose:** Stores rental listing information.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Internal property identifier |
| `locality_id` | FK, NN | Required locality |
| `society_id` | FK, NULL | Optional society |
| `data_source_id` | FK, NN | Required source |
| `import_batch_id` | FK, NULL | Optional import batch |
| `submitted_by_user_id` | FK, NULL | User submitter when applicable |
| `reviewed_by_user_id` | FK, NULL | Reviewer when assigned |
| `property_name_or_reference` | NULL | Optional property reference |
| `location` | NULL for incomplete drafts | Property geographic point |
| `coordinate_accuracy` | NN | Coordinate-accuracy classification |
| `property_type` | NN | Property type |
| `room_configuration` | NN | Room configuration category |
| `bhk` | NULL depending on configuration | Bedroom count |
| `monthly_rent_inr` | NN | Monthly rent in INR |
| `carpet_area_sqft` | NULL | Carpet area |
| `carpet_area_status` | NN | Area information state |
| `furnishing` | NN | Furnishing category |
| `tenant_preference` | NULL | Optional preference |
| `status` | NN | Listing lifecycle status |
| `is_sample_data` | NN | Sample-data marker |
| `created_at` | NN | Creation timestamp |
| `updated_at` | NN | Last update timestamp |

**Foreign keys:**

- `locality_id -> localities.id`
- `society_id -> societies.id`
- `data_source_id -> data_sources.id`
- `import_batch_id -> import_batches.id`
- `submitted_by_user_id -> users.id`
- `reviewed_by_user_id -> users.id`

**Candidate keys:**

- `id`
- An optional internal public listing reference if introduced.
- A source-specific external identity if an external listing identity is required in a future extension.

**Required rules:**

- `locality_id` is NOT NULL.
- `society_id` is nullable.
- `data_source_id` is NOT NULL.
- `import_batch_id` is nullable.
- `submitted_by_user_id` is nullable for externally sourced or administrator-entered records.
- `reviewed_by_user_id` is nullable until a review occurs.
- A user submission should reference its authenticated submitting user.
- If `import_batch_id` is populated, its data source must match `data_source_id`.
- A property location may be absent while a draft is incomplete, but a public listing must have a usable location.
- Public discovery must exclude listings that are not approved.

**Controlled `status` values:**

- `PENDING_REVIEW`
- `APPROVED`
- `REJECTED`
- `ARCHIVED`

**Controlled `room_configuration` values:**

- `BHK`
- `RK`
- `STUDIO`
- `SHARED_ROOM`
- `PG`
- `OTHER`

**BHK invariant:**

- If `room_configuration = BHK`, `bhk` must be a positive integer.
- If `room_configuration` is `RK`, `STUDIO`, `SHARED_ROOM`, `PG`, or `OTHER`, `bhk` must be NULL unless a future explicitly defined category requires it.
- Zero is not a valid BHK value.

**Carpet-area invariant:**

- If `carpet_area_status = KNOWN`, `carpet_area_sqft` must be positive.
- If `carpet_area_status = UNKNOWN`, `carpet_area_sqft` must be NULL.
- Zero must not represent unknown area.

**Coordinate accuracy values:**

- `VERIFIED`
- `APPROXIMATE`
- `UNKNOWN`

**Deletion:**

- Locality: RESTRICT.
- Society: RESTRICT.
- Data source: RESTRICT.
- Import batch: RESTRICT when referenced.
- Submitter: RESTRICT.
- Reviewer: RESTRICT.

### 3.4.2 `property_contacts`

**Purpose:** Separates private contact information from public property information.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `property_id` | PK and FK, NN | Parent property |
| `contact_name` | NULL | Contact name |
| `contact_phone` | NULL | Contact phone |
| `contact_email` | NULL | Contact email |
| `created_at` | NN | Creation timestamp |
| `updated_at` | NN | Last update timestamp |

**Foreign key:**

- `property_id -> properties.id`

`property_id` is both the primary key and foreign key, enforcing at most one contact record per property.

**Relationship:** A property has zero or one contact record. Each contact record belongs to exactly one property.

**Deletion:** CASCADE from property. Contact data has no independent value after the property is legitimately deleted.

**Security:** Public property queries must not automatically join or serialize this relation. Access must be explicitly authorized and audited.

### 3.4.3 `listing_reports`

**Purpose:** Records authenticated user reports about properties.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Report identifier |
| `property_id` | FK, NN | Reported property |
| `reporter_user_id` | FK, NN | Authenticated reporting user |
| `reason_category` | NN | Report reason |
| `description` | NULL | Optional details |
| `report_status` | NN | Report lifecycle state |
| `created_at` | NN | Submission timestamp |
| `resolved_at` | NULL | Resolution timestamp |

**Foreign keys:**

- `property_id -> properties.id`
- `reporter_user_id -> users.id`

**Candidate keys:**

- `id`

No universal natural key is assumed. Duplicate-report prevention and rate limits are application/security requirements to be finalized.

**MVP authentication invariant:**

`reporter_user_id` is mandatory (`NOT NULL`).

Every report must be associated with an existing registered user. Anonymous reporting is deferred and must not be implemented by making this field nullable in the MVP.

**Deletion:** RESTRICT from property and user to preserve reporting history.

### 3.4.4 `moderation_audit_logs`

**Purpose:** Preserves moderation and status-transition history.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Audit record identifier |
| `actor_user_id` | FK, NN | User performing the action |
| `property_id` | FK, NULL | Property target, when applicable |
| `listing_report_id` | FK, NULL | Listing-report target, when applicable |
| `society_id` | FK, NULL | Society target, when applicable |
| `nearby_place_id` | FK, NULL | Nearby-place target, when applicable |
| `previous_status` | NULL | Previous state |
| `new_status` | NN | New state |
| `reason` | NULL | Reason or explanation |
| `created_at` | NN | Action timestamp |

**Foreign keys:**

- `actor_user_id -> users.id`
- `property_id -> properties.id`
- `listing_report_id -> listing_reports.id`
- `society_id -> societies.id`
- `nearby_place_id -> nearby_places.id`

**Audit-target decision:**

The conceptual model originally described `target_type` and `target_id` as a polymorphic reference. The logical model replaces that design with explicit nullable target-specific foreign keys.

**Exclusive-target invariant:**

Exactly one of the target foreign keys must be populated for each audit row.

Conceptually:

```text
number_of_non_null_targets = 1
```

This prevents an audit record from referring to no target or multiple targets simultaneously.

**Why this design was selected:**

- Conventional foreign keys enforce target existence.
- Referential actions can be defined for each target type.
- Invalid target-type/identifier combinations are prevented.
- Queries can join target tables without application-only integrity assumptions.

**Deletion:**

- Actor user: RESTRICT.
- Every target entity: RESTRICT.

Audit records are append-only from the application's perspective. Corrections are recorded as additional events.

**Future consideration:** If the number of audit target types grows substantially, an explicit shared auditable-resource supertype may be evaluated. Do not return to an unenforced polymorphic reference without a documented integrity strategy.

---

## 3.5 Amenities

### 3.5.1 `amenities`

**Purpose:** Provides a controlled catalogue of property amenities.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Amenity identifier |
| `code` | UQ, NN | Stable amenity code |
| `name` | NN | Display name |
| `description` | NULL | Optional description |
| `is_active` | NN | Whether the amenity can be selected |
| `created_at` | NN | Creation timestamp |

**Candidate keys:**

- `id`
- `code`

Examples include `PARKING`, `LIFT`, `GYM`, and `SECURITY`.

The catalogue describes recognized amenity types. It does not prove that a property has or lacks a particular amenity.

### 3.5.2 `property_amenities`

**Purpose:** Resolves the many-to-many relationship between properties and amenities.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `property_id` | PK, FK, NN | Property |
| `amenity_id` | PK, FK, NN | Amenity |
| `verification_status` | NN | Whether the association is verified |
| `created_at` | NN | Association timestamp |

**Primary key:**

`(property_id, amenity_id)`

**Foreign keys:**

- `property_id -> properties.id`
- `amenity_id -> amenities.id`

**Rules:**

- A property can have multiple amenities.
- An amenity can be associated with multiple properties.
- A pair can occur only once.
- Missing association means no recorded positive association; it does not automatically mean verified absence.
- Explicit negative verification, if required, needs a separately designed representation rather than an assumption based on missing rows.

**Deletion:**

- Property: CASCADE.
- Amenity catalogue entry: RESTRICT while associations exist. Deactivate catalogue entries instead of deleting referenced values.

---

## 3.6 Price Analytics

### 3.6.1 `price_records`

**Purpose:** Stores historical rent and sale observations independently from active property listings.

**Attributes:**

| Attribute | Key / nullability | Meaning |
|---|---|---|
| `id` | PK, NN | Price record identifier |
| `locality_id` | FK, NN | Required locality |
| `society_id` | FK, NULL | Optional society |
| `data_source_id` | FK, NN | Required source |
| `import_batch_id` | FK, NULL | Optional import batch |
| `record_type` | NN | RENT or SALE |
| `room_configuration` | NN | Configuration category |
| `bhk` | NULL depending on configuration | BHK count |
| `price_inr` | NN | Observed price in INR |
| `area_sqft` | NULL | Associated area |
| `area_status` | NN | Area information state |
| `observed_at` | NN | Time the source observed the price |
| `created_at` | NN | Time SocietyScope stored the observation |
| `verification_status` | NN | Observation verification state |
| `is_sample_data` | NN | Sample-data marker |

**Foreign keys:**

- `locality_id -> localities.id`
- `society_id -> societies.id`
- `data_source_id -> data_sources.id`
- `import_batch_id -> import_batches.id`

**Candidate keys:**

- `id`
- No universal natural key is assumed.

**Required rules:**

- `locality_id` is mandatory.
- `society_id` is optional.
- `data_source_id` is mandatory.
- `import_batch_id` is optional.
- If `import_batch_id` is populated, its source must match `data_source_id`.
- `price_inr` must be positive.
- `observed_at` is mandatory.
- `created_at` is separate from `observed_at`.
- Sample data is excluded from real-world analytics by default.

**Timestamp decision:**

`observed_at` is the canonical observation timestamp. It is NOT NULL.

`created_at` records when the row entered SocietyScope.

The database must not substitute the insertion timestamp for a missing observation timestamp. If a source does not provide a reliable observation date, the record must not be assigned an invented date. It should remain outside the valid time-series dataset until a reliable date is established or an explicit undated-data workflow is approved.

**Controlled `record_type` values:**

- `RENT`
- `SALE`

**Price semantics:**

- `RENT`: `price_inr` represents monthly rent.
- `SALE`: `price_inr` represents total sale price.

**Room configuration:**

Use the same room-configuration vocabulary as properties:

- `BHK`
- `RK`
- `STUDIO`
- `SHARED_ROOM`
- `PG`
- `OTHER`

The BHK invariant is the same: positive BHK count for `BHK`, NULL for configurations that do not use a BHK count.

**Area invariant:**

- `area_status = KNOWN` requires a positive `area_sqft`.
- `area_status = UNKNOWN` requires `area_sqft = NULL`.

**Deletion:** RESTRICT from locality, society, data source, and import batch when referenced.

---

# 4. Controlled Vocabulary Registry

All controlled vocabulary values must be consistent across backend validation, database constraints, API contracts, documentation, and tests.

Use the exact uppercase values below. Do not introduce alternate spellings for the same meaning.

## 4.1 `source_type`

| Value | Meaning |
|---|---|
| `OPENSTREETMAP` | OpenStreetMap-derived information |
| `OFFICIAL_GOVERNMENT_DATA` | Official government or public authority dataset |
| `AUTHORIZED_PROVIDER` | Third-party source used under an applicable authorization |
| `USER_SUBMISSION` | Information directly submitted by a registered user |
| `ADMIN_ENTRY` | Information entered by an administrator |

## 4.2 `jurisdiction_type`

| Value | Meaning |
|---|---|
| `MUNICIPAL_CORPORATION` | Municipal corporation |
| `MUNICIPAL_COUNCIL` | Municipal council |
| `PLANNING_AUTHORITY` | Planning or development authority |
| `GRAM_PANCHAYAT` | Gram panchayat |
| `OTHER` | Other documented authority type |

## 4.3 `account_status`

| Value | Meaning |
|---|---|
| `ACTIVE` | Account is active |
| `DEACTIVATED` | Account has been deactivated |
| `SUSPENDED` | Account access is suspended |
| `ANONYMIZED` | Identifying personal information has been anonymized |

## 4.4 `user_role`

- `USER`
- `MODERATOR`
- `ADMIN`

## 4.5 `property_status`

- `PENDING_REVIEW`
- `APPROVED`
- `REJECTED`
- `ARCHIVED`

## 4.6 `room_configuration`

- `BHK`
- `RK`
- `STUDIO`
- `SHARED_ROOM`
- `PG`
- `OTHER`

## 4.7 `coordinate_accuracy`

- `VERIFIED`
- `APPROXIMATE`
- `UNKNOWN`

## 4.8 `carpet_area_status`

- `KNOWN`
- `UNKNOWN`

## 4.9 `price_record_type`

- `RENT`
- `SALE`

## 4.10 `area_status`

- `KNOWN`
- `UNKNOWN`

## 4.11 `verification_status`

The implementation must define a consistent verification vocabulary for societies, nearby places, price observations, and amenity associations.

The initial shared vocabulary is:

- `PENDING`
- `VERIFIED`
- `REJECTED`
- `UNVERIFIED`

If a domain needs a distinct lifecycle, document that domain-specific vocabulary rather than silently reusing a status with a different meaning.

## 4.12 `import_status`

- `PENDING`
- `RUNNING`
- `COMPLETED`
- `FAILED`
- `CANCELLED`

## 4.13 `reference_status`

- `ACTIVE`
- `SUPERSEDED`
- `INVALID`

## 4.14 `report_status`

- `OPEN`
- `UNDER_REVIEW`
- `RESOLVED`
- `REJECTED`
- `CLOSED`

## 4.15 `audit target types`

The logical audit model does not store a polymorphic `target_type` column. Target identity is represented by one populated target-specific foreign key:

- `property_id`
- `listing_report_id`
- `society_id`
- `nearby_place_id`

The target type is derived from the populated FK.

---

# 5. Candidate Keys and Uniqueness Strategy

| Relation | Candidate key / uniqueness rule | Purpose |
|---|---|---|
| `data_sources` | `source_code` | Stable source identity |
| `import_batches` | `(data_source_id, batch_identifier)` | Batch uniqueness within source |
| `metropolitan_regions` | `region_code` | Stable region identity |
| `administrative_jurisdictions` | `(metropolitan_region_id, jurisdiction_code)` | Authority code within region |
| `localities` | `(metropolitan_region_id, locality_code)` | Locality code within region |
| `society_source_references` | `(data_source_id, external_feature_type, external_id)` | External feature identity |
| `nearby_places` | Partial uniqueness on `(data_source_id, external_feature_type, external_id)` when external identity exists | External place identity |
| `users` | Normalized `email` | Account identity |
| `saved_societies` | `(user_id, society_id)` | Prevent duplicate bookmarks |
| `saved_properties` | `(user_id, property_id)` | Prevent duplicate bookmarks |
| `amenities` | `code` | Stable amenity identity |
| `property_amenities` | `(property_id, amenity_id)` | Prevent duplicate associations |
| `property_contacts` | `property_id` | One contact row per property |

## 5.1 Nullable External Identifiers

A composite unique constraint involving nullable external identifiers may not prevent all duplicates because PostgreSQL normally treats NULL values as distinct in unique constraints.

Therefore:

- Society source references require complete external identity fields.
- Nearby places may have both external identity fields NULL for independent records.
- A partial unique index should enforce external identity uniqueness only where the external identity exists.
- The external feature type and external ID must be either both populated or both absent.

The exact PostgreSQL index syntax belongs to physical design.

## 5.2 Email Normalization

Email uniqueness must use a documented normalization strategy.

At minimum:

- Trim surrounding whitespace.
- Normalize case according to the application's email policy.
- Enforce uniqueness on the normalized representation.

The original user-provided form should not be used to bypass uniqueness through case differences.

---

# 6. Cross-Column Invariants

The following rules involve more than one attribute and must be enforced in the database wherever possible, with application validation providing user-friendly feedback.

| Relation | Invariant | Reason |
|---|---|---|
| `localities` | If jurisdiction is assigned, it must belong to the same metropolitan region | Prevent inconsistent geographic hierarchy |
| `nearby_places` | External feature type and external ID must both be present or both absent | Prevent incomplete external identities |
| `nearby_places` | An import batch must belong to the same source as the place | Preserve provenance consistency |
| `society_source_references` | An import batch must belong to the same source as the reference | Preserve provenance consistency |
| `properties` | An import batch must belong to the same source as the property | Preserve provenance consistency |
| `price_records` | An import batch must belong to the same source as the observation | Preserve provenance consistency |
| `properties` | `locality_id` must always be present | Every property must have a locality |
| `properties` | `carpet_area_status = KNOWN` requires positive `carpet_area_sqft` | Prevent missing or invalid known measurements |
| `properties` | `carpet_area_status = UNKNOWN` requires NULL `carpet_area_sqft` | Prevent false numeric values |
| `properties` | `room_configuration = BHK` requires positive `bhk` | BHK count must be meaningful |
| `properties` | Non-BHK configurations require NULL `bhk` | Avoid misleading room counts |
| `properties` | A public listing must be approved and have usable location data | Prevent incomplete or unreviewed publication |
| `listing_reports` | `reporter_user_id` must be populated | Authenticated reporting MVP |
| `moderation_audit_logs` | Exactly one target FK must be populated | Enforce target integrity |
| `price_records` | `price_inr` must be positive | Prevent invalid price observations |
| `price_records` | `observed_at` must be populated | Preserve valid time-series semantics |
| `price_records` | `area_status = KNOWN` requires positive `area_sqft` | Enforce known area |
| `price_records` | `area_status = UNKNOWN` requires NULL `area_sqft` | Preserve unknown-area semantics |
| `price_records` | Sample data must be explicitly marked | Prevent sample data contaminating market analytics |
| `property_amenities` | Each property/amenity pair may occur once | Prevent duplicate associations |

---

# 7. Moderation Audit Target Design

## 7.1 Initial Conceptual Design

The conceptual ER model described a polymorphic reference:

```text
target_type
target_id
```

This allows one audit relation to refer to several different target entities.

However, a normal relational foreign key cannot conditionally reference one of several tables based on a `target_type` value.

## 7.2 Selected Logical Design

Use explicit nullable foreign keys:

- `property_id`
- `listing_report_id`
- `society_id`
- `nearby_place_id`

Exactly one target FK must be non-NULL.

Conceptual invariant:

```text
number_of_non_null_targets = 1
```

## 7.3 Advantages

- Database-enforced referential integrity.
- Clear join paths.
- Target-specific deletion policies.
- No dangling target IDs caused by application mistakes.
- Easier integrity testing.

## 7.4 Trade-Offs

- Adding a new auditable target type requires a schema migration.
- The audit relation contains multiple nullable target columns.
- The exclusive-target rule must be maintained.

For the current project scope, explicit target foreign keys are preferred over a flexible but unenforced polymorphic reference.

## 7.5 Append-Only Policy

Audit records must not be updated or deleted through normal application operations.

Corrections are represented by additional audit events.

The actor user and target entities use RESTRICT deletion behavior to preserve historical accountability.

---

# 8. Referential Integrity and ON DELETE Policy

| Parent | Child FK | Policy | Reason |
|---|---|---|---|
| `data_sources` | `import_batches.data_source_id` | RESTRICT | Preserve import lineage |
| `metropolitan_regions` | `administrative_jurisdictions.metropolitan_region_id` | RESTRICT | Preserve geographic hierarchy |
| `metropolitan_regions` | `localities.metropolitan_region_id` | RESTRICT | Preserve regional classification |
| `administrative_jurisdictions` | `localities.administrative_jurisdiction_id` | RESTRICT | Preserve authority assignment |
| `localities` | `societies.locality_id` | RESTRICT | Preserve society classification |
| `localities` | `properties.locality_id` | RESTRICT | Preserve property location history |
| `localities` | `nearby_places.locality_id` | SET NULL | Nearby place can remain useful independently |
| `localities` | `price_records.locality_id` | RESTRICT | Preserve historical analytics |
| `societies` | `society_source_references.society_id` | RESTRICT | Preserve source-reference history |
| `societies` | `properties.society_id` | RESTRICT | Preserve property association |
| `societies` | `saved_societies.society_id` | CASCADE | Bookmark has no independent value |
| `societies` | `price_records.society_id` | RESTRICT | Preserve historical society association |
| `data_sources` | `society_source_references.data_source_id` | RESTRICT | Preserve source provenance |
| `data_sources` | `nearby_places.data_source_id` | RESTRICT | Preserve place provenance |
| `data_sources` | `properties.data_source_id` | RESTRICT | Preserve listing provenance |
| `data_sources` | `price_records.data_source_id` | RESTRICT | Preserve analytics provenance |
| `import_batches` | Imported record batch FKs | RESTRICT | Preserve import history |
| `users` | `saved_societies.user_id` | CASCADE | User bookmarks are dependent |
| `users` | `saved_properties.user_id` | CASCADE | User bookmarks are dependent |
| `properties` | `saved_properties.property_id` | CASCADE | Property bookmark is dependent |
| `properties` | `property_contacts.property_id` | CASCADE | Contact data belongs to property |
| `properties` | `listing_reports.property_id` | RESTRICT | Preserve reports |
| `users` | `properties.submitted_by_user_id` | RESTRICT | Preserve submitter attribution |
| `users` | `properties.reviewed_by_user_id` | RESTRICT | Preserve reviewer accountability |
| `users` | `listing_reports.reporter_user_id` | RESTRICT | Preserve report attribution |
| `users` | `moderation_audit_logs.actor_user_id` | RESTRICT | Preserve audit actor |
| Audit targets | `moderation_audit_logs` target FKs | RESTRICT | Preserve audit evidence |
| `properties` | `property_amenities.property_id` | CASCADE | Association is property-dependent |
| `amenities` | `property_amenities.amenity_id` | RESTRICT | Preserve catalogue meaning |

## 8.1 Deletion Principles

1. Use RESTRICT for historical, provenance, governance, and geographic reference records.
2. Use CASCADE only for genuinely dependent records without independent historical value.
3. Use SET NULL only where the child remains meaningful without the optional relationship.
4. Prefer archive/deactivate/anonymize operations over physical deletion.
5. Do not cascade-delete source references, price history, listing reports, or audit history.

---

# 9. Provenance and Import-Batch Integrity

## 9.1 Source Versus Batch

`data_sources` represents the origin of information.

`import_batches` represents one particular retrieval or import operation.

One source can have multiple batches.

A batch belongs to exactly one source.

## 9.2 Exact Import-Batch Foreign Keys

The logical model defines these optional batch references:

| Child relation | Batch FK | Source FK | Requirement |
|---|---|---|---|
| `society_source_references` | `import_batch_id` | `data_source_id` | Batch optional; if supplied, source must match |
| `nearby_places` | `import_batch_id` | `data_source_id` | Batch optional; if supplied, source must match |
| `properties` | `import_batch_id` | `data_source_id` | Batch optional; if supplied, source must match |
| `price_records` | `import_batch_id` | `data_source_id` | Batch optional; if supplied, source must match |

`import_batches` itself has the mandatory `data_source_id` foreign key.

## 9.3 Records Without Import Batches

A direct user submission does not require an import batch.

Examples:

- A user submits a property directly through the application.
- An administrator enters a manually verified society.
- An individual source reference is entered without a formal dataset import.

The record still needs an identifiable `data_source_id`.

## 9.4 Provenance Consistency

Where a child row has both `data_source_id` and `import_batch_id`, the batch must belong to that same source.

This must be enforced through a suitable composite foreign-key or equivalent database constraint in the physical model.

The application must not be the only mechanism protecting this relationship.

---

# 10. Privacy, Security, and Retention Rules

## 10.1 User Data

- Passwords are stored only as secure password hashes.
- Passwords must never be stored in plaintext.
- Email addresses must be normalized for uniqueness.
- User roles must be controlled and authorization must be enforced server-side.
- Deactivated or suspended accounts must not authenticate normally.

## 10.2 Anonymization

The account state vocabulary includes `ANONYMIZED`.

Anonymization must:

- Remove or replace personal email information.
- Remove or replace identifying display-name information.
- Retain the internal user ID where historical foreign keys require it.
- Preserve property attribution, reports, and moderation history without unnecessarily retaining identity.
- Avoid cascading deletion of dependent historical records.
- Ensure the anonymized email value cannot collide with another account's unique email.

Anonymization is not the same as deactivation. Deactivation disables an account; anonymization removes or replaces identifying information.

## 10.3 Property Contact Data

Private contact information is stored separately in `property_contacts`.

Public listing APIs must not serialize contact fields by default.

Access to private contacts requires:

- Authenticated access.
- Authorization based on the business operation.
- Explicit service-layer retrieval.
- Appropriate audit logging.
- Data minimization and retention rules.

## 10.4 Listing Reports

Only authenticated users can submit listing reports in the MVP.

`reporter_user_id` is mandatory.

Anonymous reporting is deferred. Do not weaken the mandatory FK to support a hypothetical future feature.

## 10.5 Moderation

- New user-submitted properties begin in `PENDING_REVIEW`.
- Only approved listings are eligible for public discovery.
- Moderation actions create audit records.
- Audit history is append-only from the application's perspective.
- Audit actors and targets are protected from physical deletion while referenced.

## 10.6 Sample Data

- Sample property records must have `is_sample_data = TRUE`.
- Sample price records must have `is_sample_data = TRUE`.
- Default market analytics exclude sample records.
- APIs and reports must not present sample observations as verified real-world market information.

---

# 11. Geographic and Measurement Conventions

## 11.1 Geographic Hierarchy

Keep these as separate relations:

- `metropolitan_regions`
- `administrative_jurisdictions`
- `localities`

The locality has a mandatory metropolitan-region reference and an optional verified primary-jurisdiction reference.

Do not store the entire hierarchy as free-text fields on a property.

## 11.2 Coordinate Convention

- CRS: WGS84.
- SRID: 4326.
- Coordinate order: longitude, latitude.
- Coordinates may be approximate or verified.
- Unknown coordinates must not be fabricated.
- A representative point and a boundary are separate pieces of information.

## 11.3 Distance Semantics

For distance-based queries, use geography-aware calculations when the intended result is a real-world distance.

A raw geometry distance in SRID 4326 is expressed in angular units, not metres.

The physical model and geospatial query design will define the appropriate PostGIS types and expressions.

## 11.4 Units and Currency

| Domain | Convention |
|---|---|
| Currency | INR |
| Rent | Monthly rent |
| Sale price | Total sale price |
| Area | Square feet |
| Distance | Kilometres for user-facing output |
| Stored geographic coordinates | WGS84 longitude/latitude |

---

# 12. Functional Dependencies Summary

The following dependencies describe the intended logical relationships.

| Relation | Functional dependency |
|---|---|
| `data_sources` | `id -> source_code, source_name, source_type, licence, ...` |
| `data_sources` | `source_code -> id, source_name, source_type, ...` |
| `import_batches` | `id -> data_source_id, batch_identifier, retrieval_date, ...` |
| `import_batches` | `(data_source_id, batch_identifier) -> id, retrieval_date, ...` |
| `metropolitan_regions` | `id -> region_code, region_name, ...` |
| `administrative_jurisdictions` | `id -> metropolitan_region_id, jurisdiction_code, jurisdiction_name, ...` |
| `administrative_jurisdictions` | `(metropolitan_region_id, jurisdiction_code) -> id, jurisdiction_name, ...` |
| `localities` | `id -> metropolitan_region_id, locality_code, locality_name, ...` |
| `localities` | `(metropolitan_region_id, locality_code) -> id, locality_name, ...` |
| `societies` | `id -> locality_id, society_name, location, ...` |
| `society_source_references` | `(data_source_id, external_feature_type, external_id) -> society_id, import_batch_id, ...` |
| `users` | `id -> normalized_email, role, account_status, ...` |
| `users` | `normalized_email -> id, role, account_status, ...` |
| `saved_societies` | `(user_id, society_id) -> created_at, note` |
| `saved_properties` | `(user_id, property_id) -> created_at, note` |
| `amenities` | `id -> code, name, ...` |
| `amenities` | `code -> id, name, ...` |
| `property_amenities` | `(property_id, amenity_id) -> verification_status, created_at` |
| `property_contacts` | `property_id -> contact_name, contact_phone, contact_email, ...` |
| `properties` | `id -> locality_id, society_id, data_source_id, rent, area, status, ...` |
| `listing_reports` | `id -> property_id, reporter_user_id, reason_category, report_status, ...` |
| `moderation_audit_logs` | `id -> actor_user_id, exactly_one_target, previous_status, new_status, ...` |
| `price_records` | `id -> locality_id, society_id, data_source_id, record_type, price_inr, observed_at, ...` |

The surrogate primary key does not remove candidate-key or alternate-key uniqueness requirements.

---

# 13. Important Design Decisions and Rationale

## 13.1 Amenities: Normalized Relations Instead of JSONB

**Decision:** Use `amenities` and `property_amenities`.

Reasons:

- Amenity values are controlled.
- Referential integrity is useful.
- Filtering by amenity is a core search operation.
- Duplicate associations can be prevented.
- Individual amenities can be verified and managed.

JSONB may be useful for flexible metadata in a future feature, but it is not the primary representation for the core amenity relationship.

## 13.2 Locality and Jurisdiction

**Decision:** Keep region, jurisdiction, and locality separate.

A locality must reference a metropolitan region.

Its primary jurisdiction reference is optional until verified.

This prevents duplicated authority descriptions and avoids forcing an unverified administrative assignment.

## 13.3 Carpet Area

**Decision:** Store a nullable numeric area plus an explicit information status.

Invariant:

- KNOWN requires a positive area.
- UNKNOWN requires NULL area.

Do not use zero for an unknown measurement.

## 13.4 ENUM Versus VARCHAR with CHECK

**Decision:** Prefer `VARCHAR` plus a database `CHECK` constraint for the initial controlled vocabularies.

Reasons:

- Values are visible in ordinary schema definitions.
- Adding a value does not require managing a PostgreSQL enum type lifecycle.
- Constraints remain explicit.
- Application and database vocabularies can be compared easily.

A PostgreSQL ENUM may be considered later if the vocabulary is demonstrably stable and its migration behavior is acceptable.

Regardless of the physical type, the allowed values must be enforced by the database and validated by the application.

## 13.5 1 RK and Studio Versus BHK

**Decision:** Keep room configuration separate from the numeric BHK count.

Examples:

| Room configuration | `bhk` |
|---|---:|
| BHK | Positive integer |
| RK | NULL |
| STUDIO | NULL |
| SHARED_ROOM | NULL |
| PG | NULL |
| OTHER | NULL unless a future rule defines otherwise |

A 1 RK is not equivalent to 1 BHK.

Do not encode RK or Studio as BHK = 0.

## 13.6 Society Source References

**Decision:** Preserve external source identity separately from internal society identity.

Use the composite source identity:

`(data_source_id, external_feature_type, external_id)`

Do not cascade-delete source references when a society is removed. Physical deletion is restricted while references exist.

## 13.7 Authenticated Listing Reports

**Decision:** `listing_reports.reporter_user_id` is NOT NULL.

Only registered users can report a listing in the MVP.

Anonymous reporting is a future feature requiring a separately reviewed abuse-prevention and retention model.

## 13.8 Moderation Audit Targets

**Decision:** Replace the conceptual polymorphic `target_type`/`target_id` pair with explicit nullable target FKs and an exactly-one-target constraint.

This prioritizes database-enforced referential integrity over unrestricted target extensibility.

## 13.9 Price Observation Timestamp

**Decision:** Use `observed_at NOT NULL` as the canonical source observation time.

Use `created_at` to record when SocietyScope stored the record.

Do not invent observation dates or substitute database insertion time for a missing source observation time.

## 13.10 Society Deletion

**Decision:** `societies -> society_source_references` uses RESTRICT.

The system must preserve provenance history. Society records should be archived or deactivated rather than physically deleted while source references exist.

---

# 14. Dependency Order for Physical Schema Creation

The following is a recommended dependency order for future migrations. It is not SQL.

1. `data_sources`
2. `metropolitan_regions`
3. `administrative_jurisdictions`
4. `localities`
5. `import_batches`
6. `societies`
7. `society_source_references`
8. `nearby_places`
9. `users`
10. `amenities`
11. `properties`
12. `property_contacts`
13. `saved_societies`
14. `saved_properties`
15. `property_amenities`
16. `listing_reports`
17. `moderation_audit_logs`
18. `price_records`

This order ensures that referenced parent relations exist before dependent relations are created.

Migration ordering may be adjusted when a concrete FK or constraint requires it, but circular dependencies should be avoided.

---

# 15. Physical Design Preparation – Deferred Decisions

The following decisions belong to Tasks 2.3–2.4 and must not be implemented prematurely in this logical document.

## 15.1 PostgreSQL Types

Physical design will select suitable types for:

- Internal IDs.
- Currency and numeric measurements.
- Timestamps and time zones.
- Boolean values.
- Controlled vocabularies.
- Text and descriptions.
- Checksums and external IDs.

## 15.2 PostGIS Types

Physical design will determine:

- `geometry` versus `geography` usage.
- Point and polygon types.
- SRID enforcement.
- GiST spatial indexes.
- Validity checks for polygons.
- Spatial query patterns.

The project convention remains WGS84 SRID 4326.

## 15.3 Indexes

Expected index categories include:

- Primary-key indexes.
- Candidate-key and unique indexes.
- Foreign-key lookup indexes.
- Partial unique indexes for optional external identities.
- Spatial GiST indexes.
- Search indexes justified by actual query requirements.

Do not create indexes indiscriminately. Index design must consider query patterns and write overhead.

## 15.4 Flyway

Flyway will own schema evolution.

Hibernate must use:

`ddl-auto: validate`

Do not use `ddl-auto: update` as the schema migration mechanism.

---

# 16. Logical Model Review Checklist

## 16.1 Normalization

- [x] Repeating amenity values are normalized.
- [x] Bookmark relationships use associative relations.
- [x] Society source references are represented separately.
- [x] Geography is separated into region, jurisdiction, and locality.
- [x] Source metadata is not duplicated across dependent records.
- [x] No multi-value comma-separated relationship columns are required.

## 16.2 Keys and Relationships

- [x] Core relations have internal primary keys.
- [x] Candidate keys are documented.
- [x] Foreign-key relationships are documented.
- [x] Optional relationships are distinguished from mandatory ones.
- [x] External source identity is source-specific.
- [x] Import-batch relationships are explicitly identified.

## 16.3 Controlled Vocabularies

- [x] `source_type` includes the five agreed values.
- [x] `jurisdiction_type` includes `PLANNING_AUTHORITY`.
- [x] `account_status` includes `ANONYMIZED`.
- [x] Property, room, verification, report, and import statuses are documented.

## 16.4 Cross-Column Invariants

- [x] Locality and jurisdiction must belong to the same metropolitan region.
- [x] Import batch and data source must match.
- [x] Carpet area value and status must agree.
- [x] BHK and room configuration must agree.
- [x] Exactly one moderation audit target must be populated.
- [x] Price observations require a valid `observed_at`.
- [x] Sample data is explicitly marked.

## 16.5 Governance and Security

- [x] Listing reports require an authenticated user.
- [x] `reporter_user_id` is NOT NULL.
- [x] Society source references use RESTRICT deletion.
- [x] User history is preserved through deactivation/anonymization.
- [x] Private property contacts are separated.
- [x] Audit records are append-only from the application's perspective.
- [x] Provenance history is preserved.

## 16.6 Deferred Physical Work

- [x] No `CREATE TABLE` DDL is included.
- [x] No Flyway migration is included.
- [x] PostgreSQL/PostGIS types are deferred.
- [x] Physical indexes are deferred.
- [x] Physical constraints and migration scripts are deferred to later tasks.

---

# 17. Task 2.2 Completion Conditions

The logical model is accepted when:

- The conceptual ER model and logical relations use consistent entity names and relationships.
- All relations have documented primary keys and candidate keys.
- All foreign keys and nullability decisions are documented.
- 1NF, 2NF, and 3NF decisions are justified.
- Amenities are represented through normalized relations.
- Controlled vocabularies are consistent across both design documents.
- Cross-column invariants are documented.
- Provenance and import-batch references are explicit.
- Listing reports require an authenticated reporter.
- Moderation audit targets have a referential-integrity strategy.
- Society source-reference deletion is restricted.
- Price observations use `observed_at NOT NULL`, separate from `created_at`.
- Privacy, anonymization, and retention rules are documented.
- No physical SQL schema or Flyway migration has been generated prematurely.

**Next task:** Task 2.3 – PostgreSQL/PostGIS Physical Schema Design.

The next task may translate this accepted logical design into PostgreSQL types, constraints, indexes, and Flyway migrations. Physical implementation must preserve the decisions documented here.