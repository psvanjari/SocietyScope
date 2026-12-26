package com.societyscope.analytics.controller;

import com.societyscope.analytics.dto.CreatePriceRecordRequest;
import com.societyscope.analytics.dto.PriceAnalyticsSummaryDto;
import com.societyscope.analytics.dto.PriceRecordDto;
import com.societyscope.analytics.entity.PriceVerificationStatus;
import com.societyscope.analytics.entity.TransactionType;
import com.societyscope.analytics.service.PriceAnalyticsService;
import com.societyscope.infrastructure.exception.GlobalExceptionHandler;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.security.JwtService;
import com.societyscope.infrastructure.security.RestAccessDeniedHandler;
import com.societyscope.infrastructure.security.RestAuthenticationEntryPoint;
import com.societyscope.infrastructure.security.SecurityConfig;
import com.societyscope.property.entity.CarpetAreaStatus;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.service.SocietyScopeUserDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PriceAnalyticsController.class)
@Import({
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class PriceAnalyticsControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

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

    @Test
    void createPriceRecord_unauthenticated_returns401Json() throws Exception {
        mockMvc.perform(post("/api/v1/analytics/price-records")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "localityCode": "BANER",
                                  "sourceCode": "ADMIN_ENTRY",
                                  "transactionType": "RENT",
                                  "priceInr": 32000,
                                  "areaStatus": "KNOWN",
                                  "areaSqft": 920,
                                  "roomConfiguration": "BHK",
                                  "bhk": 2,
                                  "observedAt": "2026-12-10T10:15:30Z"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void createPriceRecord_regularUser_returns403Json() throws Exception {
        AuthenticatedUser regularUser = testUser(11L, UserRole.USER);

        mockMvc.perform(post("/api/v1/analytics/price-records")
                        .with(user(regularUser))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "localityCode": "BANER",
                                  "sourceCode": "ADMIN_ENTRY",
                                  "transactionType": "RENT",
                                  "priceInr": 32000,
                                  "areaStatus": "KNOWN",
                                  "areaSqft": 920,
                                  "roomConfiguration": "BHK",
                                  "bhk": 2,
                                  "observedAt": "2026-12-10T10:15:30Z"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(priceAnalyticsService);
    }

    @Test
    void createPriceRecord_moderator_returns201WithLocation() throws Exception {
        AuthenticatedUser moderator = testUser(2L, UserRole.MODERATOR);
        Instant observedAt = Instant.parse("2026-12-10T10:15:30Z");

        PriceRecordDto created = new PriceRecordDto(
                88L,
                "BANER",
                "Baner",
                10L,
                "Solitaire Residency",
                "ADMIN_ENTRY",
                "Admin Entry",
                TransactionType.RENT,
                new BigDecimal("32000.00"),
                CarpetAreaStatus.KNOWN,
                new BigDecimal("920.00"),
                RoomConfiguration.BHK,
                (short) 2,
                observedAt,
                PriceVerificationStatus.PENDING,
                Instant.now()
        );

        when(priceAnalyticsService.createPriceRecord(any(CreatePriceRecordRequest.class)))
                .thenReturn(created);

        mockMvc.perform(post("/api/v1/analytics/price-records")
                        .with(user(moderator))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "localityCode": "BANER",
                                  "societyId": 10,
                                  "sourceCode": "ADMIN_ENTRY",
                                  "transactionType": "RENT",
                                  "priceInr": 32000,
                                  "areaStatus": "KNOWN",
                                  "areaSqft": 920,
                                  "roomConfiguration": "BHK",
                                  "bhk": 2,
                                  "observedAt": "2026-12-10T10:15:30Z"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/analytics/price-records/88"))
                .andExpect(jsonPath("$.id").value(88))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
                .andExpect(jsonPath("$.localityCode").value("BANER"));
    }

    @Test
    void createPriceRecord_invalidBody_returns400ValidationError() throws Exception {
        AuthenticatedUser moderator = testUser(2L, UserRole.MODERATOR);

        mockMvc.perform(post("/api/v1/analytics/price-records")
                        .with(user(moderator))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "localityCode": "",
                                  "sourceCode": "",
                                  "priceInr": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors").isArray());

        verifyNoInteractions(priceAnalyticsService);
    }

    @Test
    void getLocalitySummary_publicEndpoint_returns200() throws Exception {
        PriceAnalyticsSummaryDto summary = new PriceAnalyticsSummaryDto(
                "LOCALITY",
                "BANER",
                "Baner",
                null,
                null,
                TransactionType.RENT,
                (short) 2,
                4L,
                new BigDecimal("26000.00"),
                new BigDecimal("38000.00"),
                new BigDecimal("32000.00"),
                new BigDecimal("31500.00"),
                new BigDecimal("34.50"),
                Instant.parse("2026-12-10T10:15:30Z")
        );

        when(priceAnalyticsService.getLocalitySummary("BANER", TransactionType.RENT, (short) 2))
                .thenReturn(summary);

        mockMvc.perform(get("/api/v1/analytics/localities/BANER/summary")
                        .param("bhk", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scopeType").value("LOCALITY"))
                .andExpect(jsonPath("$.localityCode").value("BANER"))
                .andExpect(jsonPath("$.transactionType").value("RENT"))
                .andExpect(jsonPath("$.recordCount").value(4))
                .andExpect(jsonPath("$.medianPriceInr").value(31500.00));
    }

    @Test
    void getSocietySummary_publicEndpoint_returns200() throws Exception {
        PriceAnalyticsSummaryDto summary = new PriceAnalyticsSummaryDto(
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
                Instant.parse("2026-12-10T10:15:30Z")
        );

        when(priceAnalyticsService.getSocietySummary(10L, TransactionType.SALE, null))
                .thenReturn(summary);

        mockMvc.perform(get("/api/v1/analytics/societies/10/summary")
                        .param("transactionType", "SALE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scopeType").value("SOCIETY"))
                .andExpect(jsonPath("$.societyId").value(10))
                .andExpect(jsonPath("$.transactionType").value("SALE"))
                .andExpect(jsonPath("$.avgPricePerSqftInr").value(10526.32));
    }
}
