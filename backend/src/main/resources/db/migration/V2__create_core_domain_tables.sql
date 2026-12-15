
-- ============================================================
-- SocietyScope
-- V2: Create Core Domain Tables
-- PostgreSQL 16 + PostGIS 3.4
--
-- Creates all 18 core domain tables in dependency order.
-- Flyway owns schema evolution.
-- Hibernate must use ddl-auto: validate.
-- ============================================================


-- ============================================================
-- 1. DATA SOURCES
-- ============================================================

CREATE TABLE data_sources (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    source_code VARCHAR(50) NOT NULL,
    source_name VARCHAR(150) NOT NULL,
    source_type VARCHAR(40) NOT NULL,

    source_url TEXT,
    licence_name VARCHAR(100),
    attribution_text TEXT,

    is_active BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_data_sources_source_code
        UNIQUE (source_code),

    CONSTRAINT ck_data_sources_source_type
        CHECK (
            source_type IN (
                'OPENSTREETMAP',
                'OFFICIAL_GOVERNMENT_DATA',
                'AUTHORIZED_PROVIDER',
                'USER_SUBMISSION',
                'ADMIN_ENTRY'
            )
        )
);


-- ============================================================
-- 2. IMPORT BATCHES
-- ============================================================

CREATE TABLE import_batches (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    data_source_id BIGINT NOT NULL,
    batch_identifier VARCHAR(100) NOT NULL,

    retrieval_date TIMESTAMPTZ NOT NULL,
    dataset_version VARCHAR(100),
    checksum VARCHAR(128),

    import_status VARCHAR(30) NOT NULL,

    record_count BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_import_batches_data_source
        FOREIGN KEY (data_source_id)
        REFERENCES data_sources(id)
        ON DELETE RESTRICT,

    CONSTRAINT uq_import_batches_source_identifier
        UNIQUE (data_source_id, batch_identifier),

    -- Required as a referenced key for composite FKs.
    CONSTRAINT uq_import_batches_id_source
        UNIQUE (id, data_source_id),

    CONSTRAINT ck_import_batches_status
        CHECK (
            import_status IN (
                'PENDING',
                'RUNNING',
                'COMPLETED',
                'FAILED',
                'PARTIALLY_COMPLETED'
            )
        ),

    CONSTRAINT ck_import_batches_record_count
        CHECK (record_count >= 0)
);


-- ============================================================
-- 3. METROPOLITAN REGIONS
-- ============================================================

CREATE TABLE metropolitan_regions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    region_code VARCHAR(50) NOT NULL,
    region_name VARCHAR(150) NOT NULL,

    state_name VARCHAR(100) NOT NULL,

    country_code CHAR(2) NOT NULL,
    country_name VARCHAR(100) NOT NULL,

    boundary geometry(MultiPolygon, 4326),

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_metropolitan_regions_region_code
        UNIQUE (region_code),

    CONSTRAINT ck_metropolitan_regions_boundary_valid
        CHECK (
            boundary IS NULL
            OR ST_IsValid(boundary)
        )
);


-- ============================================================
-- 4. ADMINISTRATIVE JURISDICTIONS
-- ============================================================

CREATE TABLE administrative_jurisdictions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    metropolitan_region_id BIGINT NOT NULL,

    jurisdiction_code VARCHAR(50) NOT NULL,
    jurisdiction_name VARCHAR(150) NOT NULL,
    jurisdiction_type VARCHAR(40) NOT NULL,

    boundary geometry(MultiPolygon, 4326),

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_administrative_jurisdictions_region
        FOREIGN KEY (metropolitan_region_id)
        REFERENCES metropolitan_regions(id)
        ON DELETE RESTRICT,

    CONSTRAINT uq_administrative_jurisdictions_region_code
        UNIQUE (metropolitan_region_id, jurisdiction_code),

    -- Required by the composite FK in localities.
    CONSTRAINT uq_administrative_jurisdictions_id_region
        UNIQUE (id, metropolitan_region_id),

    CONSTRAINT ck_administrative_jurisdictions_type
        CHECK (
            jurisdiction_type IN (
                'MUNICIPAL_CORPORATION',
                'MUNICIPAL_COUNCIL',
                'PLANNING_AUTHORITY',
                'GRAM_PANCHAYAT',
                'OTHER'
            )
        ),

    CONSTRAINT ck_administrative_jurisdictions_boundary_valid
        CHECK (
            boundary IS NULL
            OR ST_IsValid(boundary)
        )
);


