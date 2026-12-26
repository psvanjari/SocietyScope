-- ============================================================
-- SocietyScope — PMR Demo Seed Script
-- Database: PostgreSQL 16 + PostGIS 3.4 (requires V1-V4 applied)
--
-- Purpose:
--   Populate realistic Pune Metropolitan Region (Baner, Wakad,
--   Hinjawadi, Kharadi) societies, verified & pending properties,
--   protected contacts, amenities, OSM nearby places, verified
--   price analytics records, and a sample open listing report.
--
-- Safety:
--   - Idempotent: safe to run repeatedly without duplicate rows.
--   - Respects all V2 CHECK constraints (BHK vs RK/Studio,
--     KNOWN vs UNKNOWN carpet area, APPROVED location/rent).
--   - Longitude comes BEFORE latitude in ST_MakePoint(lon, lat).
-- ============================================================

BEGIN;

-- ------------------------------------------------------------
-- 1. Ensure a fallback reporter user exists if DB has no users
-- ------------------------------------------------------------
INSERT INTO users (full_name, email_normalized, password_hash, role, account_status)
VALUES ('Demo Tenant Reporter', 'demo.tenant@societyscope.dev', NULL, 'USER', 'ACTIVE')
ON CONFLICT (email_normalized) DO NOTHING;

-- ------------------------------------------------------------
-- 2. Demo Housing Societies (VERIFIED + 1 PENDING for queue)
-- ------------------------------------------------------------
WITH seed_societies (locality_code, society_name, lon, lat, accuracy_m, verification_status) AS (
    VALUES
        ('BANER',     'Solitaire Residency Baner',        73.7868, 18.5590,  8.50, 'VERIFIED'),
        ('BANER',     'Panchshil Towers Baner',           73.7815, 18.5612, 10.00, 'VERIFIED'),
        ('WAKAD',     'Mont Vert Tropez Wakad',           73.7615, 18.5987,  9.00, 'VERIFIED'),
        ('HINJAWADI', 'Megapolis Splendour Hinjawadi',    73.7389, 18.5913, 12.00, 'VERIFIED'),
        ('HINJAWADI', 'Blue Ridge Phase 2 Hinjawadi',     73.7432, 18.5895, 15.00, 'PENDING'),
        ('KHARADI',   'Gera World of Joy Kharadi',        73.9348, 18.5515,  8.00, 'VERIFIED')
)
INSERT INTO societies (
    locality_id,
    society_name,
    location,
    coordinate_accuracy_m,
    verification_status
)
SELECT
    l.id,
    ss.society_name,
    ST_SetSRID(ST_MakePoint(ss.lon, ss.lat), 4326),
    ss.accuracy_m,
    ss.verification_status
FROM seed_societies ss
JOIN localities l ON l.locality_code = ss.locality_code
WHERE NOT EXISTS (
    SELECT 1
    FROM societies existing
    WHERE existing.locality_id = l.id
      AND existing.society_name = ss.society_name
);

-- ------------------------------------------------------------
-- 3. Demo Nearby Places (OpenStreetMap ODbL-1.0 + 1 PENDING)
-- ------------------------------------------------------------
WITH seed_places (locality_code, ext_type, ext_id, place_name, place_category, lon, lat, verification_status) AS (
    VALUES
        ('BANER',     'node', 'demo-osm-9001', 'Jupiter Hospital Baner Link',   'HOSPITAL',   73.7888, 18.5608, 'VERIFIED'),
        ('BANER',     'node', 'demo-osm-9002', 'Balewadi Phata Bus Stop',       'BUS_STOP',   73.7842, 18.5625, 'VERIFIED'),
        ('BANER',     'node', 'demo-osm-9003', 'Vibgyor High School Balewadi',  'SCHOOL',     73.7795, 18.5655, 'VERIFIED'),
        ('WAKAD',     'node', 'demo-osm-9004', 'Wakad Chowk BRTS Stop',         'BUS_STOP',   73.7628, 18.5975, 'VERIFIED'),
        ('WAKAD',     'node', 'demo-osm-9005', 'Lifepoint Multispeciality',     'HOSPITAL',   73.7582, 18.5996, 'VERIFIED'),
        ('HINJAWADI', 'node', 'demo-osm-9006', 'Rajiv Gandhi Infotech Phase 1', 'TECH_PARK',  73.7365, 18.5904, 'VERIFIED'),
        ('HINJAWADI', 'node', 'demo-osm-9007', 'Hinjawadi Metro Station',       'METRO',      73.7418, 18.5924, 'PENDING'),
        ('KHARADI',   'node', 'demo-osm-9008', 'EON Free Zone IT Park',         'TECH_PARK',  73.9362, 18.5508, 'VERIFIED'),
        ('KHARADI',   'node', 'demo-osm-9009', 'Manipal Hospital Kharadi',      'HOSPITAL',   73.9318, 18.5542, 'VERIFIED')
)
INSERT INTO nearby_places (
    locality_id,
    data_source_id,
    external_feature_type,
    external_id,
    place_name,
    place_category,
    location,
    verification_status
)
SELECT
    l.id,
    ds.id,
    sp.ext_type,
    sp.ext_id,
    sp.place_name,
    sp.place_category,
    ST_SetSRID(ST_MakePoint(sp.lon, sp.lat), 4326),
    sp.verification_status
