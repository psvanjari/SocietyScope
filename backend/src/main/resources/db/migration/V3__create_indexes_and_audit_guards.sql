
-- ============================================================
-- SocietyScope
-- V3: Create indexes and audit guards
--
-- Database: PostgreSQL 16 + PostGIS 3.4
-- Branch: feat/phase-2-database-design
--
-- Sections:
--   1. Partial unique indexes
--   2. Foreign-key B-tree indexes
--   3. Partial search and analytics indexes
--   4. Geometry GiST indexes
--   5. Geography GiST indexes
--   6. Audit immutability guards
--
-- IMPORTANT:
--   This migration assumes V1 and V2 have been applied.
--   Do not modify this migration after Flyway successfully
--   records it in flyway_schema_history.
-- ============================================================


-- ============================================================
-- SECTION 1: PARTIAL UNIQUE INDEXES
-- ============================================================

-- Prevent duplicate external identities for nearby places.
-- Multiple rows without external identity remain permitted.

CREATE UNIQUE INDEX uq_nearby_places_external_identity
ON nearby_places (
    data_source_id,
    external_feature_type,
    external_id
)
WHERE external_feature_type IS NOT NULL
  AND external_id IS NOT NULL;


-- ============================================================
-- SECTION 2: FOREIGN-KEY B-TREE INDEXES
-- ============================================================

-- ------------------------------------------------------------
-- import_batches
-- ------------------------------------------------------------

CREATE INDEX idx_import_batches_data_source_id
ON import_batches (data_source_id);


-- ------------------------------------------------------------
-- administrative_jurisdictions
-- ------------------------------------------------------------

CREATE INDEX idx_administrative_jurisdictions_region_id
ON administrative_jurisdictions (metropolitan_region_id);


-- ------------------------------------------------------------
-- localities
-- ------------------------------------------------------------

CREATE INDEX idx_localities_region_id
ON localities (metropolitan_region_id);

CREATE INDEX idx_localities_jurisdiction_region
ON localities (
    administrative_jurisdiction_id,
    metropolitan_region_id
);


-- ------------------------------------------------------------
-- societies
-- ------------------------------------------------------------

CREATE INDEX idx_societies_locality_id
ON societies (locality_id);


-- ------------------------------------------------------------
-- society_source_references
-- ------------------------------------------------------------

CREATE INDEX idx_society_source_references_society_id
ON society_source_references (society_id);

CREATE INDEX idx_society_source_references_batch_id
ON society_source_references (import_batch_id);


-- ------------------------------------------------------------
-- nearby_places
-- ------------------------------------------------------------

CREATE INDEX idx_nearby_places_locality_id
ON nearby_places (locality_id);

CREATE INDEX idx_nearby_places_data_source_id
ON nearby_places (data_source_id);

CREATE INDEX idx_nearby_places_import_batch_id
ON nearby_places (import_batch_id);


-- ------------------------------------------------------------
-- properties
-- ------------------------------------------------------------

CREATE INDEX idx_properties_locality_id
ON properties (locality_id);

CREATE INDEX idx_properties_society_id
ON properties (society_id);

CREATE INDEX idx_properties_data_source_id
ON properties (data_source_id);

CREATE INDEX idx_properties_import_batch_id
ON properties (import_batch_id);

CREATE INDEX idx_properties_submitted_by_user_id
ON properties (submitted_by_user_id);

CREATE INDEX idx_properties_reviewed_by_user_id
ON properties (reviewed_by_user_id);


-- ------------------------------------------------------------
-- property_amenities
-- ------------------------------------------------------------

CREATE INDEX idx_property_amenities_amenity_id
ON property_amenities (amenity_id);


-- ------------------------------------------------------------
-- saved_societies
-- ------------------------------------------------------------

CREATE INDEX idx_saved_societies_society_id
ON saved_societies (society_id);


-- ------------------------------------------------------------
-- saved_properties
-- ------------------------------------------------------------

CREATE INDEX idx_saved_properties_property_id
ON saved_properties (property_id);


-- ------------------------------------------------------------
-- listing_reports
-- ------------------------------------------------------------

CREATE INDEX idx_listing_reports_property_id
ON listing_reports (property_id);

CREATE INDEX idx_listing_reports_reporter_user_id
ON listing_reports (reporter_user_id);

CREATE INDEX idx_listing_reports_reviewed_by_user_id
ON listing_reports (reviewed_by_user_id);


-- ------------------------------------------------------------
-- moderation_audit_logs
-- ------------------------------------------------------------

CREATE INDEX idx_moderation_audit_logs_actor_user_id
ON moderation_audit_logs (actor_user_id);

CREATE INDEX idx_moderation_audit_logs_property_id
ON moderation_audit_logs (property_id)
WHERE property_id IS NOT NULL;

CREATE INDEX idx_moderation_audit_logs_listing_report_id
ON moderation_audit_logs (listing_report_id)
WHERE listing_report_id IS NOT NULL;

CREATE INDEX idx_moderation_audit_logs_society_id
ON moderation_audit_logs (society_id)
WHERE society_id IS NOT NULL;

CREATE INDEX idx_moderation_audit_logs_nearby_place_id
ON moderation_audit_logs (nearby_place_id)
WHERE nearby_place_id IS NOT NULL;


-- ------------------------------------------------------------
-- price_records
-- ------------------------------------------------------------

CREATE INDEX idx_price_records_locality_id
ON price_records (locality_id);

CREATE INDEX idx_price_records_society_id
ON price_records (society_id)
WHERE society_id IS NOT NULL;

CREATE INDEX idx_price_records_data_source_id
ON price_records (data_source_id);

