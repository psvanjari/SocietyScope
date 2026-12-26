package com.societyscope.search;

import com.societyscope.dataimport.repository.DataSourceRepository;
import com.societyscope.geospatial.dto.NearbyPlaceDto;
import com.societyscope.geospatial.entity.PlaceVerificationStatus;
import com.societyscope.geospatial.repository.LocalityRepository;
import com.societyscope.geospatial.repository.NearbyPlaceSearchRepository;
import com.societyscope.property.entity.ListingStatus;
import com.societyscope.search.dto.PropertySearchFilter;
import com.societyscope.search.dto.PropertySearchResultDto;
import com.societyscope.search.repository.PropertySearchRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class GeospatialSearchIntegrationTest {

    @Autowired
    private PropertySearchRepository propertySearchRepository;

    @Autowired
    private NearbyPlaceSearchRepository nearbyPlaceSearchRepository;

    @Autowired
    private LocalityRepository localityRepository;

    @Autowired
    private DataSourceRepository dataSourceRepository;

    @Autowired
    private NamedParameterJdbcTemplate jdbcTemplate;

    @Test
    void propertySearchRepository_returnsOnlyApprovedNonSampleWithinRadiusSortedByDistance() {
        Long kharadiId = localityRepository.findByLocalityCodeIgnoreCase("KHARADI").orElseThrow().getId();
        Long wakadId = localityRepository.findByLocalityCodeIgnoreCase("WAKAD").orElseThrow().getId();
        Long userSourceId = dataSourceRepository.findBySourceCodeIgnoreCase("USER_SUBMISSION").orElseThrow().getId();

        insertProperty(kharadiId, userSourceId, "Farther Approved Kharadi", 992000, "APPROVED", false, 18.5550, 73.9380);
        insertProperty(kharadiId, userSourceId, "Closer Approved Kharadi", 993000, "APPROVED", false, 18.5520, 73.9355);
        insertProperty(kharadiId, userSourceId, "Pending Kharadi", 994000, "PENDING_REVIEW", false, 18.5515, 73.9348);
        insertProperty(kharadiId, userSourceId, "Sample Kharadi", 995000, "APPROVED", true, 18.5515, 73.9348);
        insertProperty(wakadId, userSourceId, "Distant Approved Wakad", 996000, "APPROVED", false, 18.5987, 73.7615);

        PropertySearchFilter filter = new PropertySearchFilter(
                null,
                BigDecimal.valueOf(991000),
                BigDecimal.valueOf(999000),
                null,
                null,
                (short) 2,
                null,
                null,
                18.5515,
                73.9348,
                3.0
        );

        Page<PropertySearchResultDto> page = propertySearchRepository.searchApprovedProperties(
                filter,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "distanceKm"))
        );

        assertEquals(2, page.getTotalElements());
        PropertySearchResultDto first = page.getContent().get(0);
        PropertySearchResultDto second = page.getContent().get(1);

        assertEquals("Closer Approved Kharadi", first.propertyTitle());
        assertEquals("Farther Approved Kharadi", second.propertyTitle());
        assertNotNull(first.distanceKm());
        assertNotNull(second.distanceKm());
        assertTrue(first.distanceKm() < second.distanceKm());
        assertTrue(second.distanceKm() <= 3.0);
        assertEquals(ListingStatus.APPROVED, first.listingStatus());
        assertNotNull(first.createdAt());
        assertEquals(18.5520, first.latitude(), 0.0001);
        assertEquals(73.9355, first.longitude(), 0.0001);
    }

    @Test
    void propertySearchRepository_attributeFilterWithoutSpatial_returnsNullDistance() {
        Long kharadiId = localityRepository.findByLocalityCodeIgnoreCase("KHARADI").orElseThrow().getId();
        Long userSourceId = dataSourceRepository.findBySourceCodeIgnoreCase("USER_SUBMISSION").orElseThrow().getId();

        insertProperty(kharadiId, userSourceId, "Kharadi Attribute Match", 997000, "APPROVED", false, 18.5520, 73.9355);

        PropertySearchFilter filter = new PropertySearchFilter(
                "KHARADI",
                BigDecimal.valueOf(997000),
                BigDecimal.valueOf(997500),
                null,
                null,
                (short) 2,
                null,
                null,
                null,
                null,
                null
        );

        Page<PropertySearchResultDto> page = propertySearchRepository.searchApprovedProperties(
                filter,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"))
        );

        assertEquals(1, page.getTotalElements());
        PropertySearchResultDto result = page.getContent().get(0);
        assertEquals("Kharadi Attribute Match", result.propertyTitle());
        assertEquals("KHARADI", result.localityCode());
        assertNull(result.distanceKm());
    }

    @Test
    void nearbyPlaceSearchRepository_returnsOnlyVerifiedWithinRadiusWithOsmAttribution() {
        Long kharadiId = localityRepository.findByLocalityCodeIgnoreCase("KHARADI").orElseThrow().getId();
        Long banerId = localityRepository.findByLocalityCodeIgnoreCase("BANER").orElseThrow().getId();
        Long osmSourceId = dataSourceRepository.findBySourceCodeIgnoreCase("OPENSTREETMAP").orElseThrow().getId();

        insertNearbyPlace(kharadiId, osmSourceId, "Eon IT Hub", "IT_TEST_HUB", "VERIFIED", 18.5525, 73.9355);
        insertNearbyPlace(kharadiId, osmSourceId, "Pending IT Hub", "IT_TEST_HUB", "PENDING", 18.5515, 73.9348);
        insertNearbyPlace(banerId, osmSourceId, "Distant Baner Hub", "IT_TEST_HUB", "VERIFIED", 18.5590, 73.7868);

        Page<NearbyPlaceDto> page = nearbyPlaceSearchRepository.findVerifiedNearbyPlaces(
                18.5515,
                73.9348,
                2.0,
                "IT_TEST_HUB",
                PageRequest.of(0, 10)
        );

        assertEquals(1, page.getTotalElements());
        NearbyPlaceDto place = page.getContent().get(0);
        assertEquals("Eon IT Hub", place.placeName());
        assertEquals(PlaceVerificationStatus.VERIFIED, place.verificationStatus());
        assertEquals("OPENSTREETMAP", place.sourceCode());
        assertEquals("ODbL-1.0", place.licenceName());
        assertEquals("© OpenStreetMap contributors", place.attributionText());
        assertNotNull(place.distanceKm());
        assertTrue(place.distanceKm() < 0.5);
    }

    private void insertProperty(
            Long localityId,
            Long dataSourceId,
            String title,
            int rentInr,
            String listingStatus,
            boolean isSampleData,
            double latitude,
            double longitude
    ) {
        jdbcTemplate.update(
                """
                INSERT INTO properties (
                    locality_id,
                    data_source_id,
                    property_title,
                    property_type,
                    room_configuration,
                    bhk,
                    carpet_area_status,
                    carpet_area_sqft,
                    monthly_rent_inr,
                    listing_status,
                    is_sample_data,
                    location
                )
                VALUES (
                    :localityId,
                    :dataSourceId,
                    :title,
                    'APARTMENT',
                    'BHK',
                    2,
                    'KNOWN',
                    850.00,
                    :rentInr,
                    :listingStatus,
                    :isSampleData,
                    ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)
                )
                """,
                new MapSqlParameterSource()
                        .addValue("localityId", localityId)
                        .addValue("dataSourceId", dataSourceId)
                        .addValue("title", title)
                        .addValue("rentInr", BigDecimal.valueOf(rentInr))
                        .addValue("listingStatus", listingStatus)
                        .addValue("isSampleData", isSampleData)
                        .addValue("latitude", latitude)
                        .addValue("longitude", longitude)
        );
    }

    private void insertNearbyPlace(
            Long localityId,
            Long dataSourceId,
            String placeName,
            String category,
            String verificationStatus,
            double latitude,
            double longitude
    ) {
        jdbcTemplate.update(
                """
                INSERT INTO nearby_places (
                    locality_id,
                    data_source_id,
                    place_name,
                    place_category,
                    verification_status,
                    location
                )
                VALUES (
                    :localityId,
                    :dataSourceId,
                    :placeName,
                    :category,
                    :verificationStatus,
                    ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)
                )
                """,
                new MapSqlParameterSource()
                        .addValue("localityId", localityId)
                        .addValue("dataSourceId", dataSourceId)
                        .addValue("placeName", placeName)
                        .addValue("category", category)
                        .addValue("verificationStatus", verificationStatus)
                        .addValue("latitude", latitude)
                        .addValue("longitude", longitude)
        );
    }
}