FROM seed_places sp
JOIN localities l ON l.locality_code = sp.locality_code
JOIN data_sources ds ON ds.source_code = 'OPENSTREETMAP'
ON CONFLICT (data_source_id, external_feature_type, external_id)
WHERE external_feature_type IS NOT NULL AND external_id IS NOT NULL
DO NOTHING;

-- ------------------------------------------------------------
-- 4. Demo Properties (APPROVED + PENDING_REVIEW)
-- ------------------------------------------------------------
WITH actor_refs AS (
    SELECT
        (SELECT id FROM data_sources WHERE source_code = 'USER_SUBMISSION') AS user_source_id,
        COALESCE(
            (SELECT id FROM users WHERE email_normalized = 'submitter.p5@societyscope.dev'),
            (SELECT id FROM users WHERE role = 'USER' ORDER BY id LIMIT 1)
        ) AS submitter_id,
        COALESCE(
            (SELECT id FROM users WHERE role IN ('MODERATOR', 'ADMIN') ORDER BY id LIMIT 1),
            NULL
        ) AS reviewer_id
),
seed_properties (
    listing_ref, locality_code, society_name, title, prop_type, room_cfg, bhk,
    area_status, area_sqft, rent_inr, furnishing, tenant_pref, descr,
    lon, lat, listing_status
) AS (
    VALUES
        (
            'DEMO-BANER-01', 'BANER', 'Solitaire Residency Baner',
            '2 BHK Corner Flat near Balewadi High Street', 'APARTMENT', 'BHK', 2::SMALLINT,
            'KNOWN', 920.00, 32000.00, 'SEMI_FURNISHED', 'ANY',
            'Bright east-facing 2 BHK with covered car parking, modular kitchen, and 24x7 water supply.',
            73.7868, 18.5590, 'APPROVED'
        ),
        (
            'DEMO-BANER-02', 'BANER', 'Panchshil Towers Baner',
            '3 BHK Family Apartment off Baner Road', 'APARTMENT', 'BHK', 3::SMALLINT,
            'KNOWN', 1340.00, 46000.00, 'FURNISHED', 'FAMILY',
            'Spacious high-floor 3 BHK overlooking green belt with clubhouse access and dual balconies.',
            73.7815, 18.5612, 'APPROVED'
        ),
        (
            'DEMO-BANER-03', 'BANER', NULL,
            '1 RK Independent Room near Baner Phata', 'INDEPENDENT_HOUSE', 'RK', NULL::SMALLINT,
            'UNKNOWN', NULL::NUMERIC, 14500.00, 'UNFURNISHED', 'BACHELOR',
            'Compact 1 RK walking distance from Baner Road bus corridor; carpet area unmeasured.',
            73.7902, 18.5578, 'APPROVED'
        ),
        (
            'DEMO-WAKAD-01', 'WAKAD', 'Mont Vert Tropez Wakad',
            '2 BHK Tech Commuter Flat at Wakad Chowk', 'APARTMENT', 'BHK', 2::SMALLINT,
            'KNOWN', 880.00, 27500.00, 'SEMI_FURNISHED', 'BACHELOR',
            'Well-ventilated 2 BHK 10 minutes from Hinjawadi Phase 1 with power backup and lift.',
            73.7615, 18.5987, 'APPROVED'
        ),
        (
            'DEMO-WAKAD-02', 'WAKAD', NULL,
            'Furnished Studio Apartment near Bhumkar Chowk', 'APARTMENT', 'STUDIO', NULL::SMALLINT,
            'KNOWN', 420.00, 18000.00, 'FURNISHED', 'ANY',
            'Fully furnished compact studio ideal for single professionals commuting along Mumbai-Pune highway.',
            73.7640, 18.5962, 'APPROVED'
        ),
        (
            'DEMO-HINJ-01', 'HINJAWADI', 'Megapolis Splendour Hinjawadi',
            '2 BHK Gated Township Apartment in Hinjawadi', 'APARTMENT', 'BHK', 2::SMALLINT,
            'KNOWN', 840.00, 26000.00, 'SEMI_FURNISHED', 'BACHELOR',
            'Gated township home inside Megapolis with gym, swimming pool, and IT shuttle connectivity.',
            73.7389, 18.5913, 'APPROVED'
        ),
        (
            'DEMO-HINJ-02', 'HINJAWADI', 'Megapolis Splendour Hinjawadi',
            '3 BHK Spacious Flat in Megapolis Township', 'APARTMENT', 'BHK', 3::SMALLINT,
            'UNKNOWN', NULL::NUMERIC, 38500.00, 'FURNISHED', 'FAMILY',
            'Furnished 3 BHK close to Infosys Circle Phase 2; builder carpet area sheet pending verification.',
            73.7410, 18.5902, 'APPROVED'
        ),
        (
            'DEMO-KHAR-01', 'KHARADI', 'Gera World of Joy Kharadi',
            '2 BHK Executive Apartment near EON IT Park', 'APARTMENT', 'BHK', 2::SMALLINT,
            'KNOWN', 950.00, 34000.00, 'FURNISHED', 'FAMILY',
            'Walking distance from EON Free Zone with full backup, CCTV surveillance, and clubhouse.',
            73.9348, 18.5515, 'APPROVED'
        ),
        (
            'DEMO-KHAR-02', 'KHARADI', NULL,
            '1 BHK Quiet Flat in Kharadi Riverside', 'APARTMENT', 'BHK', 1::SMALLINT,
            'KNOWN', 560.00, 21000.00, 'UNFURNISHED', 'ANY',
            'Freshly painted 1 BHK near Kharadi bypass with two-wheeler parking and 24x7 water supply.',
            73.9372, 18.5538, 'APPROVED'
        ),
        (
            'DEMO-BANER-PEND-01', 'BANER', 'Solitaire Residency Baner',
            '2 BHK Park-Facing Flat Awaiting Moderation', 'APARTMENT', 'BHK', 2::SMALLINT,
            'KNOWN', 910.00, 31500.00, 'SEMI_FURNISHED', 'FAMILY',
            'Demo pending listing ready to review and approve in /moderation.',
            73.7845, 18.5605, 'PENDING_REVIEW'
        )
)
INSERT INTO properties (
    locality_id,
    society_id,
    data_source_id,
    submitted_by_user_id,
    reviewed_by_user_id,
    property_title,
    listing_reference,
    property_type,
    room_configuration,
    bhk,
    carpet_area_status,
    carpet_area_sqft,
    monthly_rent_inr,
    furnishing_status,
    tenant_preference,
    description,
    location,
    coordinate_accuracy_m,
    listing_status,
    is_sample_data,
    published_at
)
SELECT
    l.id,
    s.id,
    ar.user_source_id,
    ar.submitter_id,
    CASE WHEN sp.listing_status = 'APPROVED' THEN ar.reviewer_id ELSE NULL END,
    sp.title,
    sp.listing_ref,
    sp.prop_type,
    sp.room_cfg,
    sp.bhk,
    sp.area_status,
    sp.area_sqft,
    sp.rent_inr,
    sp.furnishing,
    sp.tenant_pref,
    sp.descr,
    ST_SetSRID(ST_MakePoint(sp.lon, sp.lat), 4326),
    10.00,
    sp.listing_status,
    FALSE,
    CASE WHEN sp.listing_status = 'APPROVED' THEN NOW() ELSE NULL END