CREATE INDEX idx_price_records_import_batch_id
ON price_records (import_batch_id);


-- ============================================================
-- SECTION 3: PARTIAL SEARCH AND ANALYTICS INDEXES
-- ============================================================

-- Public property search by locality and rent.
-- Excludes sample data and non-approved listings.

CREATE INDEX idx_properties_public_locality_rent
ON properties (
    locality_id,
    monthly_rent_inr
)
WHERE listing_status = 'APPROVED'
  AND is_sample_data = FALSE;


-- Public property search by society and rent.

CREATE INDEX idx_properties_public_society
ON properties (
    society_id,
    monthly_rent_inr
)
WHERE listing_status = 'APPROVED'
  AND is_sample_data = FALSE
  AND society_id IS NOT NULL;


-- Find properties awaiting moderation.

CREATE INDEX idx_properties_pending_review
ON properties (created_at DESC)
WHERE listing_status = 'PENDING_REVIEW';


-- Public property search by locality and BHK.

CREATE INDEX idx_properties_public_bhk
ON properties (
    locality_id,
    bhk
)
WHERE listing_status = 'APPROVED'
  AND is_sample_data = FALSE
  AND bhk IS NOT NULL;


-- Price history by locality and observation date.

CREATE INDEX idx_price_records_locality_observed
ON price_records (
    locality_id,
    observed_at DESC
);


-- Price history by society and observation date.

CREATE INDEX idx_price_records_society_observed
ON price_records (
    society_id,
    observed_at DESC
)
WHERE society_id IS NOT NULL;


-- Verified rental price analytics.
-- Excludes sample records.

CREATE INDEX idx_price_records_verified_rent
ON price_records (
    locality_id,
    observed_at DESC,
    price_inr
)
WHERE transaction_type = 'RENT'
  AND verification_status = 'VERIFIED'
  AND is_sample_data = FALSE;


-- Verified sale price analytics.
-- Excludes sample records.

CREATE INDEX idx_price_records_verified_sale
ON price_records (
    locality_id,
    observed_at DESC,
    price_inr
)
WHERE transaction_type = 'SALE'
  AND verification_status = 'VERIFIED'
  AND is_sample_data = FALSE;


-- ============================================================
-- SECTION 4: GEOMETRY GiST SPATIAL INDEXES
-- ============================================================

-- Metropolitan region boundary.

CREATE INDEX idx_metropolitan_regions_boundary_gist
ON metropolitan_regions
USING GIST (boundary)
WHERE boundary IS NOT NULL;


-- Administrative jurisdiction boundary.

CREATE INDEX idx_administrative_jurisdictions_boundary_gist
ON administrative_jurisdictions
USING GIST (boundary)
WHERE boundary IS NOT NULL;


-- Locality centroid.

CREATE INDEX idx_localities_centroid_gist
ON localities
USING GIST (centroid)
WHERE centroid IS NOT NULL;


-- Locality boundary.

CREATE INDEX idx_localities_boundary_gist
ON localities
USING GIST (boundary)
WHERE boundary IS NOT NULL;


-- Society location.

CREATE INDEX idx_societies_location_gist
ON societies
USING GIST (location)
WHERE location IS NOT NULL;


-- Society boundary.

CREATE INDEX idx_societies_boundary_gist
ON societies
USING GIST (boundary)
WHERE boundary IS NOT NULL;


-- Nearby place location.

CREATE INDEX idx_nearby_places_location_gist
ON nearby_places
USING GIST (location)
WHERE location IS NOT NULL;


-- Nearby place boundary.

CREATE INDEX idx_nearby_places_boundary_gist
ON nearby_places
USING GIST (boundary)
WHERE boundary IS NOT NULL;


-- Property location.

CREATE INDEX idx_properties_location_gist
ON properties
USING GIST (location)
WHERE location IS NOT NULL;


-- ============================================================
-- SECTION 5: FUNCTIONAL GEOGRAPHY GiST INDEXES
-- ============================================================

-- Geography-based distance queries for societies.
-- Geography calculations use meters.

CREATE INDEX idx_societies_location_geography_gist
ON societies
USING GIST ((location::geography))
WHERE location IS NOT NULL;


-- Geography-based distance queries for nearby places.

CREATE INDEX idx_nearby_places_location_geography_gist
ON nearby_places
USING GIST ((location::geography))
WHERE location IS NOT NULL;


-- Geography-based distance queries for properties.

CREATE INDEX idx_properties_location_geography_gist
ON properties
USING GIST ((location::geography))
WHERE location IS NOT NULL;


-- ============================================================
-- SECTION 6: AUDIT IMMUTABILITY GUARDS
-- ============================================================

-- Audit logs must be append-only.
-- Existing audit records must not be updated or deleted.

CREATE OR REPLACE FUNCTION prevent_moderation_audit_log_mutation()
RETURNS TRIGGER
AS $$
BEGIN
    RAISE EXCEPTION
        'moderation_audit_logs is append-only; % is not permitted',
        TG_OP;
END;
$$ LANGUAGE plpgsql;


-- Prevent UPDATE and DELETE operations.

CREATE TRIGGER trg_moderation_audit_logs_immutable
BEFORE UPDATE OR DELETE
ON moderation_audit_logs
FOR EACH ROW
EXECUTE FUNCTION prevent_moderation_audit_log_mutation();


-- Prevent TRUNCATE operations.

CREATE TRIGGER trg_moderation_audit_logs_no_truncate
BEFORE TRUNCATE
ON moderation_audit_logs
FOR EACH STATEMENT
EXECUTE FUNCTION prevent_moderation_audit_log_mutation();


-- ============================================================
-- END OF V3
-- ============================================================
