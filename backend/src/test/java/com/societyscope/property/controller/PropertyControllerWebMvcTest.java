
package com.societyscope.property.controller;

import com.societyscope.infrastructure.exception.GlobalExceptionHandler;
import com.societyscope.infrastructure.security.JwtService;
import com.societyscope.infrastructure.security.RestAccessDeniedHandler;
import com.societyscope.infrastructure.security.RestAuthenticationEntryPoint;
import com.societyscope.infrastructure.security.SecurityConfig;
import com.societyscope.infrastructure.web.PageResponse;
import com.societyscope.property.dto.PropertySummaryDto;
import com.societyscope.property.service.PropertyService;

import com.societyscope.user.service.SocietyScopeUserDetailsService;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PropertyController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class PropertyControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PropertyService propertyService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private SocietyScopeUserDetailsService societyScopeUserDetailsService;

    @MockitoBean
    private RestAuthenticationEntryPoint restAuthenticationEntryPoint;

    @MockitoBean
    private RestAccessDeniedHandler restAccessDeniedHandler;

    // ----------------------------------------------------
    // 1. Invalid enum should return 400
    // ----------------------------------------------------

    @Test
    @WithMockUser
    void createProperty_shouldReturn400ForInvalidEnum() throws Exception {

        mockMvc.perform(post("/api/v1/properties")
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
    @WithMockUser
    void createProperty_shouldReturn400ForEmptyRequest() throws Exception {

        mockMvc.perform(post("/api/v1/properties")
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isArray());

        verifyNoInteractions(propertyService);
    }

    // ----------------------------------------------------
    // 3. Approved property listing should return 200
    // ----------------------------------------------------

    @Test
    @WithMockUser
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
}
