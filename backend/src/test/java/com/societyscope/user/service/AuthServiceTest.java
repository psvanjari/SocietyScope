package com.societyscope.user.service;

import com.societyscope.infrastructure.exception.BusinessValidationException;
import com.societyscope.infrastructure.exception.ConflictException;
import com.societyscope.infrastructure.exception.ResourceNotFoundException;
import com.societyscope.infrastructure.security.AuthenticatedUser;
import com.societyscope.infrastructure.security.JwtProperties;
import com.societyscope.infrastructure.security.JwtService;
import com.societyscope.user.dto.AuthResponse;
import com.societyscope.user.dto.LoginRequest;
import com.societyscope.user.dto.RegisterRequest;
import com.societyscope.user.dto.UserSummaryDto;
import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.User;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private AuthenticationManager authenticationManager;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository,
                passwordEncoder,
                jwtService,
                new JwtProperties("unused-in-unit-test", 3600L, "societyscope-backend"),
                authenticationManager
        );
    }

    @Test
    void register_validRequest_normalizesEmailHashesPasswordForcesUserRoleAndReturnsToken() {
        RegisterRequest request = new RegisterRequest(
                "  Aarav Kulkarni  ",
                "  Aarav@Example.COM ",
                "StrongPassword123"
        );
        User savedUser = new User(
                "Aarav Kulkarni",
                "aarav@example.com",
                "encoded-password",
                UserRole.USER
        );
        ReflectionTestUtils.setField(savedUser, "id", 17L);

        when(userRepository.existsByEmailNormalized("aarav@example.com")).thenReturn(false);
        when(passwordEncoder.encode("StrongPassword123")).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(jwtService.generateToken(any(AuthenticatedUser.class))).thenReturn("jwt-token");

        AuthResponse response = authService.register(request);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedArgument = userCaptor.getValue();
        assertEquals("aarav@example.com", savedArgument.getEmailNormalized());
        assertEquals("Aarav Kulkarni", savedArgument.getFullName());
        assertEquals(UserRole.USER, savedArgument.getRole());
        assertEquals("encoded-password", savedArgument.getPasswordHash());
        verify(passwordEncoder).encode("StrongPassword123");
        assertEquals("jwt-token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(3600L, response.expiresInSeconds());
        assertEquals(17L, response.user().id());
        assertEquals("aarav@example.com", response.user().email());
    }

    @Test
    void register_duplicateEmail_throwsConflictAndSkipsEncodingAndSave() {
        when(userRepository.existsByEmailNormalized("aarav@example.com")).thenReturn(true);

        assertThrows(ConflictException.class, () -> authService.register(
                new RegisterRequest("Aarav Kulkarni", "  Aarav@Example.COM ", "StrongPassword123")
        ));

        verify(passwordEncoder, never()).encode(any());
        verify(userRepository, never()).save(any());
        verifyNoInteractions(jwtService);
    }

    @Test
    void register_passwordExceeding72Utf8Bytes_throwsBusinessValidation() {
        String password = "₹".repeat(25);
        assertEquals(75, password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);

        assertThrows(BusinessValidationException.class, () -> authService.register(
                new RegisterRequest("Aarav Kulkarni", "aarav@example.com", password)
        ));

        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder, jwtService);
    }

    @Test
    void login_validCredentials_authenticatesNormalizedEmailAndReturnsToken() {
        AuthenticatedUser principal = new AuthenticatedUser(
                21L, "aarav@example.com", "encoded-password", UserRole.USER, AccountStatus.ACTIVE
        );
        Authentication authenticated = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities()
        );
        User user = new User("Aarav Kulkarni", "aarav@example.com", "encoded-password", UserRole.USER);
        ReflectionTestUtils.setField(user, "id", 21L);
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authenticated);
        when(userRepository.findById(21L)).thenReturn(Optional.of(user));
        when(jwtService.generateToken(principal)).thenReturn("login-jwt");

        AuthResponse response = authService.login(new LoginRequest("  Aarav@Example.COM ", "plain-password"));

        ArgumentCaptor<Authentication> authenticationCaptor = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(authenticationCaptor.capture());
        assertEquals("aarav@example.com", authenticationCaptor.getValue().getPrincipal());
        assertEquals("plain-password", authenticationCaptor.getValue().getCredentials());
        assertEquals("login-jwt", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(3600L, response.expiresInSeconds());
        assertEquals(21L, response.user().id());
        assertEquals("aarav@example.com", response.user().email());
        verify(jwtService).generateToken(principal);
    }

    @Test
    void login_badCredentials_propagatesAuthenticationException() {
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(BadCredentialsException.class, () -> authService.login(
                new LoginRequest("aarav@example.com", "wrong-password")
        ));

        verifyNoInteractions(jwtService);
        verify(userRepository, never()).findById(any());
    }

    @Test
    void getCurrentUser_existingUser_returnsSummaryDto() {
        Instant verifiedAt = Instant.parse("2026-01-10T10:15:30Z");
        User user = new User("Aarav Kulkarni", "aarav@example.com", "encoded-password", UserRole.USER);
        ReflectionTestUtils.setField(user, "id", 31L);
        ReflectionTestUtils.setField(user, "emailVerifiedAt", verifiedAt);
        AuthenticatedUser principal = new AuthenticatedUser(
                31L, "aarav@example.com", "encoded-password", UserRole.USER, AccountStatus.ACTIVE
        );
        when(userRepository.findById(31L)).thenReturn(Optional.of(user));

        UserSummaryDto result = authService.getCurrentUser(principal);

        assertEquals(31L, result.id());
        assertEquals("Aarav Kulkarni", result.fullName());
        assertEquals("aarav@example.com", result.email());
        assertEquals(UserRole.USER, result.role());
        assertEquals(AccountStatus.ACTIVE, result.accountStatus());
        assertEquals(verifiedAt, result.emailVerifiedAt());
    }

    @Test
    void getCurrentUser_missingUser_throwsResourceNotFoundException() {
        AuthenticatedUser principal = new AuthenticatedUser(
                404L, "missing@example.com", "encoded-password", UserRole.USER, AccountStatus.ACTIVE
        );
        when(userRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> authService.getCurrentUser(principal));
    }
}