-- ============================================================
-- 5. LOCALITIES
-- ============================================================

CREATE TABLE localities (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    metropolitan_region_id BIGINT NOT NULL,
    administrative_jurisdiction_id BIGINT,

    locality_code VARCHAR(50) NOT NULL,
    locality_name VARCHAR(150) NOT NULL,

    centroid geometry(Point, 4326),
    boundary geometry(MultiPolygon, 4326),

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_localities_region
        FOREIGN KEY (metropolitan_region_id)
        REFERENCES metropolitan_regions(id)
        ON DELETE RESTRICT,

    -- MATCH SIMPLE allows administrative_jurisdiction_id
    -- to be NULL while metropolitan_region_id remains mandatory.
    -- When populated, the jurisdiction must belong to this region.
    CONSTRAINT fk_localities_jurisdiction_region
        FOREIGN KEY (
            administrative_jurisdiction_id,
            metropolitan_region_id
        )
        REFERENCES administrative_jurisdictions (
            id,
            metropolitan_region_id
        )
        MATCH SIMPLE
        ON DELETE RESTRICT,

    CONSTRAINT uq_localities_region_code
        UNIQUE (metropolitan_region_id, locality_code),

    CONSTRAINT ck_localities_boundary_valid
        CHECK (
            boundary IS NULL
            OR ST_IsValid(boundary)
        )
);


-- ============================================================
-- 6. USERS
-- ============================================================

CREATE TABLE users (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    full_name VARCHAR(150),

    email_normalized VARCHAR(254) NOT NULL,

    password_hash VARCHAR(255),
    phone_number VARCHAR(20),

    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',

    email_verified_at TIMESTAMPTZ,
    anonymized_at TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_users_email_normalized
        UNIQUE (email_normalized),

    CONSTRAINT ck_users_email_normalized
        CHECK (
            email_normalized = LOWER(BTRIM(email_normalized))
            AND email_normalized <> ''
        ),

    CONSTRAINT ck_users_role
        CHECK (
            role IN (
                'USER',
                'MODERATOR',
                'ADMIN'
            )
        ),

    CONSTRAINT ck_users_account_status
        CHECK (
            account_status IN (
                'ACTIVE',
                'DEACTIVATED',
                'SUSPENDED',
                'ANONYMIZED'
            )
        ),

    -- An anonymized account must retain its internal ID
    -- but must not retain its personal name, phone or credentials.
    -- email_normalized remains NOT NULL and unique; the
    -- anonymization service must replace it with a unique,
    -- non-identifying value.
    CONSTRAINT ck_users_anonymized_consistency
        CHECK (
            account_status <> 'ANONYMIZED'
            OR (
                anonymized_at IS NOT NULL
                AND password_hash IS NULL
                AND full_name IS NULL
                AND phone_number IS NULL
            )
        )
);


-- ============================================================
-- 7. AMENITIES
-- ============================================================

CREATE TABLE amenities (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    amenity_code VARCHAR(50) NOT NULL,
    amenity_name VARCHAR(100) NOT NULL,

    category VARCHAR(50) NOT NULL,
    description TEXT,

    is_active BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_amenities_amenity_code
        UNIQUE (amenity_code)
);


-- ============================================================
-- 8. SOCIETIES
-- ============================================================

CREATE TABLE societies (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    locality_id BIGINT NOT NULL,

    society_name VARCHAR(200) NOT NULL,

    location geometry(Point, 4326),
    boundary geometry(MultiPolygon, 4326),

    coordinate_accuracy_m NUMERIC(10,2),

    verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_societies_locality
        FOREIGN KEY (locality_id)
        REFERENCES localities(id)
        ON DELETE RESTRICT,

    -- Required as the referenced key for the property
    -- society/locality composite foreign key.
    CONSTRAINT uq_societies_id_locality
        UNIQUE (id, locality_id),

    CONSTRAINT ck_societies_coordinate_accuracy
        CHECK (
            coordinate_accuracy_m IS NULL
            OR coordinate_accuracy_m >= 0
        ),

    CONSTRAINT ck_societies_verification_status
        CHECK (
            verification_status IN (
                'PENDING',
                'VERIFIED',
                'REJECTED',
                'UNVERIFIED'
            )
        ),

    CONSTRAINT ck_societies_boundary_valid
        CHECK (
            boundary IS NULL
            OR ST_IsValid(boundary)
        )
);


