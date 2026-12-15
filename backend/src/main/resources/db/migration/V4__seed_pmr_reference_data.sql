
-- ============================================================
-- V4: Seed Pune Metropolitan Region reference data
-- Project: SocietyScope
-- Database: PostgreSQL 16 + PostGIS 3.4
--
-- Purpose:
--   1. Seed data sources
--   2. Seed metropolitan region
--   3. Seed administrative jurisdictions
--   4. Seed MVP localities
--   5. Seed baseline amenities
--
-- Notes:
--   - No fabricated geographic coordinates or boundaries.
--   - Hinjawadi jurisdiction remains NULL pending verification.
--   - Migration is designed to be safely repeatable.
-- ============================================================


-- ============================================================
-- 1. DATA SOURCES
-- ============================================================

INSERT INTO data_sources (
    source_code,
    source_name,
    source_type,
    licence_name,
    attribution_text
)
VALUES
(
    'OPENSTREETMAP',
    'OpenStreetMap',
    'OPENSTREETMAP',
    'ODbL-1.0',
    '© OpenStreetMap contributors'
),
(
    'OFFICIAL_GOVERNMENT_DATA',
    'Official Government Data',
    'OFFICIAL_GOVERNMENT_DATA',
    'Public Authority Data',
    NULL
),
(
    'USER_SUBMISSION',
    'SocietyScope User Submission',
    'USER_SUBMISSION',
    'SocietyScope User Terms',
    NULL
),
(
    'ADMIN_ENTRY',
    'SocietyScope Administrative Entry',
    'ADMIN_ENTRY',
    'SocietyScope Internal',
    NULL
)
ON CONFLICT (source_code) DO NOTHING;


-- ============================================================
-- 2. METROPOLITAN REGION
-- ============================================================

INSERT INTO metropolitan_regions (
    region_code,
    region_name,
    state_name,
    country_code,
    country_name
)
VALUES (
    'IN-MH-PMR',
    'Pune Metropolitan Region',
    'Maharashtra',
    'IN',
    'India'
)
ON CONFLICT (region_code) DO NOTHING;


-- ============================================================
-- 3. ADMINISTRATIVE JURISDICTIONS
-- ============================================================

-- Pune Municipal Corporation

INSERT INTO administrative_jurisdictions (
    metropolitan_region_id,
    jurisdiction_code,
    jurisdiction_name,
    jurisdiction_type
)
VALUES (
    (
        SELECT id
        FROM metropolitan_regions
        WHERE region_code = 'IN-MH-PMR'
    ),
    'PMC',
    'Pune Municipal Corporation',
    'MUNICIPAL_CORPORATION'
)
ON CONFLICT (metropolitan_region_id, jurisdiction_code)
DO NOTHING;


-- Pimpri-Chinchwad Municipal Corporation

INSERT INTO administrative_jurisdictions (
    metropolitan_region_id,
    jurisdiction_code,
    jurisdiction_name,
    jurisdiction_type
)
VALUES (
    (
        SELECT id
        FROM metropolitan_regions
        WHERE region_code = 'IN-MH-PMR'
    ),
    'PCMC',
    'Pimpri-Chinchwad Municipal Corporation',
    'MUNICIPAL_CORPORATION'
)
ON CONFLICT (metropolitan_region_id, jurisdiction_code)
DO NOTHING;


-- Pune Metropolitan Region Development Authority

INSERT INTO administrative_jurisdictions (
    metropolitan_region_id,
    jurisdiction_code,
    jurisdiction_name,
    jurisdiction_type
)
VALUES (
    (
        SELECT id
        FROM metropolitan_regions
        WHERE region_code = 'IN-MH-PMR'
    ),
    'PMRDA',
    'Pune Metropolitan Region Development Authority',
    'PLANNING_AUTHORITY'
)
ON CONFLICT (metropolitan_region_id, jurisdiction_code)
DO NOTHING;


-- ============================================================
-- 4. MVP LOCALITIES
-- ============================================================

-- Baner -> PMC

INSERT INTO localities (
    metropolitan_region_id,
    administrative_jurisdiction_id,
    locality_code,
    locality_name
)
VALUES (
    (
        SELECT id
        FROM metropolitan_regions
        WHERE region_code = 'IN-MH-PMR'
    ),
    (
        SELECT id
        FROM administrative_jurisdictions
        WHERE jurisdiction_code = 'PMC'
          AND metropolitan_region_id = (
              SELECT id
              FROM metropolitan_regions
              WHERE region_code = 'IN-MH-PMR'
          )
    ),
    'BANER',
    'Baner'
)
ON CONFLICT (metropolitan_region_id, locality_code)
DO NOTHING;


-- Kharadi -> PMC

INSERT INTO localities (
    metropolitan_region_id,
    administrative_jurisdiction_id,
    locality_code,
    locality_name
)
VALUES (
    (
        SELECT id
        FROM metropolitan_regions
        WHERE region_code = 'IN-MH-PMR'
    ),
    (
        SELECT id
        FROM administrative_jurisdictions
        WHERE jurisdiction_code = 'PMC'
          AND metropolitan_region_id = (
              SELECT id
              FROM metropolitan_regions
              WHERE region_code = 'IN-MH-PMR'
          )
    ),
    'KHARADI',
    'Kharadi'
)
ON CONFLICT (metropolitan_region_id, locality_code)
DO NOTHING;


-- Wakad -> PCMC

INSERT INTO localities (
    metropolitan_region_id,
    administrative_jurisdiction_id,
    locality_code,
    locality_name
)
VALUES (
    (
        SELECT id
        FROM metropolitan_regions
        WHERE region_code = 'IN-MH-PMR'
    ),
    (
        SELECT id
        FROM administrative_jurisdictions
        WHERE jurisdiction_code = 'PCMC'
          AND metropolitan_region_id = (
              SELECT id
              FROM metropolitan_regions
              WHERE region_code = 'IN-MH-PMR'
          )
    ),
    'WAKAD',
    'Wakad'
)
ON CONFLICT (metropolitan_region_id, locality_code)
DO NOTHING;


-- Hinjawadi -> jurisdiction intentionally NULL.
-- Assign a jurisdiction only after authoritative verification.

INSERT INTO localities (
    metropolitan_region_id,
    administrative_jurisdiction_id,
    locality_code,
    locality_name
)
VALUES (
    (
        SELECT id
        FROM metropolitan_regions
        WHERE region_code = 'IN-MH-PMR'
    ),
    NULL,
    'HINJAWADI',
    'Hinjawadi'
)
ON CONFLICT (metropolitan_region_id, locality_code)
DO NOTHING;


-- ============================================================
-- 5. BASELINE AMENITIES
-- ============================================================

INSERT INTO amenities (
    amenity_code,
    amenity_name,
    category
)
VALUES
    ('PARKING', 'Parking', 'PARKING'),
    ('LIFT', 'Lift', 'UTILITY'),
    ('GYM', 'Gym', 'FITNESS'),
    ('SWIMMING_POOL', 'Swimming Pool', 'RECREATION'),
    ('SECURITY', 'Security', 'SECURITY'),
    ('POWER_BACKUP', 'Power Backup', 'UTILITY'),
    ('WATER_SUPPLY_24X7', '24x7 Water Supply', 'UTILITY'),
    ('CHILDREN_PLAY_AREA', 'Children Play Area', 'RECREATION'),
    ('CLUBHOUSE', 'Clubhouse', 'RECREATION'),
    ('CCTV', 'CCTV Surveillance', 'SECURITY')
ON CONFLICT (amenity_code) DO NOTHING;


-- ============================================================
-- END OF V4
-- ============================================================
