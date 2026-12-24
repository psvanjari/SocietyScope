package com.societyscope.user.controller;

import com.societyscope.infrastructure.exception.ConflictException;
import com.societyscope.infrastructure.exception.GlobalExceptionHandler;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.security.JwtService;
import com.societyscope.infrastructure.security.RestAccessDeniedHandler;
import com.societyscope.infrastructure.security.RestAuthenticationEntryPoint;
import com.societyscope.infrastructure.security.SecurityConfig;
import com.societyscope.user.dto.AuthResponse;
import com.societyscope.user.dto.RegisterRequest;
import com.societyscope.user.dto.UserSummaryDto;
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.service.AuthService;
import com.societyscope.user.service.SocietyScopeUserDetailsService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class AuthControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private SocietyScopeUserDetailsService userDetailsService;

    @Test
    void register_validRequest_returns201WhenUnauthenticated() throws Exception {
        UserSummaryDto user = new UserSummaryDto(
                7L, "Aarav Kulkarni", "aarav@example.com", UserRole.USER, AccountStatus.ACTIVE, null
        );
        when(authService.register(any(RegisterRequest.class))).thenReturn(
                new AuthResponse("registration-jwt", "Bearer", 3600L, user)
        );

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Aarav Kulkarni",
                                  "email": "aarav@example.com",
                                  "password": "StrongPassword123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").value("registration-jwt"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(3600))
                .andExpect(jsonPath("$.user.id").value(7))
                .andExpect(jsonPath("$.user.email").value("aarav@example.com"));

        verify(authService).register(any(RegisterRequest.class));
    }

    @Test
    void register_invalidFields_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "   ",
                                  "email": "not-an-email",
                                  "password": "1234567"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field").value(
                        containsInAnyOrder("email", "fullName", "password")
                ));

        verifyNoInteractions(authService);
    }

    @Test
    void register_conflict_returns409ApiError() throws Exception {
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new ConflictException("An account with this email already exists"));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Aarav Kulkarni",
                                  "email": "aarav@example.com",
                                  "password": "StrongPassword123"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void login_badCredentials_returns401ApiError() throws Exception {
        when(authService.login(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "aarav@example.com",
                                  "password": "wrong-password"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void getCurrentUser_unauthenticated_returns401ApiError() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(authService);
    }

    @Test
    void getCurrentUser_authenticated_returns200UserSummary() throws Exception {
        AuthenticatedUser authenticatedUser = new AuthenticatedUser(
                42L, "aarav@example.com", "encoded-password", UserRole.USER, AccountStatus.ACTIVE
        );
        when(authService.getCurrentUser(authenticatedUser)).thenReturn(new UserSummaryDto(
                42L, "Aarav Kulkarni", "aarav@example.com", UserRole.USER, AccountStatus.ACTIVE,
                Instant.parse("2026-01-10T10:15:30Z")
        ));

        mockMvc.perform(get("/api/v1/auth/me").with(user(authenticatedUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.email").value("aarav@example.com"))
                .andExpect(jsonPath("$.role").value("USER"));

        verify(authService).getCurrentUser(authenticatedUser);
    }
}
