
package com.societyscope.society.controller;

import com.societyscope.infrastructure.exception.GlobalExceptionHandler;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.security.JwtService;
import com.societyscope.infrastructure.security.RestAccessDeniedHandler;
import com.societyscope.infrastructure.security.RestAuthenticationEntryPoint;
import com.societyscope.infrastructure.security.SecurityConfig;
import com.societyscope.society.dto.CreateSocietyRequest;
import com.societyscope.society.dto.SocietyDto;
import com.societyscope.society.dto.UpdateSocietyRequest;
import com.societyscope.society.entity.VerificationStatus;
import com.societyscope.society.service.SocietyService;

import com.societyscope.user.service.SocietyScopeUserDetailsService;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SocietyController.class)
@Import({
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class SocietyControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SocietyService societyService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private SocietyScopeUserDetailsService societyScopeUserDetailsService;

    // ----------------------------------------------------
    // 1. Valid POST should return 201 Created
    // ----------------------------------------------------

    @Test
    @WithMockUser
    void createSociety_shouldReturn201WhenRequestIsValid() throws Exception {

        SocietyDto response = new SocietyDto(
                10L,
                "Green Valley",
                VerificationStatus.PENDING,
                BigDecimal.valueOf(15),
                "HINJEWADI",
                "Hinjewadi",
                "PUNE",
                "PUNE_METRO",
                Instant.now(),
                Instant.now(),
                null,
                null
        );

        when(societyService.createSociety(any(CreateSocietyRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/societies")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "localityCode": "HINJEWADI",
                                    "societyName": "Green Valley",
                                    "coordinateAccuracyM": 15
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        "Location",
                        org.hamcrest.Matchers.endsWith("/api/v1/societies/10")
                ))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.societyName").value("Green Valley"))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"));

        verify(societyService).createSociety(any(CreateSocietyRequest.class));
    }

    // ----------------------------------------------------
    // 2. Invalid fields should return 400
    // ----------------------------------------------------

    @Test
    @WithMockUser
    void createSociety_shouldReturn400WhenFieldsAreInvalid() throws Exception {

        mockMvc.perform(post("/api/v1/societies")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "localityCode": "",
                                    "societyName": "",
                                    "coordinateAccuracyM": -5
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isArray())
                .andExpect(jsonPath("$.fieldErrors.length()").value(3));

        verifyNoInteractions(societyService);
    }

    // ----------------------------------------------------
    // 3. Malformed JSON should return 400
    // ----------------------------------------------------

    @Test
    @WithMockUser
    void createSociety_shouldReturn400WhenJsonIsMalformed() throws Exception {

        mockMvc.perform(post("/api/v1/societies")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "localityCode": "HINJEWADI",
                                    "societyName":
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Malformed JSON request body or invalid field format"
                ));

        verifyNoInteractions(societyService);
    }

    // ----------------------------------------------------
    // 4. Missing society should return 404
    // ----------------------------------------------------

    @Test
    void getSocietyById_shouldReturn404WhenSocietyDoesNotExist()
            throws Exception {

        when(societyService.getSocietyById(999L))
                .thenThrow(new ResourceNotFoundException(
                        "Society not found with id: 999"
                ));

        mockMvc.perform(get("/api/v1/societies/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        verify(societyService).getSocietyById(999L);
    }

    // ----------------------------------------------------
    // 5. Invalid ID path variable should return 400
    // ----------------------------------------------------

    @Test
    void getSocietyById_shouldReturn400WhenIdIsNotNumeric()
            throws Exception {

        mockMvc.perform(get("/api/v1/societies/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Invalid value for parameter 'id'"
                ));

        verifyNoInteractions(societyService);
    }

    // ----------------------------------------------------
    // 6. RBAC checks for PATCH /api/v1/societies/{id}
    // ----------------------------------------------------

    @Test
    void updateSociety_shouldReturn401WhenUnauthenticated() throws Exception {

        mockMvc.perform(patch("/api/v1/societies/10")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "localityCode": "HINJEWADI",
                                    "societyName": "Updated Society",
                                    "coordinateAccuracyM": 10.00
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(societyService);
    }

    @Test
    @WithMockUser(roles = "USER")
    void updateSociety_shouldReturn403WhenAuthenticatedAsUser() throws Exception {

        mockMvc.perform(patch("/api/v1/societies/10")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "localityCode": "HINJEWADI",
                                    "societyName": "Updated Society",
                                    "coordinateAccuracyM": 10.00
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(societyService);
    }

    @Test
    @WithMockUser(roles = "MODERATOR")
    void updateSociety_shouldReturn200WhenAuthenticatedAsModerator() throws Exception {

        SocietyDto updated = new SocietyDto(
                10L,
                "Updated Society",
                VerificationStatus.PENDING,
                BigDecimal.valueOf(10),
                "HINJEWADI",
                "Hinjewadi",
                "PMRDA",
                "IN-MH-PMR",
                Instant.now(),
                Instant.now(),
                null,
                null
        );

        when(societyService.updateSociety(eq(10L), any(UpdateSocietyRequest.class)))
                .thenReturn(updated);

        mockMvc.perform(patch("/api/v1/societies/10")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "localityCode": "HINJEWADI",
                                    "societyName": "Updated Society",
                                    "coordinateAccuracyM": 10.00
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.societyName").value("Updated Society"));

        verify(societyService).updateSociety(eq(10L), any(UpdateSocietyRequest.class));
    }

    @Test
    @WithMockUser(roles = "USER")
    void updateSocietyLocation_shouldReturn403ForRegularUser() throws Exception {

        mockMvc.perform(put("/api/v1/societies/10/location")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "latitude": 18.5913,
                                    "longitude": 73.7389
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(societyService);
    }

    @Test
    @WithMockUser(roles = "MODERATOR")
    void updateSocietyLocation_shouldReturn200ForModerator() throws Exception {

        SocietyDto updated = new SocietyDto(
                10L,
                "Updated Society",
                VerificationStatus.PENDING,
                BigDecimal.valueOf(10),
                "HINJEWADI",
                "Hinjawadi",
                "PMRDA",
                "IN-MH-PMR",
                Instant.now(),
                Instant.now(),
                18.5913,
                73.7389
        );

        when(societyService.updateSocietyLocation(10L, 18.5913, 73.7389))
                .thenReturn(updated);

        mockMvc.perform(put("/api/v1/societies/10/location")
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

        verify(societyService).updateSocietyLocation(10L, 18.5913, 73.7389);
    }
}
