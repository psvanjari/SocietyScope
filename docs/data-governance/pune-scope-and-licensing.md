# Pune Scope and Data Governance

- **Project:** SocietyScope
- **Status:** Accepted project data policy
- **Effective date:** 2026-12-15
- **Initial region:** Pune Metropolitan Region, Maharashtra, India

## 1. Geographical Scope

### 1.1 Target Region

The initial geographical scope is the Pune Metropolitan Region (PMR),
Maharashtra, India.

The first four target localities are:

- Baner
- Wakad
- Hinjawadi
- Kharadi

This list defines the initial discovery scope. It does not imply that
all four localities share the same municipal authority.

### 1.2 Jurisdictional Separation

The data model must treat the following as separate attributes:

- `locality`: The commonly recognized locality or neighbourhood.
- `administrative_jurisdiction`: The applicable administrative authority
  or jurisdiction, such as PMC, PCMC, PMRDA, or a Gram Panchayat,
  as verified for the relevant location.
- `metropolitan_region`: The wider metropolitan planning region to
  which the location belongs.

These attributes must not be inferred from one another.

**Mandatory design rule:** Never assume that every locality in the
SocietyScope target region belongs to the same municipal corporation.

Administrative boundaries and jurisdiction assignments must be
supported by reliable sources and must be updated when verified
information changes.

### 1.3 Units and Coordinate Conventions

The following conventions apply throughout the application:

| Attribute | Standard |
|---|---|
| Currency | INR (₹) |
| Rent period | Monthly |
| Property area | Square feet (`sq. ft.`) |
| Distance | Kilometres (`km`) for user-facing display |
| Spatial reference system | WGS84, SRID 4326 |
| Coordinate order | Longitude, latitude |

Coordinates must be stored and exchanged consistently.

For WGS84 points, the coordinate order is:

`(longitude, latitude)`

For example, a point representation must not silently reverse latitude
and longitude.

PostGIS geography-based distance calculations return metres.
User-facing distance values may be converted to kilometres.

## 2. Data Provenance and Licensing

### 2.1 Separate Code and Data Licences

The SocietyScope source code is licensed under Apache License 2.0
(`Apache-2.0`), as specified by the repository's `LICENSE` file.

OpenStreetMap (OSM) data is licensed under the Open Data Commons
Open Database License (`ODbL-1.0`).

The source-code licence does not replace or override the licence
applicable to third-party datasets.

Every imported dataset must retain its applicable source and licensing
information.

### 2.2 OpenStreetMap Attribution

When OSM-derived data is displayed or distributed, the application
must provide appropriate attribution.

The required attribution text is:

`© OpenStreetMap contributors`

Attribution must be visible or appropriately included in:

- Maps and map-related user interfaces.
- Screens or views that present OSM-derived geographic information.
- CSV exports containing OSM-derived data.
- Other redistributed outputs where attribution is required.

Attribution placement and any additional notices must follow the
applicable OSM attribution and ODbL requirements.

### 2.3 Separation of Geographic Reference Data and Rental Listings

SocietyScope must maintain a clear logical separation between:

1. OSM-derived geographic reference data, such as roads, geographic
   features, and places.
2. Independent rental listing data submitted by users or obtained
   through separately authorized sources.

The database design must preserve this distinction.

OSM-derived geographic reference tables must not be treated as the
source of rental prices, property availability, ownership, or listing
verification.

Independent rental submissions must retain their own provenance and
must not be represented as OSM data.

This separation supports traceability and helps assess applicable
database licensing obligations. It does not, by itself, determine
whether a combined database or export is subject to ODbL obligations;
that assessment must consider the actual data and applicable licence.

### 2.4 Dataset Metadata

Every imported dataset must record, at minimum:

- `source`: Originating organization, provider, or dataset source.
- `licence`: Applicable licence or usage terms.
- `retrieval_date`: Date the dataset was obtained.
- `dataset_version`: Version, release identifier, or documented
  snapshot identifier.

Where available, retain additional metadata such as import timestamp,
source URL, attribution text, checksum, and import job identifier.

Imported data must remain traceable to its source and version.

## 3. Data Quality and Safety Rules

### 3.1 UNKNOWN versus NONE

The application must distinguish between:

- `UNKNOWN`: The information has not been collected, is unavailable,
  or has not been verified.
- `NONE`: The information has been explicitly checked and confirmed
  to be absent.

An unknown value must never be silently converted into an explicit
absence.

The database and API design must preserve this distinction wherever
the distinction is meaningful.

### 3.2 Coordinate Accuracy

Coordinates must carry an indication of their accuracy or verification
status when precision is uncertain.

Approximate coordinates must be explicitly marked as approximate.

The application must not present approximate locations as verified
property-level coordinates.

Where appropriate, store the coordinate source, accuracy estimate,
and verification status.

### 3.3 Sample Data

Demonstration and development records must be identifiable through
an `is_sample_data` flag or an equivalent explicit mechanism.

Sample records must not be presented as verified real-world rental
listings.

Sample prices, availability, locations, and other attributes must not
be fabricated and then represented as factual market information.

### 3.4 Authorized Data Collection

The project must not use unauthorized scraping or bypass provider
access restrictions.

Before importing or redistributing data, review the source's licence,
terms of use, attribution requirements, and permitted use.

Do not invent rental prices, property availability, ownership details,
or verification results.

If information cannot be verified, represent it as unknown or
unverified rather than presenting an assumption as fact.

### 3.5 Listing Moderation

User-submitted rental listings must pass a moderation gate before
becoming publicly visible.

New submissions must begin in the `PENDING_REVIEW` state.

Only listings that pass the defined review process may become publicly
visible.

Moderation status changes should be traceable.

### 3.6 Personal Information and Safety

Collect only the owner or submitter information necessary for the
platform's legitimate functionality.

Minimize exposure of personal information (PII).

Do not expose private contact details, identity documents, or other
sensitive information through public APIs or map responses.

Apply appropriate access controls, validation, and auditability to
personal and listing-related operations.

## 4. Enforcement During Database Design

The rules in this document must inform Phase 2 schema design.

In particular:

- Preserve locality, administrative jurisdiction, and metropolitan
  region as distinct concepts.
- Store coordinate reference information consistently.
- Track source and licence metadata for imported datasets.
- Keep OSM-derived reference data distinguishable from independent
  rental submissions.
- Represent unknown, absent, approximate, sample, and moderation
  states explicitly where applicable.
- Avoid storing unnecessary personal information.

Changes to these rules should be documented and reviewed before
the corresponding schema or data-import behavior is changed.