FROM seed_properties sp
CROSS JOIN actor_refs ar
JOIN localities l ON l.locality_code = sp.locality_code
LEFT JOIN societies s
    ON s.locality_id = l.id
   AND s.society_name = sp.society_name
WHERE NOT EXISTS (
    SELECT 1
    FROM properties existing
    WHERE existing.listing_reference = sp.listing_ref
);

-- ------------------------------------------------------------
-- 5. Demo Protected Contacts (PII) for Demo Properties
-- ------------------------------------------------------------
WITH seed_contacts (listing_ref, contact_name, phone_number, email, preferred_method) AS (
    VALUES
        ('DEMO-BANER-01', 'Aarav Kulkarni', '+91-9822011101', 'aarav.kulkarni@example.in', 'EITHER'),
        ('DEMO-BANER-02', 'Sneha Deshmukh', '+91-9822011102', NULL,                        'PHONE'),
        ('DEMO-WAKAD-01', 'Rohan Joshi',    '+91-9822011103', 'rohan.joshi@example.in',    'EITHER'),
        ('DEMO-HINJ-01',  'Meera Patil',    NULL,             'meera.patil@example.in',    'EMAIL'),
        ('DEMO-KHAR-01',  'Vikram Gokhale', '+91-9822011105', 'vikram.gokhale@example.in', 'EITHER')
)
INSERT INTO property_contacts (
    property_id,
    contact_name,
    phone_number,
    email,
    preferred_contact_method
)
SELECT
    p.id,
    sc.contact_name,
    sc.phone_number,
    sc.email,
    sc.preferred_method
