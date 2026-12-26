
package com.societyscope.moderation.controller;

import com.societyscope.analytics.dto.PriceRecordDto;
import com.societyscope.analytics.entity.PriceVerificationStatus;
import com.societyscope.analytics.entity.TransactionType;
import com.societyscope.analytics.service.PriceAnalyticsService;
import com.societyscope.geospatial.dto.NearbyPlaceDto;
import com.societyscope.geospatial.entity.PlaceVerificationStatus;
import com.societyscope.geospatial.service.NearbyPlaceService;
import com.societyscope.infrastructure.exception.GlobalExceptionHandler;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.security.JwtService;
import com.societyscope.infrastructure.security.RestAccessDeniedHandler;
import com.societyscope.infrastructure.security.RestAuthenticationEntryPoint;
import com.societyscope.infrastructure.security.SecurityConfig;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.moderation.dto.ListingReportDto;
import com.societyscope.moderation.service.ModerationService;
import com.societyscope.property.dto.PropertySummaryDto;
import com.societyscope.property.entity.CarpetAreaStatus;
import com.societyscope.property.entity.ListingStatus;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.property.service.PropertyService;
import com.societyscope.society.dto.SocietyDto;
import com.societyscope.society.entity.VerificationStatus;
import com.societyscope.society.service.SocietyService;
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.service.SocietyScopeUserDetailsService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ModerationController.class)
@Import({
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class ModerationControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ModerationService moderationService;

    @MockitoBean
    private PropertyService propertyService;

    @MockitoBean
    private SocietyService societyService;

    @MockitoBean
    private NearbyPlaceService nearbyPlaceService;

    @MockitoBean
    private PriceAnalyticsService priceAnalyticsService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private SocietyScopeUserDetailsService societyScopeUserDetailsService;

    private AuthenticatedUser testUser(Long id, UserRole role) {
        return new AuthenticatedUser(
                id,
                "user" + id + "@societyscope.dev",
                "hash",
                role,
                AccountStatus.ACTIVE
        );
    }

    // 1. Unauthenticated users cannot approve properties.

    @Test
    void approveProperty_shouldReturn401WhenUnauthenticated() throws Exception {

        mockMvc.perform(post("/api/v1/moderation/properties/55/approve")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "latitude": 18.5204,
                                    "longitude": 73.8567,
                                    "reason": "Verified listing"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(moderationService);
        verifyNoInteractions(propertyService);
    }

    // 2. Regular users cannot approve properties.

    @Test
    void approveProperty_shouldReturn403ForRegularUser() throws Exception {

        AuthenticatedUser regularUser = testUser(42L, UserRole.USER);

        mockMvc.perform(post("/api/v1/moderation/properties/55/approve")
                        .with(user(regularUser))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "latitude": 18.5204,
                                    "longitude": 73.8567,
                                    "reason": "Verified listing"
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(moderationService);
        verifyNoInteractions(propertyService);
    }

    // 3. Regular users cannot access the moderation report queue.

    @Test
    void listReports_shouldReturn403ForRegularUser() throws Exception {

        AuthenticatedUser regularUser = testUser(42L, UserRole.USER);

        mockMvc.perform(get("/api/v1/moderation/reports")
                        .with(user(regularUser)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(moderationService);
    }

    // 4. Moderators can access the moderation report queue.

    @Test
    void listReports_shouldReturn200ForModerator() throws Exception {

        AuthenticatedUser moderator = testUser(7L, UserRole.MODERATOR);

        when(moderationService.listReports(null, 0, 20, moderator))
                .thenReturn(Page.empty(PageRequest.of(0, 20)));

        mockMvc.perform(get("/api/v1/moderation/reports")
                        .with(user(moderator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(0));

        verify(moderationService).listReports(
                null,
                0,
                20,
                moderator
        );
    }

    // 5. Invalid listing-report request should return 400.

    @Test
    void createListingReport_shouldReturn400ForEmptyRequest() throws Exception {

        AuthenticatedUser regularUser = testUser(42L, UserRole.USER);

        mockMvc.perform(post("/api/v1/properties/55/reports")
                        .with(user(regularUser))
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isArray());

        verifyNoInteractions(moderationService);
    }

    // 6. Property moderation queue checks

    @Test
    void listProperties_shouldReturn403ForRegularUser() throws Exception {
        AuthenticatedUser regularUser = testUser(42L, UserRole.USER);

        mockMvc.perform(get("/api/v1/moderation/properties")
                        .with(user(regularUser)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(propertyService);
    }

    @Test
    void listProperties_shouldReturn200ForModerator() throws Exception {
        AuthenticatedUser moderator = testUser(7L, UserRole.MODERATOR);

        when(propertyService.listPropertiesByStatus(
                ListingStatus.PENDING_REVIEW, 0, 20, "createdAt", "ASC"
        )).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0, true, true));

        mockMvc.perform(get("/api/v1/moderation/properties")
                        .with(user(moderator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());

        verify(propertyService).listPropertiesByStatus(
                ListingStatus.PENDING_REVIEW, 0, 20, "createdAt", "ASC"
        );
    }

    // 7. Society moderation queue & empty-body verify

    @Test
    void listSocieties_shouldReturn200ForModerator() throws Exception {
        AuthenticatedUser moderator = testUser(7L, UserRole.MODERATOR);

        when(societyService.listSocietiesByStatus(
                VerificationStatus.PENDING, 0, 20, "createdAt", "ASC"
        )).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0, true, true));

        mockMvc.perform(get("/api/v1/moderation/societies")
                        .with(user(moderator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());

        verify(societyService).listSocietiesByStatus(
                VerificationStatus.PENDING, 0, 20, "createdAt", "ASC"
        );
    }

    @Test
    void verifySociety_shouldAllowEmptyRequestBody() throws Exception {
        AuthenticatedUser moderator = testUser(7L, UserRole.MODERATOR);

        SocietyDto verified = new SocietyDto(
                10L,
                "Green Valley",
                VerificationStatus.VERIFIED,
                BigDecimal.valueOf(10),
                "BANER",
                "Baner",
                "PMC",
                "IN-MH-PMR",
                Instant.now(),
                Instant.now(),
                null,
                null
        );

        when(societyService.getSocietyById(10L)).thenReturn(verified);

        mockMvc.perform(post("/api/v1/moderation/societies/10/verify")
                        .with(user(moderator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

        verify(moderationService).verifySociety(10L, null, moderator);
        verify(societyService).getSocietyById(10L);
    }

    // 8. Nearby place verification

    @Test
    void verifyNearbyPlace_shouldReturn200ForModerator() throws Exception {
        AuthenticatedUser moderator = testUser(7L, UserRole.MODERATOR);

        NearbyPlaceDto verified = new NearbyPlaceDto(
                12L,
                "Jupiter Hospital",
                "HOSPITAL",
                PlaceVerificationStatus.VERIFIED,
                "BANER",
                "Baner",
                "OPENSTREETMAP",
                "OpenStreetMap",
                "ODbL-1.0",
                "© OpenStreetMap contributors",
                18.5605,
                73.7875,
                null,
                Instant.now()
        );

        when(moderationService.verifyNearbyPlace(12L, null, moderator)).thenReturn(verified);

        mockMvc.perform(post("/api/v1/moderation/nearby-places/12/verify")
                        .with(user(moderator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.attributionText").value("© OpenStreetMap contributors"));

        verify(moderationService).verifyNearbyPlace(12L, null, moderator);
    }

    // 9. Price record moderation

    @Test
    void listPriceRecords_shouldReturn200ForModerator() throws Exception {
        AuthenticatedUser moderator = testUser(7L, UserRole.MODERATOR);

        PriceRecordDto record = new PriceRecordDto(
                50L,
                "BANER",
                "Baner",
                null,
                null,
                "ADMIN_ENTRY",
                "Admin Entry",
                TransactionType.RENT,
                new BigDecimal("31000.00"),
                CarpetAreaStatus.KNOWN,
                new BigDecimal("900.00"),
                RoomConfiguration.BHK,
                (short) 2,
                Instant.now(),
                PriceVerificationStatus.PENDING,
                Instant.now()
        );

        when(priceAnalyticsService.listPriceRecordsForModeration(PriceVerificationStatus.PENDING, 0, 20))
                .thenReturn(new PageResponse<>(List.of(record), 0, 20, 1L, 1, true, true));

        mockMvc.perform(get("/api/v1/moderation/price-records")
                        .with(user(moderator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(50))
                .andExpect(jsonPath("$.items[0].verificationStatus").value("PENDING"));
    }

    @Test
    void verifyPriceRecord_shouldReturn403ForRegularUserAnd200ForModerator() throws Exception {
        AuthenticatedUser regularUser = testUser(3L, UserRole.USER);
        AuthenticatedUser moderator = testUser(7L, UserRole.MODERATOR);

        mockMvc.perform(post("/api/v1/moderation/price-records/50/verify")
                        .with(user(regularUser)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        PriceRecordDto verified = new PriceRecordDto(
                50L,
                "BANER",
                "Baner",
                null,
                null,
                "ADMIN_ENTRY",
                "Admin Entry",
                TransactionType.RENT,
                new BigDecimal("31000.00"),
                CarpetAreaStatus.KNOWN,
                new BigDecimal("900.00"),
                RoomConfiguration.BHK,
                (short) 2,
                Instant.now(),
                PriceVerificationStatus.VERIFIED,
                Instant.now()
        );

        when(priceAnalyticsService.verifyPriceRecord(50L)).thenReturn(verified);

        mockMvc.perform(post("/api/v1/moderation/price-records/50/verify")
                        .with(user(moderator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

        verify(priceAnalyticsService).verifyPriceRecord(50L);
    }

    @Test
    void rejectPriceRecord_shouldReturn200ForModerator() throws Exception {
        AuthenticatedUser moderator = testUser(7L, UserRole.MODERATOR);

        PriceRecordDto rejected = new PriceRecordDto(
                51L,
                "WAKAD",
                "Wakad",
                null,
                null,
                "ADMIN_ENTRY",
                "Admin Entry",
                TransactionType.SALE,
                new BigDecimal("8500000.00"),
                CarpetAreaStatus.UNKNOWN,
                null,
                RoomConfiguration.BHK,
                (short) 2,
                Instant.now(),
                PriceVerificationStatus.REJECTED,
                Instant.now()
        );

        when(priceAnalyticsService.rejectPriceRecord(51L)).thenReturn(rejected);

        mockMvc.perform(post("/api/v1/moderation/price-records/51/reject")
                        .with(user(moderator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("REJECTED"));

        verify(priceAnalyticsService).rejectPriceRecord(51L);
    }
}
