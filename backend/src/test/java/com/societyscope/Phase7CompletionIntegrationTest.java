package com.societyscope;

import com.societyscope.analytics.dto.CreatePriceRecordRequest;
import com.societyscope.analytics.dto.PriceAnalyticsSummaryDto;
import com.societyscope.analytics.dto.PriceRecordDto;
import com.societyscope.analytics.entity.PriceVerificationStatus;
import com.societyscope.analytics.entity.TransactionType;
import com.societyscope.analytics.service.PriceAnalyticsService;
import com.societyscope.bookmark.dto.SavedPropertyDto;
import com.societyscope.bookmark.dto.SavedSocietyDto;
import com.societyscope.bookmark.service.BookmarkService;
import com.societyscope.geospatial.entity.Locality;
import com.societyscope.geospatial.repository.LocalityRepository;
import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ConflictException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.property.dto.CreatePropertyRequest;
import com.societyscope.property.dto.PropertyContactDto;
import com.societyscope.property.dto.PropertyDetailDto;
import com.societyscope.property.dto.UpsertPropertyContactRequest;
import com.societyscope.property.entity.CarpetAreaStatus;
import com.societyscope.property.entity.PreferredContactMethod;
import com.societyscope.property.entity.PropertyType;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.property.service.PropertyService;
import com.societyscope.society.entity.Society;
import com.societyscope.society.repository.SocietyRepository;
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.User;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase7CompletionIntegrationTest {

    @Autowired
    private PriceAnalyticsService priceAnalyticsService;

    @Autowired
    private BookmarkService bookmarkService;

    @Autowired
    private PropertyService propertyService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private LocalityRepository localityRepository;

    @Autowired
    private SocietyRepository societyRepository;

    @Autowired
    private NamedParameterJdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Test
    void priceAnalytics_calculatesPercentileMedianAndExcludesPendingAndSampleRows() {
        Locality kharadi = localityRepository.findByLocalityCodeIgnoreCase("KHARADI").orElseThrow();
        Society society = societyRepository.saveAndFlush(
                new Society(kharadi, "Phase7 Analytics Heights", new BigDecimal("10.00"))
        );

        Instant t1 = Instant.parse("2026-11-01T10:00:00Z");
        Instant t2 = Instant.parse("2026-11-15T10:00:00Z");
        Instant t3 = Instant.parse("2026-12-01T10:00:00Z");
        Instant t4 = Instant.parse("2026-12-10T10:00:00Z");

        // Verified 2 BHK RENT records for the test society:
        // prices: [20000, 24000, 30000, 100000] -> avg = 43500.00, PERCENTILE_CONT(0.5) median = 27000.00
        // KNOWN areas: [800, 1000, 2000] -> Rs/sqft: [25.00, 30.00, 50.00] -> avg = 35.00
        createAndVerifyRent(society.getId(), "20000.00", CarpetAreaStatus.KNOWN, "800.00", (short) 2, t1);
        createAndVerifyRent(society.getId(), "24000.00", CarpetAreaStatus.UNKNOWN, null, (short) 2, t2);
        createAndVerifyRent(society.getId(), "30000.00", CarpetAreaStatus.KNOWN, "1000.00", (short) 2, t3);
        createAndVerifyRent(society.getId(), "100000.00", CarpetAreaStatus.KNOWN, "2000.00", (short) 2, t4);

        // Verified 3 BHK SALE record in the same society (must not leak into RENT summary)
        PriceRecordDto saleRecord = priceAnalyticsService.createPriceRecord(new CreatePriceRecordRequest(
                "KHARADI",
                society.getId(),
                "ADMIN_ENTRY",
                TransactionType.SALE,
                new BigDecimal("9000000.00"),
                CarpetAreaStatus.KNOWN,
                new BigDecimal("1200.00"),
                RoomConfiguration.BHK,
                (short) 3,
                t4
        ));
        priceAnalyticsService.verifyPriceRecord(saleRecord.id());

        // Pending RENT record (must be excluded from analytics)
        PriceRecordDto pendingRecord = priceAnalyticsService.createPriceRecord(new CreatePriceRecordRequest(
                "KHARADI",
                society.getId(),
                "ADMIN_ENTRY",
                TransactionType.RENT,
                new BigDecimal("500000.00"),
                CarpetAreaStatus.KNOWN,
                new BigDecimal("1000.00"),
                RoomConfiguration.BHK,
                (short) 2,
                t4
        ));

        // Rejected RENT record cannot later be verified
        PriceRecordDto rejected = priceAnalyticsService.rejectPriceRecord(pendingRecord.id());
        assertEquals(PriceVerificationStatus.REJECTED, rejected.verificationStatus());
        assertThrows(BusinessValidationException.class,
                () -> priceAnalyticsService.verifyPriceRecord(pendingRecord.id()));

        // Verified sample RENT row (must also be excluded via is_sample_data = FALSE)
        PriceRecordDto sampleRecord = priceAnalyticsService.createPriceRecord(new CreatePriceRecordRequest(
                "KHARADI",
                society.getId(),
                "ADMIN_ENTRY",
                TransactionType.RENT,
                new BigDecimal("600000.00"),
                CarpetAreaStatus.KNOWN,
                new BigDecimal("1000.00"),
                RoomConfiguration.BHK,
                (short) 2,
                t4
        ));
        priceAnalyticsService.verifyPriceRecord(sampleRecord.id());
        // Flush and detach Hibernate state first so the raw JDBC update is not overwritten by a full-row entity flush.
        entityManager.flush();
        entityManager.clear();

        jdbcTemplate.update(
                "UPDATE price_records SET is_sample_data = TRUE WHERE id = :id",
                new MapSqlParameterSource("id", sampleRecord.id())
        );

        PriceAnalyticsSummaryDto rentSummary = priceAnalyticsService.getSocietySummary(
                society.getId(), TransactionType.RENT, (short) 2
        );

        assertEquals("SOCIETY", rentSummary.scopeType());
        assertEquals("KHARADI", rentSummary.localityCode());
        assertEquals(society.getId(), rentSummary.societyId());
        assertEquals(4L, rentSummary.recordCount());
        assertEquals(0, new BigDecimal("20000.00").compareTo(rentSummary.minPriceInr()));
        assertEquals(0, new BigDecimal("100000.00").compareTo(rentSummary.maxPriceInr()));
        assertEquals(0, new BigDecimal("43500.00").compareTo(rentSummary.avgPriceInr()));
        assertEquals(0, new BigDecimal("27000.00").compareTo(rentSummary.medianPriceInr()));
        assertEquals(0, new BigDecimal("35.00").compareTo(rentSummary.avgPricePerSqftInr()));
        assertEquals(t4, rentSummary.latestObservedAt());

        PriceAnalyticsSummaryDto saleSummary = priceAnalyticsService.getSocietySummary(
                society.getId(), TransactionType.SALE, (short) 3
        );
        assertEquals(1L, saleSummary.recordCount());
        assertEquals(0, new BigDecimal("9000000.00").compareTo(saleSummary.medianPriceInr()));
        assertEquals(0, new BigDecimal("7500.00").compareTo(saleSummary.avgPricePerSqftInr()));
    }

    @Test
    void bookmarks_enforceUniquenessPendingVisibilityAndUserIsolation() {
        Locality kharadi = localityRepository.findByLocalityCodeIgnoreCase("KHARADI").orElseThrow();
        Society society = societyRepository.saveAndFlush(
                new Society(kharadi, "Phase7 Bookmark Gardens", new BigDecimal("12.00"))
        );

        User owner = saveUser("owner.p7bm@societyscope.dev", UserRole.USER);
        User otherUser = saveUser("other.p7bm@societyscope.dev", UserRole.USER);
        AuthenticatedUser ownerPrincipal = toPrincipal(owner);
        AuthenticatedUser otherPrincipal = toPrincipal(otherUser);

        PropertyDetailDto pendingProperty = propertyService.createProperty(
                new CreatePropertyRequest(
                        "KHARADI",
                        society.getId(),
                        "Phase7 Pending Bookmark Flat",
                        PropertyType.APARTMENT,
                        RoomConfiguration.BHK,
                        (short) 2,
                        CarpetAreaStatus.KNOWN,
                        new BigDecimal("900.00"),
                        new BigDecimal("29000.00"),
                        null,
                        null,
                        "Near EON IT Park",
                        Set.of()
                ),
                owner.getId()
        );

        // Other user cannot bookmark someone else's PENDING_REVIEW listing -> 404 semantics
        assertThrows(ResourceNotFoundException.class,
                () -> bookmarkService.saveProperty(pendingProperty.id(), otherPrincipal, "Trying to peek"));

        // Owner can bookmark their own pending listing, once only
        SavedPropertyDto savedProperty = bookmarkService.saveProperty(
                pendingProperty.id(), ownerPrincipal, "Owner draft shortlist"
        );
        assertEquals(pendingProperty.id(), savedProperty.propertyId());
        assertEquals("Owner draft shortlist", savedProperty.note());

        assertThrows(ConflictException.class,
                () -> bookmarkService.saveProperty(pendingProperty.id(), ownerPrincipal, "Duplicate"));

        // Society bookmark uniqueness & cross-user isolation
        SavedSocietyDto ownerSocietyBookmark = bookmarkService.saveSociety(
                society.getId(), ownerPrincipal, "Close to office"
        );
        assertEquals(society.getId(), ownerSocietyBookmark.societyId());

        assertThrows(ConflictException.class,
                () -> bookmarkService.saveSociety(society.getId(), ownerPrincipal, "Duplicate"));

        bookmarkService.saveSociety(society.getId(), otherPrincipal, "Other user's note");

        // Deleting owner's bookmark leaves otherUser's bookmark untouched
        bookmarkService.removeSavedSociety(society.getId(), ownerPrincipal);
        assertThrows(ResourceNotFoundException.class,
                () -> bookmarkService.removeSavedSociety(society.getId(), ownerPrincipal));

        PageResponse<SavedSocietyDto> otherBookmarks = bookmarkService.listSavedSocieties(otherPrincipal, 0, 10);
        assertEquals(1, otherBookmarks.items().size());
        assertEquals("Other user's note", otherBookmarks.items().get(0).note());
    }

    @Test
    void propertyContacts_enforceOwnershipPendingVisibilityAndPiiIsolation() {
        User owner = saveUser("owner.p7contact@societyscope.dev", UserRole.USER);
        User otherUser = saveUser("other.p7contact@societyscope.dev", UserRole.USER);
        User moderator = saveUser("mod.p7contact@societyscope.dev", UserRole.MODERATOR);

        AuthenticatedUser ownerPrincipal = toPrincipal(owner);
        AuthenticatedUser otherPrincipal = toPrincipal(otherUser);
        AuthenticatedUser moderatorPrincipal = toPrincipal(moderator);

        PropertyDetailDto pendingProperty = propertyService.createProperty(
                new CreatePropertyRequest(
                        "KHARADI",
                        null,
                        "Phase7 Contact Privacy Flat",
                        PropertyType.APARTMENT,
                        RoomConfiguration.BHK,
                        (short) 2,
                        CarpetAreaStatus.KNOWN,
                        new BigDecimal("880.00"),
                        new BigDecimal("27500.00"),
                        null,
                        null,
                        "Quiet lane",
                        Set.of()
                ),
                owner.getId()
        );

        UpsertPropertyContactRequest contactRequest = new UpsertPropertyContactRequest(
                "Aarav Kulkarni",
                "+91-9876543210",
                "aarav.owner@societyscope.dev",
                PreferredContactMethod.EITHER
        );

        // Non-owner regular user cannot create or modify contact info -> 403
        assertThrows(AccessDeniedException.class,
                () -> propertyService.upsertPropertyContact(pendingProperty.id(), contactRequest, otherPrincipal));

        // Owner creates contact info
        PropertyContactDto created = propertyService.upsertPropertyContact(
                pendingProperty.id(), contactRequest, ownerPrincipal
        );
        assertEquals(pendingProperty.id(), created.propertyId());
        assertEquals("Aarav Kulkarni", created.contactName());
        assertEquals(PreferredContactMethod.EITHER, created.preferredContactMethod());

        // Non-owner cannot read contact info for a hidden PENDING_REVIEW listing -> 404
        assertThrows(ResourceNotFoundException.class,
                () -> propertyService.getPropertyContact(pendingProperty.id(), otherPrincipal));

        // Owner and moderator can read stored PII contact details
        PropertyContactDto ownerRead = propertyService.getPropertyContact(pendingProperty.id(), ownerPrincipal);
        PropertyContactDto modRead = propertyService.getPropertyContact(pendingProperty.id(), moderatorPrincipal);
        assertEquals("+91-9876543210", ownerRead.phoneNumber());
        assertEquals("aarav.owner@societyscope.dev", modRead.email());

        // Owner updates contact info in place
        PropertyContactDto updated = propertyService.upsertPropertyContact(
                pendingProperty.id(),
                new UpsertPropertyContactRequest(
                        "Aarav K.",
                        "+91-9999900000",
                        null,
                        PreferredContactMethod.PHONE
                ),
                ownerPrincipal
        );
        assertEquals("Aarav K.", updated.contactName());
        assertEquals("+91-9999900000", updated.phoneNumber());
        assertNull(updated.email());
        assertEquals(PreferredContactMethod.PHONE, updated.preferredContactMethod());
    }

    private void createAndVerifyRent(
            Long societyId,
            String priceInr,
            CarpetAreaStatus areaStatus,
            String areaSqft,
            short bhk,
            Instant observedAt
    ) {
        PriceRecordDto created = priceAnalyticsService.createPriceRecord(new CreatePriceRecordRequest(
                "KHARADI",
                societyId,
                "ADMIN_ENTRY",
                TransactionType.RENT,
                new BigDecimal(priceInr),
                areaStatus,
                areaSqft != null ? new BigDecimal(areaSqft) : null,
                RoomConfiguration.BHK,
                bhk,
                observedAt
        ));
        priceAnalyticsService.verifyPriceRecord(created.id());
    }

    private User saveUser(String email, UserRole role) {
        return userRepository.saveAndFlush(new User("Test User", email, "$2a$10$dummyhash", role));
    }

    private AuthenticatedUser toPrincipal(User user) {
        return new AuthenticatedUser(
                user.getId(),
                user.getEmailNormalized(),
                user.getPasswordHash(),
                user.getRole(),
                AccountStatus.ACTIVE
        );
    }
}