-- ============================================================
-- 9. SOCIETY SOURCE REFERENCES
-- ============================================================

CREATE TABLE society_source_references (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    society_id BIGINT NOT NULL,
    data_source_id BIGINT NOT NULL,
    import_batch_id BIGINT,

    external_feature_type VARCHAR(50) NOT NULL,
    external_id VARCHAR(255) NOT NULL,

    observed_at TIMESTAMPTZ NOT NULL,

    reference_status VARCHAR(30) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_society_source_references_society
        FOREIGN KEY (society_id)
        REFERENCES societies(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_society_source_references_data_source
        FOREIGN KEY (data_source_id)
        REFERENCES data_sources(id)
        ON DELETE RESTRICT,

    -- A supplied import batch must belong to the same source.
    -- If import_batch_id is NULL, MATCH SIMPLE skips this FK.
    CONSTRAINT fk_society_source_references_batch_source
        FOREIGN KEY (import_batch_id, data_source_id)
        REFERENCES import_batches(id, data_source_id)
        MATCH SIMPLE
        ON DELETE RESTRICT,

    CONSTRAINT uq_society_source_identity
        UNIQUE (
            data_source_id,
            external_feature_type,
            external_id
        ),

    CONSTRAINT ck_society_source_references_status
        CHECK (
            reference_status IN (
                'ACTIVE',
                'SUPERSEDED',
                'REVOKED'
            )
        )
);


-- ============================================================
-- 10. NEARBY PLACES
-- ============================================================

CREATE TABLE nearby_places (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    locality_id BIGINT,

    data_source_id BIGINT NOT NULL,
    import_batch_id BIGINT,

    external_feature_type VARCHAR(50),
    external_id VARCHAR(255),

    place_name VARCHAR(200) NOT NULL,
    place_category VARCHAR(50) NOT NULL,

    location geometry(Point, 4326),
    boundary geometry(MultiPolygon, 4326),

    verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_nearby_places_locality
        FOREIGN KEY (locality_id)
        REFERENCES localities(id)
        ON DELETE SET NULL,

    CONSTRAINT fk_nearby_places_data_source
        FOREIGN KEY (data_source_id)
        REFERENCES data_sources(id)
        ON DELETE RESTRICT,

    -- A supplied import batch must belong to the same source.
    CONSTRAINT fk_nearby_places_batch_source
        FOREIGN KEY (import_batch_id, data_source_id)
        REFERENCES import_batches(id, data_source_id)
        MATCH SIMPLE
        ON DELETE RESTRICT,

    CONSTRAINT ck_nearby_places_external_identity
        CHECK (
            (
                external_feature_type IS NULL
                AND external_id IS NULL
            )
            OR
            (
                external_feature_type IS NOT NULL
                AND BTRIM(external_feature_type) <> ''
                AND external_id IS NOT NULL
                AND BTRIM(external_id) <> ''
            )
        ),

    CONSTRAINT ck_nearby_places_verification_status
        CHECK (
            verification_status IN (
                'PENDING',
                'VERIFIED',
                'REJECTED',
                'UNVERIFIED'
            )
        ),

    CONSTRAINT ck_nearby_places_boundary_valid
        CHECK (
            boundary IS NULL
            OR ST_IsValid(boundary)
        )
);


-- ============================================================
-- 11. PROPERTIES
-- ============================================================

CREATE TABLE properties (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    locality_id BIGINT NOT NULL,
    society_id BIGINT,

    data_source_id BIGINT NOT NULL,
    import_batch_id BIGINT,

    submitted_by_user_id BIGINT,
    reviewed_by_user_id BIGINT,

    property_title VARCHAR(200) NOT NULL,
    listing_reference VARCHAR(100),

    property_type VARCHAR(30) NOT NULL,

    room_configuration VARCHAR(30) NOT NULL,
    bhk SMALLINT,

    carpet_area_status VARCHAR(20) NOT NULL,
    carpet_area_sqft NUMERIC(10,2),

    monthly_rent_inr NUMERIC(12,2),

    furnishing_status VARCHAR(30),
    tenant_preference VARCHAR(30),

    description TEXT,

    location geometry(Point, 4326),
    coordinate_accuracy_m NUMERIC(10,2),

    listing_status VARCHAR(30) NOT NULL DEFAULT 'PENDING_REVIEW',

    is_sample_data BOOLEAN NOT NULL DEFAULT FALSE,

    published_at TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_properties_locality
        FOREIGN KEY (locality_id)
        REFERENCES localities(id)
        ON DELETE RESTRICT,

    -- Ensures the assigned society belongs to this locality.
    -- A NULL society_id allows independent properties.
    CONSTRAINT fk_properties_society_locality
        FOREIGN KEY (society_id, locality_id)
        REFERENCES societies(id, locality_id)
        MATCH SIMPLE
        ON DELETE RESTRICT,

    CONSTRAINT fk_properties_data_source
        FOREIGN KEY (data_source_id)
        REFERENCES data_sources(id)
        ON DELETE RESTRICT,

    -- Ensures an assigned batch belongs to the assigned source.
    -- A NULL import_batch_id allows non-batch submissions.
    CONSTRAINT fk_properties_batch_source
        FOREIGN KEY (import_batch_id, data_source_id)
        REFERENCES import_batches(id, data_source_id)
        MATCH SIMPLE
        ON DELETE RESTRICT,

    CONSTRAINT fk_properties_submitted_by_user
        FOREIGN KEY (submitted_by_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_properties_reviewed_by_user
        FOREIGN KEY (reviewed_by_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT ck_properties_property_type
        CHECK (
            property_type IN (
                'APARTMENT',
                'INDEPENDENT_HOUSE',
                'VILLA',
                'PENTHOUSE',
                'OTHER'
            )
        ),

    CONSTRAINT ck_properties_room_configuration
        CHECK (
            room_configuration IN (
                'BHK',
                'RK',
                'STUDIO',
                'SHARED_ROOM',
                'PG',
                'OTHER'
            )
        ),

    CONSTRAINT ck_properties_bhk_consistency
        CHECK (
            (
                room_configuration = 'BHK'
                AND bhk IS NOT NULL
                AND bhk > 0
            )
            OR
            (
                room_configuration <> 'BHK'
                AND bhk IS NULL
            )
        ),

    CONSTRAINT ck_properties_carpet_area_status
        CHECK (
            carpet_area_status IN (
                'KNOWN',
                'UNKNOWN'
            )
        ),

    CONSTRAINT ck_properties_carpet_area_consistency
        CHECK (
            (
                carpet_area_status = 'KNOWN'
                AND carpet_area_sqft IS NOT NULL
                AND carpet_area_sqft > 0
            )
            OR
            (
                carpet_area_status = 'UNKNOWN'
                AND carpet_area_sqft IS NULL
            )
        ),

    CONSTRAINT ck_properties_rent_positive
        CHECK (
            monthly_rent_inr IS NULL
            OR monthly_rent_inr > 0
        ),

    CONSTRAINT ck_properties_coordinate_accuracy
        CHECK (
            coordinate_accuracy_m IS NULL
            OR coordinate_accuracy_m >= 0
        ),

    CONSTRAINT ck_properties_listing_status
        CHECK (
            listing_status IN (
                'PENDING_REVIEW',
                'APPROVED',
                'REJECTED',
                'ARCHIVED'
            )
        ),

    CONSTRAINT ck_properties_furnishing_status
        CHECK (
            furnishing_status IS NULL
            OR furnishing_status IN (
                'FURNISHED',
                'SEMI_FURNISHED',
                'UNFURNISHED',
                'UNKNOWN'
            )
        ),

    CONSTRAINT ck_properties_tenant_preference
        CHECK (
            tenant_preference IS NULL
            OR tenant_preference IN (
                'FAMILY',
                'BACHELOR',
                'ANY',
                'OTHER'
            )
        ),

    -- Approved listings must have rent and a usable location.
    CONSTRAINT ck_properties_approved_requirements
        CHECK (
            listing_status <> 'APPROVED'
            OR (
                monthly_rent_inr IS NOT NULL
                AND location IS NOT NULL
            )
        )
);


-- ============================================================
-- 12. PROPERTY CONTACTS
-- ============================================================

CREATE TABLE property_contacts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    property_id BIGINT NOT NULL,

    contact_name VARCHAR(150) NOT NULL,
    phone_number VARCHAR(20),
    email VARCHAR(254),

    preferred_contact_method VARCHAR(20) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_property_contacts_property
        FOREIGN KEY (property_id)
        REFERENCES properties(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_property_contacts_property
        UNIQUE (property_id),

    CONSTRAINT ck_property_contacts_preferred_method
        CHECK (
            preferred_contact_method IN (
                'PHONE',
                'EMAIL',
                'EITHER'
            )
        )
);


-- ============================================================
-- 13. PROPERTY AMENITIES
-- ============================================================

CREATE TABLE property_amenities (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    property_id BIGINT NOT NULL,
    amenity_id BIGINT NOT NULL,

    verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_property_amenities_property
        FOREIGN KEY (property_id)
        REFERENCES properties(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_property_amenities_amenity
        FOREIGN KEY (amenity_id)
        REFERENCES amenities(id)
        ON DELETE RESTRICT,

    CONSTRAINT uq_property_amenities_pair
        UNIQUE (property_id, amenity_id),

    CONSTRAINT ck_property_amenities_verification_status
        CHECK (
            verification_status IN (
                'PENDING',
                'VERIFIED',
                'REJECTED',
                'UNVERIFIED'
            )
        )
);


-- ============================================================
-- 14. SAVED SOCIETIES
-- ============================================================

CREATE TABLE saved_societies (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    user_id BIGINT NOT NULL,
    society_id BIGINT NOT NULL,

    note VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_saved_societies_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_saved_societies_society
        FOREIGN KEY (society_id)
        REFERENCES societies(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_saved_societies_user_society
        UNIQUE (user_id, society_id)
);


-- ============================================================
-- 15. SAVED PROPERTIES
-- ============================================================

CREATE TABLE saved_properties (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    user_id BIGINT NOT NULL,
    property_id BIGINT NOT NULL,

    note VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_saved_properties_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_saved_properties_property
        FOREIGN KEY (property_id)
        REFERENCES properties(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_saved_properties_user_property
        UNIQUE (user_id, property_id)
);


-- ============================================================
-- 16. LISTING REPORTS
-- ============================================================

CREATE TABLE listing_reports (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    property_id BIGINT NOT NULL,
    reporter_user_id BIGINT NOT NULL,

    report_reason VARCHAR(50) NOT NULL,
    description TEXT,

    report_status VARCHAR(30) NOT NULL DEFAULT 'OPEN',

    reviewed_by_user_id BIGINT,
    reviewed_at TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_listing_reports_property
        FOREIGN KEY (property_id)
        REFERENCES properties(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_listing_reports_reporter
        FOREIGN KEY (reporter_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_listing_reports_reviewer
        FOREIGN KEY (reviewed_by_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT ck_listing_reports_status
        CHECK (
            report_status IN (
                'OPEN',
                'UNDER_REVIEW',
                'RESOLVED',
                'REJECTED',
                'CLOSED'
            )
        ),

    CONSTRAINT ck_listing_reports_reason
        CHECK (
            report_reason IN (
                'INCORRECT_INFORMATION',
                'DUPLICATE_LISTING',
                'FAKE_LISTING',
                'UNAVAILABLE_PROPERTY',
                'INAPPROPRIATE_CONTENT',
                'OTHER'
            )
        )
);


-- ============================================================
-- 17. MODERATION AUDIT LOGS
-- ============================================================

CREATE TABLE moderation_audit_logs (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    actor_user_id BIGINT NOT NULL,

    property_id BIGINT,
    listing_report_id BIGINT,
    society_id BIGINT,
    nearby_place_id BIGINT,

    action VARCHAR(50) NOT NULL,
    reason TEXT,

    old_status VARCHAR(30),
    new_status VARCHAR(30),

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_moderation_audit_logs_actor
        FOREIGN KEY (actor_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_moderation_audit_logs_property
        FOREIGN KEY (property_id)
        REFERENCES properties(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_moderation_audit_logs_listing_report
        FOREIGN KEY (listing_report_id)
        REFERENCES listing_reports(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_moderation_audit_logs_society
        FOREIGN KEY (society_id)
        REFERENCES societies(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_moderation_audit_logs_nearby_place
        FOREIGN KEY (nearby_place_id)
        REFERENCES nearby_places(id)
        ON DELETE RESTRICT,

    -- Exactly one target must be specified.
    CONSTRAINT ck_moderation_audit_logs_exactly_one_target
        CHECK (
            num_nonnulls(
                property_id,
                listing_report_id,
                society_id,
                nearby_place_id
            ) = 1
        )
);


-- ============================================================
-- 18. PRICE RECORDS
-- ============================================================

CREATE TABLE price_records (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    locality_id BIGINT NOT NULL,
    society_id BIGINT,

    data_source_id BIGINT NOT NULL,
    import_batch_id BIGINT,

    transaction_type VARCHAR(20) NOT NULL,

    price_inr NUMERIC(12,2) NOT NULL,

    area_status VARCHAR(20) NOT NULL,
    area_sqft NUMERIC(10,2),

    room_configuration VARCHAR(30),
    bhk SMALLINT,

    observed_at TIMESTAMPTZ NOT NULL,

    verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    is_sample_data BOOLEAN NOT NULL DEFAULT FALSE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_price_records_locality
        FOREIGN KEY (locality_id)
        REFERENCES localities(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_price_records_society
        FOREIGN KEY (society_id)
        REFERENCES societies(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_price_records_data_source
        FOREIGN KEY (data_source_id)
        REFERENCES data_sources(id)
        ON DELETE RESTRICT,

    -- A supplied batch must belong to the same data source.
    CONSTRAINT fk_price_records_batch_source
        FOREIGN KEY (import_batch_id, data_source_id)
        REFERENCES import_batches(id, data_source_id)
        MATCH SIMPLE
        ON DELETE RESTRICT,

    CONSTRAINT ck_price_records_transaction_type
        CHECK (
            transaction_type IN (
                'RENT',
                'SALE'
            )
        ),

    CONSTRAINT ck_price_records_price_positive
        CHECK (price_inr > 0),

    CONSTRAINT ck_price_records_area_status
        CHECK (
            area_status IN (
                'KNOWN',
                'UNKNOWN'
            )
        ),

    CONSTRAINT ck_price_records_area_consistency
        CHECK (
            (
                area_status = 'KNOWN'
                AND area_sqft IS NOT NULL
                AND area_sqft > 0
            )
            OR
            (
                area_status = 'UNKNOWN'
                AND area_sqft IS NULL
            )
        ),

    CONSTRAINT ck_price_records_room_configuration
        CHECK (
            room_configuration IS NULL
            OR room_configuration IN (
                'BHK',
                'RK',
                'STUDIO',
                'SHARED_ROOM',
                'PG',
                'OTHER'
            )
        ),

    CONSTRAINT ck_price_records_bhk_consistency
        CHECK (
            (
                room_configuration = 'BHK'
                AND bhk IS NOT NULL
                AND bhk > 0
            )
            OR
            (
                room_configuration IS NOT NULL
                AND room_configuration <> 'BHK'
                AND bhk IS NULL
            )
            OR
            (
                room_configuration IS NULL
                AND bhk IS NULL
            )
        ),

    CONSTRAINT ck_price_records_verification_status
        CHECK (
            verification_status IN (
                'PENDING',
                'VERIFIED',
                'REJECTED',
                'UNVERIFIED'
            )
        )
);


-- ============================================================
-- END OF V2
-- Total tables created: 18
-- Indexes beyond PK/UNIQUE indexes are created in V3.
-- Audit immutability trigger is created in V3.
-- PMR reference data is inserted in V4.
-- ============================================================
