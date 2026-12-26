package com.societyscope.search.controller;

import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.GlobalExceptionHandler;
import com.societyscope.infrastructure.security.JwtService;
import com.societyscope.infrastructure.security.RestAccessDeniedHandler;
import com.societyscope.infrastructure.security.RestAuthenticationEntryPoint;
import com.societyscope.infrastructure.security.SecurityConfig;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.property.entity.CarpetAreaStatus;
import com.societyscope.property.entity.ListingStatus;
import com.societyscope.property.entity.PropertyType;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.search.dto.PropertySearchResultDto;
import com.societyscope.search.service.PropertySearchService;
import com.societyscope.user.service.SocietyScopeUserDetailsService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PropertySearchController.class)
@Import({
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class PropertySearchControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PropertySearchService propertySearchService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private SocietyScopeUserDetailsService societyScopeUserDetailsService;

    @Test
    void searchProperties_unauthenticated_returns200WithResults() throws Exception {
        PropertySearchResultDto item = new PropertySearchResultDto(
                7L,
                "2 BHK Near Balewadi High Street",
                PropertyType.APARTMENT,
                RoomConfiguration.BHK,
                (short) 2,
                BigDecimal.valueOf(32000),
                CarpetAreaStatus.KNOWN,
                BigDecimal.valueOf(920),
                null,
                null,
                ListingStatus.APPROVED,
                "BANER",
                "Baner",
                null,
                null,
                18.5590,
                73.7868,
                0.425,
                Instant.parse("2026-12-25T09:01:39Z")
        );

        when(propertySearchService.searchProperties(
                eq("BANER"),
                eq(BigDecimal.valueOf(20000)),
                eq(BigDecimal.valueOf(40000)),
                isNull(),
                isNull(),
                eq((short) 2),
                isNull(),
                isNull(),
                eq(18.5600),
                eq(73.7900),
                eq(5.0),
                eq(0),
                eq(10),
                isNull(),
                isNull()
        )).thenReturn(new PageResponse<>(List.of(item), 0, 10, 1, 1, true, true));

        mockMvc.perform(get("/api/v1/search/properties")
                        .param("localityCode", "BANER")
                        .param("minRentInr", "20000")
                        .param("maxRentInr", "40000")
                        .param("bhk", "2")
                        .param("latitude", "18.5600")
                        .param("longitude", "73.7900")
                        .param("radiusKm", "5.0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(7))
                .andExpect(jsonPath("$.items[0].distanceKm").value(0.425))
                .andExpect(jsonPath("$.items[0].localityCode").value("BANER"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void searchProperties_invalidEnum_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/search/properties")
                        .param("propertyType", "CASTLE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(propertySearchService);
    }

    @Test
    void searchProperties_validationError_returns400ApiError() throws Exception {
        when(propertySearchService.searchProperties(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), eq(5.0), eq(0), eq(10), isNull(), isNull()
        )).thenThrow(new BusinessValidationException(
                "Both latitude and longitude are required when radiusKm is specified."
        ));

        mockMvc.perform(get("/api/v1/search/properties")
                        .param("radiusKm", "5.0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        "Both latitude and longitude are required when radiusKm is specified."
                ));
    }
}
