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
import com.societyscope.user.entity.User;
import com.societyscope.user.entity.UserRole;
import com.societyscope.user.repository.UserRepository;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final AuthenticationManager authenticationManager;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            JwtProperties jwtProperties,
            AuthenticationManager authenticationManager
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.authenticationManager=authenticationManager;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {

        // 1. Normalize email
        String normalizedEmail = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        // 2. Check whether email already exists
        if (userRepository.existsByEmailNormalized(normalizedEmail)) {
            throw new ConflictException(
                    "An account with this email already exists"
            );
        }

        // 3. BCrypt supports a maximum of 72 password bytes
        int passwordBytes = request.password()
                .getBytes(StandardCharsets.UTF_8).length;

        if (passwordBytes > 72) {
            throw new BusinessValidationException(
                    "Password must not exceed 72 UTF-8 bytes"
            );
        }

        // 4. Hash the password
        String passwordHash = passwordEncoder.encode(request.password());

        // 5. Create user with the default USER role
        User user = new User(
                request.fullName().trim(),
                normalizedEmail,
                passwordHash,
                UserRole.USER
        );

        // 6. Save user
        User savedUser = userRepository.save(user);

        // 7. Generate JWT
        AuthenticatedUser authenticatedUser =
                AuthenticatedUser.from(savedUser);

        String token = jwtService.generateToken(authenticatedUser);

        // 8. Prepare response DTO
        UserSummaryDto userSummary = toUserSummary(savedUser);

        return new AuthResponse(
                token,
                "Bearer",
                jwtProperties.expirationSeconds(),
                userSummary
        );
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {

        // 1. Normalize email
        String normalizedEmail = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        // 2. Ask Spring Security to authenticate credentials
        Authentication authentication =
                authenticationManager.authenticate(
                        UsernamePasswordAuthenticationToken.unauthenticated(
                                normalizedEmail,
                                request.password()
                        )
                );

        // 3. Get authenticated principal
        AuthenticatedUser authenticatedUser =
                (AuthenticatedUser) authentication.getPrincipal();

        // 4. Load current user details for response
        User user = userRepository.findById(authenticatedUser.userId())
                .orElseThrow(() ->
                        new IllegalStateException("Authenticated user not found")
                );

        // 5. Generate JWT
        String token = jwtService.generateToken(authenticatedUser);

        // 6. Return response
        return new AuthResponse(
                token,
                "Bearer",
                jwtProperties.expirationSeconds(),
                toUserSummary(user)
        );
    }

    @Transactional(readOnly = true)
    public UserSummaryDto getCurrentUser(AuthenticatedUser authenticatedUser) {

        User user = userRepository.findById(authenticatedUser.userId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("User account not found")
                );

        return toUserSummary(user);
    }

    private UserSummaryDto toUserSummary(User user) {
        return new UserSummaryDto(
                user.getId(),
                user.getFullName(),
                user.getEmailNormalized(),
                user.getRole(),
                user.getAccountStatus(),
                user.getEmailVerifiedAt()
        );
    }
}