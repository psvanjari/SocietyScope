
package com.societyscope.property.controller;

import com.societyscope.geospatial.dto.NearbyPlaceDto;
import com.societyscope.geospatial.service.NearbyPlaceService;
import com.societyscope.infrastructure.exception.GlobalExceptionHandler;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.security.JwtService;
import com.societyscope.infrastructure.security.RestAccessDeniedHandler;
import com.societyscope.infrastructure.security.RestAuthenticationEntryPoint;
import com.societyscope.infrastructure.security.SecurityConfig;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.property.dto.CreatePropertyRequest;
import com.societyscope.property.dto.PropertyContactDto;
import com.societyscope.property.dto.PropertyDetailDto;
import com.societyscope.property.dto.PropertySummaryDto;
import com.societyscope.property.dto.UpsertPropertyContactRequest;
import com.societyscope.property.entity.CarpetAreaStatus;
import com.societyscope.property.entity.ListingStatus;
import com.societyscope.property.entity.PreferredContactMethod;
import com.societyscope.property.entity.PropertyType;
import com.societyscope.property.entity.RoomConfiguration;
import com.societyscope.property.service.PropertyService;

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
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PropertyController.class)
@Import({
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class PropertyControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PropertyService propertyService;

    @MockitoBean
    private NearbyPlaceService nearbyPlaceService;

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

    // ----------------------------------------------------
    // 1. Invalid enum should return 400
    // ----------------------------------------------------

    @Test
    void createProperty_shouldReturn400ForInvalidEnum() throws Exception {

        mockMvc.perform(post("/api/v1/properties")
                        .with(user(testUser(42L, UserRole.USER)))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "localityCode": "HINJEWADI",
                                    "propertyTitle": "Test Apartment",
                                    "propertyType": "CASTLE",
                                    "roomConfiguration": "BHK",
                                    "bhk": 2,
                                    "carpetAreaStatus": "KNOWN",
                                    "carpetAreaSqft": 650,
                                    "monthlyRentInr": 20000
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Malformed JSON request body or invalid field format"
                ));

        verifyNoInteractions(propertyService);
    }

    // ----------------------------------------------------
    // 2. Empty request should return 400
    // ----------------------------------------------------

    @Test
    void createProperty_shouldReturn400ForEmptyRequest() throws Exception {

        mockMvc.perform(post("/api/v1/properties")
                        .with(user(testUser(42L, UserRole.USER)))
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isArray());

        verifyNoInteractions(propertyService);
    }

    // ----------------------------------------------------
    // 3. Valid POST should pass authenticated submitter ID
    // ----------------------------------------------------

    @Test
    void createProperty_shouldReturn201AndPassSubmitterUserId() throws Exception {

        PropertyDetailDto created = new PropertyDetailDto(
                55L,
                "2 BHK in Hinjawadi",
                PropertyType.APARTMENT,
                RoomConfiguration.BHK,
                (short) 2,
                BigDecimal.valueOf(22000),
                CarpetAreaStatus.KNOWN,
                BigDecimal.valueOf(700),
                null,
                ListingStatus.PENDING_REVIEW,
                "HINJEWADI",
                "Hinjawadi",
                null,
                null,
                Instant.now(),
                null,
                null,
                "USER_SUBMISSION",
                false,
                List.of(),
                Instant.now(),
                null,
                null
        );

        when(propertyService.createProperty(any(CreatePropertyRequest.class), eq(42L)))
                .thenReturn(created);

        mockMvc.perform(post("/api/v1/properties")
                        .with(user(testUser(42L, UserRole.USER)))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "localityCode": "HINJEWADI",
                                    "propertyTitle": "2 BHK in Hinjawadi",
                                    "propertyType": "APARTMENT",
                                    "roomConfiguration": "BHK",
                                    "bhk": 2,
                                    "carpetAreaStatus": "KNOWN",
                                    "carpetAreaSqft": 700,
                                    "monthlyRentInr": 22000
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(55))
                .andExpect(jsonPath("$.listingStatus").value("PENDING_REVIEW"));

        verify(propertyService).createProperty(any(CreatePropertyRequest.class), eq(42L));
    }

    // ----------------------------------------------------
    // 4. Approved property listing should return 200 publicly
    // ----------------------------------------------------

    @Test
    void listProperties_shouldReturnApprovedProperties() throws Exception {

        PageResponse<PropertySummaryDto> response =
                new PageResponse<>(
                        List.of(),
                        0,
                        10,
                        0,
                        0,
                        true,
                        true
                );

        when(propertyService.listApprovedProperties(
                isNull(),
                eq(0),
                eq(10),
                eq("createdAt"),
                eq("DESC")
        )).thenReturn(response);

        mockMvc.perform(get("/api/v1/properties")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sortBy", "createdAt")
                        .param("sortDir", "DESC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(0));

        verify(propertyService).listApprovedProperties(
                isNull(),
                eq(0),
                eq(10),
                eq("createdAt"),
                eq("DESC")
        );
    }

    // ----------------------------------------------------
    // 5. My properties requires authentication (401 when anon)
    // ----------------------------------------------------

    @Test
    void listMyProperties_shouldReturn401WhenUnauthenticated() throws Exception {

        mockMvc.perform(get("/api/v1/properties/mine"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(propertyService);
    }

    @Test
    void listMyProperties_shouldReturn200ForAuthenticatedOwner() throws Exception {

        PageResponse<PropertySummaryDto> response = new PageResponse<>(
                List.of(),
                0,
                10,
                0,
                0,
                true,
                true
        );

        when(propertyService.listMyProperties(42L, 0, 10, "createdAt", "DESC"))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/properties/mine")
                        .with(user(testUser(42L, UserRole.USER))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());

        verify(propertyService).listMyProperties(42L, 0, 10, "createdAt", "DESC");
    }

    // ----------------------------------------------------
    // 6. Property detail forwards viewer context
    // ----------------------------------------------------

    @Test
    void getPropertyById_shouldPassViewerContext() throws Exception {

        AuthenticatedUser moderator = testUser(7L, UserRole.MODERATOR);

        PropertyDetailDto detail = new PropertyDetailDto(
                55L,
                "Pending Listing",
                PropertyType.APARTMENT,
                RoomConfiguration.BHK,
                (short) 2,
                BigDecimal.valueOf(22000),
                CarpetAreaStatus.KNOWN,
                BigDecimal.valueOf(700),
                null,
                ListingStatus.PENDING_REVIEW,
                "HINJEWADI",
                "Hinjawadi",
                null,
                null,
                Instant.now(),
                null,
                null,
                "USER_SUBMISSION",
                false,
                List.of(),
                Instant.now(),
                null,
                null
        );

        when(propertyService.getPropertyById(55L, moderator))
                .thenReturn(detail);

        mockMvc.perform(get("/api/v1/properties/55")
                        .with(user(moderator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(55))
                .andExpect(jsonPath("$.listingStatus").value("PENDING_REVIEW"));

        verify(propertyService).getPropertyById(55L, moderator);
    }

    // ----------------------------------------------------
    // 7. Update property coordinates
    // ----------------------------------------------------

    @Test
    void updatePropertyLocation_shouldReturn200ForOwner() throws Exception {

        AuthenticatedUser owner = testUser(42L, UserRole.USER);

        PropertyDetailDto updated = new PropertyDetailDto(
                55L,
                "Pending Listing",
                PropertyType.APARTMENT,
                RoomConfiguration.BHK,
                (short) 2,
                BigDecimal.valueOf(22000),
                CarpetAreaStatus.KNOWN,
                BigDecimal.valueOf(700),
                null,
                ListingStatus.PENDING_REVIEW,
                "HINJEWADI",
                "Hinjawadi",
                null,
                null,
                Instant.now(),
                null,
                null,
                "USER_SUBMISSION",
                false,
                List.of(),
                Instant.now(),
                18.5913,
                73.7389
        );

        when(propertyService.updatePropertyLocation(55L, 18.5913, 73.7389, owner))
                .thenReturn(updated);

        mockMvc.perform(put("/api/v1/properties/55/location")
                        .with(user(owner))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "latitude": 18.5913,
                                    "longitude": 73.7389
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latitude").value(18.5913))
                .andExpect(jsonPath("$.longitude").value(73.7389));

        verify(propertyService).updatePropertyLocation(55L, 18.5913, 73.7389, owner);
    }

    // ----------------------------------------------------
    // 8. Property nearby places
    // ----------------------------------------------------

    @Test
    void listNearbyPlacesForProperty_returns200WhenCoordinatesPresent() throws Exception {
        PropertyDetailDto detail = new PropertyDetailDto(
                55L,
                "Approved Flat",
                PropertyType.APARTMENT,
                RoomConfiguration.BHK,
                (short) 2,
                BigDecimal.valueOf(22000),
                CarpetAreaStatus.KNOWN,
                BigDecimal.valueOf(700),
                null,
                ListingStatus.APPROVED,
                "BANER",
                "Baner",
                null,
                null,
                Instant.now(),
                null,
                null,
                "USER_SUBMISSION",
                false,
                List.of(),
                Instant.now(),
                18.5590,
                73.7868
        );

        when(propertyService.getPropertyById(55L, null)).thenReturn(detail);
        when(nearbyPlaceService.searchNearbyPlaces(18.5590, 73.7868, 3.0, null, 0, 20))
                .thenReturn(new PageResponse<NearbyPlaceDto>(List.of(), 0, 20, 0, 0, true, true));

        mockMvc.perform(get("/api/v1/properties/55/nearby-places")
                        .param("radiusKm", "3.0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());

        verify(propertyService).getPropertyById(55L, null);
        verify(nearbyPlaceService).searchNearbyPlaces(18.5590, 73.7868, 3.0, null, 0, 20);
    }

    // ----------------------------------------------------
    // 9. Property private contact endpoints
    // ----------------------------------------------------

    @Test
    void getPropertyContact_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/properties/55/contact"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(propertyService);
    }

    @Test
    void getPropertyContact_authenticated_returns200() throws Exception {
        AuthenticatedUser viewer = testUser(99L, UserRole.USER);
        PropertyContactDto contact = new PropertyContactDto(
                55L,
                "Owner Name",
                "+91-9876543210",
                "owner@example.com",
                PreferredContactMethod.EITHER,
                Instant.now(),
                Instant.now()
        );

        when(propertyService.getPropertyContact(55L, viewer)).thenReturn(contact);

        mockMvc.perform(get("/api/v1/properties/55/contact")
                        .with(user(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactName").value("Owner Name"))
                .andExpect(jsonPath("$.preferredContactMethod").value("EITHER"));

        verify(propertyService).getPropertyContact(55L, viewer);
    }

    @Test
    void upsertPropertyContact_authenticatedOwner_returns200() throws Exception {
        AuthenticatedUser owner = testUser(42L, UserRole.USER);
        PropertyContactDto contact = new PropertyContactDto(
                55L,
                "Owner Name",
                "+91-9876543210",
                null,
                PreferredContactMethod.PHONE,
                Instant.now(),
                Instant.now()
        );

        when(propertyService.upsertPropertyContact(eq(55L), any(UpsertPropertyContactRequest.class), eq(owner)))
                .thenReturn(contact);

        mockMvc.perform(put("/api/v1/properties/55/contact")
                        .with(user(owner))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "contactName": "Owner Name",
                                    "phoneNumber": "+91-9876543210",
                                    "preferredContactMethod": "PHONE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNumber").value("+91-9876543210"));
    }
}
