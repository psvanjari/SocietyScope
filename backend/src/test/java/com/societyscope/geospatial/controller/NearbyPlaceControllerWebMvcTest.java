package com.societyscope.geospatial.controller;

import com.societyscope.geospatial.dto.CreateNearbyPlaceRequest;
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
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.service.SocietyScopeUserDetailsService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NearbyPlaceController.class)
@Import({
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class NearbyPlaceControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NearbyPlaceService nearbyPlaceService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private SocietyScopeUserDetailsService societyScopeUserDetailsService;

    @Test
    void createNearbyPlace_regularUser_returns403() throws Exception {
        AuthenticatedUser regularUser = new AuthenticatedUser(
                42L, "user@societyscope.dev", "hash", UserRole.USER, AccountStatus.ACTIVE
        );

        mockMvc.perform(post("/api/v1/nearby-places")
                        .with(user(regularUser))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "placeName": "Jupiter Hospital",
                                  "placeCategory": "HOSPITAL",
                                  "sourceCode": "OPENSTREETMAP",
                                  "latitude": 18.5605,
                                  "longitude": 73.7875
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(nearbyPlaceService);
    }

    @Test
    void createNearbyPlace_moderator_returns201WithAttribution() throws Exception {
        AuthenticatedUser moderator = new AuthenticatedUser(
                7L, "mod@societyscope.dev", "hash", UserRole.MODERATOR, AccountStatus.ACTIVE
        );
        NearbyPlaceDto created = new NearbyPlaceDto(
                12L,
                "Jupiter Hospital",
                "HOSPITAL",
                PlaceVerificationStatus.PENDING,
                "BANER",
                "Baner",
                "OPENSTREETMAP",
                "OpenStreetMap",
                "ODbL-1.0",
                "© OpenStreetMap contributors",
                18.5605,
                73.7875,
                null,
                Instant.parse("2026-12-26T10:00:00Z")
        );

        when(nearbyPlaceService.createNearbyPlace(any(CreateNearbyPlaceRequest.class))).thenReturn(created);

        mockMvc.perform(post("/api/v1/nearby-places")
                        .with(user(moderator))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "placeName": "Jupiter Hospital",
                                  "placeCategory": "HOSPITAL",
                                  "sourceCode": "OPENSTREETMAP",
                                  "localityCode": "BANER",
                                  "latitude": 18.5605,
                                  "longitude": 73.7875
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.attributionText").value("© OpenStreetMap contributors"))
                .andExpect(jsonPath("$.licenceName").value("ODbL-1.0"));
    }

    @Test
    void searchNearbyPlaces_unauthenticated_returns200() throws Exception {
        NearbyPlaceDto item = new NearbyPlaceDto(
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
                0.245,
                Instant.parse("2026-12-26T10:00:00Z")
        );

        when(nearbyPlaceService.searchNearbyPlaces(18.5590, 73.7868, 3.0, "HOSPITAL", 0, 20))
                .thenReturn(new PageResponse<>(List.of(item), 0, 20, 1, 1, true, true));

        mockMvc.perform(get("/api/v1/nearby-places")
                        .param("latitude", "18.5590")
                        .param("longitude", "73.7868")
                        .param("radiusKm", "3.0")
                        .param("category", "HOSPITAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].distanceKm").value(0.245))
                .andExpect(jsonPath("$.items[0].attributionText").value("© OpenStreetMap contributors"));
    }

    @Test
    void getNearbyPlaceById_unauthenticated_returns200() throws Exception {
        NearbyPlaceDto item = new NearbyPlaceDto(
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
                Instant.parse("2026-12-26T10:00:00Z")
        );

        when(nearbyPlaceService.getNearbyPlaceById(12L, null)).thenReturn(item);

        mockMvc.perform(get("/api/v1/nearby-places/12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.placeName").value("Jupiter Hospital"));
    }
}