FROM seed_contacts sc
JOIN properties p ON p.listing_reference = sc.listing_ref
ON CONFLICT (property_id) DO NOTHING;

-- ------------------------------------------------------------
-- 6. Demo Property Amenities
-- ------------------------------------------------------------
WITH seed_prop_amenities (listing_ref, amenity_code, verification_status) AS (
    VALUES
        ('DEMO-BANER-01', 'PARKING',           'VERIFIED'),
        ('DEMO-BANER-01', 'LIFT',              'VERIFIED'),
        ('DEMO-BANER-01', 'POWER_BACKUP',      'VERIFIED'),
        ('DEMO-BANER-01', 'WATER_SUPPLY_24X7', 'VERIFIED'),
        ('DEMO-BANER-02', 'PARKING',           'VERIFIED'),
        ('DEMO-BANER-02', 'CLUBHOUSE',         'VERIFIED'),
        ('DEMO-BANER-02', 'SECURITY',          'VERIFIED'),
        ('DEMO-WAKAD-01', 'LIFT',              'VERIFIED'),
        ('DEMO-WAKAD-01', 'POWER_BACKUP',      'VERIFIED'),
        ('DEMO-HINJ-01',  'GYM',               'VERIFIED'),
        ('DEMO-HINJ-01',  'SWIMMING_POOL',     'VERIFIED'),
        ('DEMO-KHAR-01',  'CCTV',              'VERIFIED'),
        ('DEMO-KHAR-01',  'CLUBHOUSE',         'VERIFIED')
)
INSERT INTO property_amenities (property_id, amenity_id, verification_status)
SELECT
    p.id,
    a.id,
    spa.verification_status
FROM seed_prop_amenities spa
JOIN properties p ON p.listing_reference = spa.listing_ref
JOIN amenities a ON a.amenity_code = spa.amenity_code
ON CONFLICT (property_id, amenity_id) DO NOTHING;

