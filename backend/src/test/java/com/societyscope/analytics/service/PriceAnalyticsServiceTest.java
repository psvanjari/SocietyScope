package com.societyscope.analytics.service;

import com.societyscope.analytics.dto.CreatePriceRecordRequest;
import com.societyscope.analytics.dto.PriceAnalyticsSummaryDto;
import com.societyscope.analytics.dto.PriceRecordDto;
import com.societyscope.analytics.entity.PriceRecord;
import com.societyscope.analytics.entity.PriceVerificationStatus;
import com.societyscope.analytics.entity.TransactionType;
import com.societyscope.analytics.repository.PriceAnalyticsRepository;
import com.societyscope.analytics.repository.PriceRecordRepository;
import com.societyscope.dataimport.entity.DataSource;
import com.societyscope.dataimport.service.DataSourceService;
import com.societyscope.geospatial.entity.Locality;
import com.societyscope.geospatial.service.GeographyService;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.property.entity.CarpetAreaStatus;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.society.entity.Society;
import com.societyscope.society.service.SocietyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PriceAnalyticsServiceTest {

    @Mock
    private PriceRecordRepository priceRecordRepository;

    @Mock
    private PriceAnalyticsRepository priceAnalyticsRepository;

    @Mock
    private GeographyService geographyService;

    @Mock
    private SocietyService societyService;

    @Mock
    private DataSourceService dataSourceService;

    @InjectMocks
    private PriceAnalyticsService priceAnalyticsService;

    private Locality baner;
    private Locality wakad;
    private Society banerSociety;
    private Society wakadSociety;
    private DataSource dataSource;
    private Instant observedAt;

    @BeforeEach
    void setUp() {
        baner = createLocality(1L, "BANER", "Baner");
        wakad = createLocality(2L, "WAKAD", "Wakad");
        banerSociety = createSociety(10L, "Solitaire Residency", baner);
        wakadSociety = createSociety(20L, "Wakad Palms", wakad);
        dataSource = createDataSource(3L, "ADMIN_ENTRY", "Admin Entry");
        observedAt = Instant.parse("2026-12-10T10:15:30Z");
    }

    @Test
    void createPriceRecord_validRequest_savesPendingRecord() {
        CreatePriceRecordRequest request = new CreatePriceRecordRequest(
                "BANER",
                10L,
                "ADMIN_ENTRY",
                TransactionType.RENT,
                new BigDecimal("32000.00"),
                CarpetAreaStatus.KNOWN,
                new BigDecimal("920.00"),
                RoomConfiguration.BHK,
                (short) 2,
                observedAt
        );

        when(geographyService.requireLocalityByCode("BANER")).thenReturn(baner);
        when(societyService.requireSocietyById(10L)).thenReturn(banerSociety);
        when(dataSourceService.requireActiveSourceByCode("ADMIN_ENTRY")).thenReturn(dataSource);
        when(priceRecordRepository.save(any(PriceRecord.class))).thenAnswer(invocation -> {
            PriceRecord entity = invocation.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", 100L);
            return entity;
        });

        PriceRecordDto result = priceAnalyticsService.createPriceRecord(request);

        assertEquals(100L, result.id());
        assertEquals("BANER", result.localityCode());
        assertEquals(10L, result.societyId());
        assertEquals(TransactionType.RENT, result.transactionType());
        assertEquals(new BigDecimal("32000.00"), result.priceInr());
        assertEquals(CarpetAreaStatus.KNOWN, result.areaStatus());
        assertEquals(new BigDecimal("920.00"), result.areaSqft());
        assertEquals(RoomConfiguration.BHK, result.roomConfiguration());
        assertEquals((short) 2, result.bhk());
        assertEquals(PriceVerificationStatus.PENDING, result.verificationStatus());
    }

    @Test
    void createPriceRecord_societyInDifferentLocality_throwsBusinessValidationException() {
        CreatePriceRecordRequest request = new CreatePriceRecordRequest(
                "BANER",
                20L,
                "ADMIN_ENTRY",
                TransactionType.RENT,
                new BigDecimal("30000.00"),
                CarpetAreaStatus.UNKNOWN,
                null,
                RoomConfiguration.STUDIO,
                null,
                observedAt
        );

        when(geographyService.requireLocalityByCode("BANER")).thenReturn(baner);
        when(societyService.requireSocietyById(20L)).thenReturn(wakadSociety);
        when(dataSourceService.requireActiveSourceByCode("ADMIN_ENTRY")).thenReturn(dataSource);

        assertThrows(BusinessValidationException.class,
                () -> priceAnalyticsService.createPriceRecord(request));

        verify(priceRecordRepository, never()).save(any());
    }

    @Test
    void createPriceRecord_unknownAreaWithAreaValue_throwsBusinessValidationException() {
        CreatePriceRecordRequest request = new CreatePriceRecordRequest(
                "BANER",
                null,
                "ADMIN_ENTRY",
                TransactionType.SALE,
                new BigDecimal("9500000.00"),
                CarpetAreaStatus.UNKNOWN,
                new BigDecimal("1000.00"),
                RoomConfiguration.BHK,
                (short) 2,
                observedAt
        );

        when(geographyService.requireLocalityByCode("BANER")).thenReturn(baner);
        when(dataSourceService.requireActiveSourceByCode("ADMIN_ENTRY")).thenReturn(dataSource);

        assertThrows(BusinessValidationException.class,
                () -> priceAnalyticsService.createPriceRecord(request));
    }

    @Test
    void createPriceRecord_knownAreaWithoutAreaValue_throwsBusinessValidationException() {
        CreatePriceRecordRequest request = new CreatePriceRecordRequest(
                "BANER",
                null,
                "ADMIN_ENTRY",
                TransactionType.RENT,
                new BigDecimal("25000.00"),
                CarpetAreaStatus.KNOWN,
                null,
                RoomConfiguration.BHK,
                (short) 2,
                observedAt
        );

        when(geographyService.requireLocalityByCode("BANER")).thenReturn(baner);
        when(dataSourceService.requireActiveSourceByCode("ADMIN_ENTRY")).thenReturn(dataSource);

        assertThrows(BusinessValidationException.class,
                () -> priceAnalyticsService.createPriceRecord(request));
    }

    @Test
    void createPriceRecord_bhkWithNonBhkConfigOrMissingCount_throwsBusinessValidationException() {
        when(geographyService.requireLocalityByCode("BANER")).thenReturn(baner);
        when(dataSourceService.requireActiveSourceByCode("ADMIN_ENTRY")).thenReturn(dataSource);

        CreatePriceRecordRequest missingBhkCount = new CreatePriceRecordRequest(
                "BANER",
                null,
                "ADMIN_ENTRY",
                TransactionType.RENT,
                new BigDecimal("22000.00"),
                CarpetAreaStatus.UNKNOWN,
                null,
                RoomConfiguration.BHK,
                null,
                observedAt
        );

        CreatePriceRecordRequest studioWithBhk = new CreatePriceRecordRequest(
                "BANER",
                null,
                "ADMIN_ENTRY",
                TransactionType.RENT,
                new BigDecimal("18000.00"),
                CarpetAreaStatus.UNKNOWN,
                null,
                RoomConfiguration.STUDIO,
                (short) 1,
                observedAt
        );

        CreatePriceRecordRequest nullConfigWithBhk = new CreatePriceRecordRequest(
                "BANER",
                null,
                "ADMIN_ENTRY",
                TransactionType.RENT,
                new BigDecimal("18000.00"),
                CarpetAreaStatus.UNKNOWN,
                null,
                null,
                (short) 1,
                observedAt
        );

        assertThrows(BusinessValidationException.class,
                () -> priceAnalyticsService.createPriceRecord(missingBhkCount));
        assertThrows(BusinessValidationException.class,
                () -> priceAnalyticsService.createPriceRecord(studioWithBhk));
        assertThrows(BusinessValidationException.class,
                () -> priceAnalyticsService.createPriceRecord(nullConfigWithBhk));
    }

    @Test
    void getLocalitySummary_validInputs_returnsAnalyticsSummary() {
        PriceAnalyticsSummaryDto expected = new PriceAnalyticsSummaryDto(
                "LOCALITY",
                "BANER",
                "Baner",
                null,
                null,
                TransactionType.RENT,
                (short) 2,
                3L,
                new BigDecimal("28000.00"),
                new BigDecimal("36000.00"),
                new BigDecimal("32000.00"),
                new BigDecimal("32000.00"),
                new BigDecimal("34.78"),
                observedAt
        );

        when(geographyService.requireLocalityByCode("baner")).thenReturn(baner);
        when(priceAnalyticsRepository.summarizeByLocality(
                1L, "BANER", "Baner", TransactionType.RENT, (short) 2
        )).thenReturn(expected);

        PriceAnalyticsSummaryDto result = priceAnalyticsService.getLocalitySummary(
                "baner", TransactionType.RENT, (short) 2
        );

        assertEquals("LOCALITY", result.scopeType());
        assertEquals(3L, result.recordCount());
        assertEquals(new BigDecimal("32000.00"), result.medianPriceInr());
    }

    @Test
    void getLocalitySummary_nonPositiveBhk_throwsBusinessValidationException() {
        assertThrows(BusinessValidationException.class,
                () -> priceAnalyticsService.getLocalitySummary("BANER", TransactionType.RENT, (short) 0));
        verifyNoInteractions(priceAnalyticsRepository);
    }

    @Test
    void getSocietySummary_validInputs_returnsSocietySummary() {
        PriceAnalyticsSummaryDto expected = new PriceAnalyticsSummaryDto(
                "SOCIETY",
                "BANER",
                "Baner",
                10L,
                "Solitaire Residency",
                TransactionType.SALE,
                null,
                2L,
                new BigDecimal("9200000.00"),
                new BigDecimal("10800000.00"),
                new BigDecimal("10000000.00"),
                new BigDecimal("10000000.00"),
                new BigDecimal("10526.32"),
                observedAt
        );

        when(societyService.requireSocietyById(10L)).thenReturn(banerSociety);
        when(priceAnalyticsRepository.summarizeBySociety(
                10L, "Solitaire Residency", "BANER", "Baner", TransactionType.SALE, null
        )).thenReturn(expected);

        PriceAnalyticsSummaryDto result = priceAnalyticsService.getSocietySummary(
                10L, TransactionType.SALE, null
        );

        assertEquals("SOCIETY", result.scopeType());
        assertEquals(10L, result.societyId());
        assertEquals("Solitaire Residency", result.societyName());
    }

    @Test
    void listPriceRecordsForModeration_returnsPagedDtos() {
        PriceRecord record = buildPriceRecord(55L, baner, null, PriceVerificationStatus.PENDING);
        when(priceRecordRepository.findByVerificationStatus(
                eq(PriceVerificationStatus.PENDING),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(record)));

        PageResponse<PriceRecordDto> page = priceAnalyticsService.listPriceRecordsForModeration(
                PriceVerificationStatus.PENDING, 0, 20
        );

        assertEquals(1, page.items().size());
        assertEquals(55L, page.items().get(0).id());
        assertEquals(PriceVerificationStatus.PENDING, page.items().get(0).verificationStatus());
    }

    @Test
    void verifyAndRejectPriceRecord_transitionsAndRejectsInvalidStates() {
        PriceRecord pending = buildPriceRecord(70L, baner, banerSociety, PriceVerificationStatus.PENDING);
        when(priceRecordRepository.findDetailedById(70L)).thenReturn(Optional.of(pending));
        when(priceRecordRepository.save(pending)).thenReturn(pending);

        PriceRecordDto verified = priceAnalyticsService.verifyPriceRecord(70L);
        assertEquals(PriceVerificationStatus.VERIFIED, verified.verificationStatus());

        assertThrows(BusinessValidationException.class,
                () -> priceAnalyticsService.verifyPriceRecord(70L));
        assertThrows(BusinessValidationException.class,
                () -> priceAnalyticsService.rejectPriceRecord(70L));

        PriceRecord pendingToReject = buildPriceRecord(71L, baner, null, PriceVerificationStatus.UNVERIFIED);
        when(priceRecordRepository.findDetailedById(71L)).thenReturn(Optional.of(pendingToReject));
        when(priceRecordRepository.save(pendingToReject)).thenReturn(pendingToReject);

        PriceRecordDto rejected = priceAnalyticsService.rejectPriceRecord(71L);
        assertEquals(PriceVerificationStatus.REJECTED, rejected.verificationStatus());
    }

    @Test
    void verifyPriceRecord_missingId_throwsResourceNotFoundException() {
        when(priceRecordRepository.findDetailedById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> priceAnalyticsService.verifyPriceRecord(999L));
    }

    private PriceRecord buildPriceRecord(
            Long id,
            Locality locality,
            Society society,
            PriceVerificationStatus status
    ) {
        PriceRecord record = new PriceRecord(
                locality,
                society,
                dataSource,
                TransactionType.RENT,
                new BigDecimal("31000.00"),
                CarpetAreaStatus.KNOWN,
                new BigDecimal("900.00"),
                RoomConfiguration.BHK,
                (short) 2,
                observedAt
        );
        ReflectionTestUtils.setField(record, "id", id);
        ReflectionTestUtils.setField(record, "verificationStatus", status);
        return record;
    }

    private Locality createLocality(Long id, String code, String name) {
        Locality locality = org.mockito.Mockito.mock(Locality.class, withSettings().lenient());
        when(locality.getId()).thenReturn(id);
        when(locality.getLocalityCode()).thenReturn(code);
        when(locality.getLocalityName()).thenReturn(name);
        return locality;
    }

    private Society createSociety(Long id, String name, Locality locality) {
        Society society = org.mockito.Mockito.mock(Society.class, withSettings().lenient());
        when(society.getId()).thenReturn(id);
        when(society.getSocietyName()).thenReturn(name);
        when(society.getLocality()).thenReturn(locality);
        return society;
    }

    private DataSource createDataSource(Long id, String code, String name) {
        DataSource source = org.mockito.Mockito.mock(DataSource.class, withSettings().lenient());
        when(source.getId()).thenReturn(id);
        when(source.getSourceCode()).thenReturn(code);
        when(source.getSourceName()).thenReturn(name);
        return source;
    }
}