-- ------------------------------------------------------------
-- 7. Demo Price Records (VERIFIED for analytics + PENDING)
-- ------------------------------------------------------------
WITH seed_prices (
    locality_code, society_name, tx_type, price_inr,
    area_status, area_sqft, room_cfg, bhk, observed_at, verification_status
) AS (
    VALUES
        ('BANER', 'Solitaire Residency Baner',     'RENT',   30000.00, 'KNOWN',   900.00, 'BHK', 2::SMALLINT, TIMESTAMPTZ '2026-10-15T10:00:00Z', 'VERIFIED'),
        ('BANER', 'Solitaire Residency Baner',     'RENT',   32000.00, 'KNOWN',   920.00, 'BHK', 2::SMALLINT, TIMESTAMPTZ '2026-11-12T10:00:00Z', 'VERIFIED'),
        ('BANER', 'Panchshil Towers Baner',        'RENT',   46000.00, 'KNOWN',  1340.00, 'BHK', 3::SMALLINT, TIMESTAMPTZ '2026-11-28T10:00:00Z', 'VERIFIED'),
        ('BANER', NULL,                            'RENT',   34000.00, 'UNKNOWN', NULL,   'BHK', 2::SMALLINT, TIMESTAMPTZ '2026-12-05T10:00:00Z', 'VERIFIED'),
        ('BANER', 'Solitaire Residency Baner',     'SALE', 9600000.00, 'KNOWN',   920.00, 'BHK', 2::SMALLINT, TIMESTAMPTZ '2026-12-01T10:00:00Z', 'VERIFIED'),
        ('WAKAD', 'Mont Vert Tropez Wakad',        'RENT',   26500.00, 'KNOWN',   870.00, 'BHK', 2::SMALLINT, TIMESTAMPTZ '2026-11-05T10:00:00Z', 'VERIFIED'),
        ('WAKAD', 'Mont Vert Tropez Wakad',        'RENT',   28000.00, 'KNOWN',   890.00, 'BHK', 2::SMALLINT, TIMESTAMPTZ '2026-12-04T10:00:00Z', 'VERIFIED'),
        ('HINJAWADI', 'Megapolis Splendour Hinjawadi', 'RENT', 25500.00, 'KNOWN', 835.00, 'BHK', 2::SMALLINT, TIMESTAMPTZ '2026-11-20T10:00:00Z', 'VERIFIED'),
        ('HINJAWADI', 'Megapolis Splendour Hinjawadi', 'RENT', 27000.00, 'KNOWN', 850.00, 'BHK', 2::SMALLINT, TIMESTAMPTZ '2026-12-08T10:00:00Z', 'VERIFIED'),
        ('KHARADI', 'Gera World of Joy Kharadi',   'RENT',   33000.00, 'KNOWN',   940.00, 'BHK', 2::SMALLINT, TIMESTAMPTZ '2026-11-18T10:00:00Z', 'VERIFIED'),
        ('KHARADI', 'Gera World of Joy Kharadi',   'RENT',   35500.00, 'KNOWN',   960.00, 'BHK', 2::SMALLINT, TIMESTAMPTZ '2026-12-09T10:00:00Z', 'VERIFIED'),
        ('KHARADI', NULL,                          'RENT',   37000.00, 'KNOWN',   980.00, 'BHK', 2::SMALLINT, TIMESTAMPTZ '2026-12-18T10:00:00Z', 'PENDING')
)
INSERT INTO price_records (
    locality_id,
    society_id,
    data_source_id,
    transaction_type,
    price_inr,
    area_status,
    area_sqft,
    room_configuration,
    bhk,
    observed_at,
    verification_status,
    is_sample_data
)
SELECT
    l.id,
    s.id,
    ds.id,
    sp.tx_type,
    sp.price_inr,
    sp.area_status,
    sp.area_sqft,
    sp.room_cfg,
    sp.bhk,
    sp.observed_at,
    sp.verification_status,
    FALSE
FROM seed_prices sp
JOIN localities l ON l.locality_code = sp.locality_code
JOIN data_sources ds ON ds.source_code = 'ADMIN_ENTRY'
LEFT JOIN societies s
    ON s.locality_id = l.id
   AND s.society_name = sp.society_name
WHERE NOT EXISTS (
    SELECT 1
    FROM price_records existing
    WHERE existing.locality_id = l.id
      AND existing.transaction_type = sp.tx_type
      AND existing.price_inr = sp.price_inr
      AND existing.observed_at = sp.observed_at
);

-- ------------------------------------------------------------
-- 8. Demo Listing Report (OPEN for /moderation Reports queue)
-- ------------------------------------------------------------
INSERT INTO listing_reports (
    property_id,
    reporter_user_id,
    report_reason,
    description,
    report_status
)
SELECT
    p.id,
    u.id,
    'INCORRECT_INFORMATION',
    'Demo report: please double-check parking slot availability with society office.',
    'OPEN'
FROM properties p
CROSS JOIN (
    SELECT COALESCE(
        (SELECT id FROM users WHERE email_normalized = 'demo.tenant@societyscope.dev'),
        (SELECT id FROM users ORDER BY id LIMIT 1)
    ) AS id
) u
WHERE p.listing_reference = 'DEMO-BANER-01'
  AND NOT EXISTS (
      SELECT 1
      FROM listing_reports lr
      WHERE lr.property_id = p.id
        AND lr.report_reason = 'INCORRECT_INFORMATION'
        AND lr.description LIKE 'Demo report:%'
  );

COMMIT;
