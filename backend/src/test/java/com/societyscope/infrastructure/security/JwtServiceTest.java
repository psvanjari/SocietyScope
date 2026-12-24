package com.societyscope.infrastructure.security;

import com.societyscope.user.entity.AccountStatus;
import com.societyscope.user.entity.UserRole;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    private JwtEncoder jwtEncoder;
    private JwtDecoder jwtDecoder;

    private final String issuer = "societyscope-backend";

    private final String testSecret = Base64.getEncoder()
            .encodeToString(
                    "01234567890123456789012345678901"
                            .getBytes(StandardCharsets.UTF_8)
            );

    @BeforeEach
    void setUp() {

        JwtProperties properties = new JwtProperties(
                testSecret,
                3600,
                issuer
        );

        JwtConfiguration configuration =
                new JwtConfiguration(properties);

        SecretKey secretKey = configuration.jwtSecretKey();

        jwtEncoder = configuration.jwtEncoder(secretKey);
        jwtDecoder = configuration.jwtDecoder(secretKey);

        jwtService = new JwtService(
                jwtEncoder,
                jwtDecoder,
                properties
        );
    }

    private AuthenticatedUser createTestUser() {

        return new AuthenticatedUser(
                101L,
                "tester@example.com",
                "unused-password-hash",
                UserRole.USER,
                AccountStatus.ACTIVE
        );
    }

    @Test
    void shouldGenerateAndValidateToken() {

        AuthenticatedUser user = createTestUser();

        String token = jwtService.generateToken(user);

        assertNotNull(token);
        assertFalse(token.isBlank());

        Jwt decodedJwt = jwtService.validateToken(token);

        assertEquals(
                "tester@example.com",
                decodedJwt.getSubject()
        );
    }

    @Test
    void shouldContainCorrectClaims() {

        String token = jwtService.generateToken(createTestUser());

        Jwt decodedJwt = jwtService.validateToken(token);

        assertEquals(
                101L,
                ((Number) decodedJwt.getClaim("userId")).longValue()
        );

        assertEquals(
                "USER",
                decodedJwt.getClaim("role")
        );

        assertEquals(
                issuer,
                decodedJwt.getClaimAsString("iss")
        );

        assertNotNull(decodedJwt.getIssuedAt());
        assertNotNull(decodedJwt.getExpiresAt());
    }

    @Test
    void shouldRejectTokenSignedWithDifferentSecret() {

        String token = jwtService.generateToken(createTestUser());

        String anotherSecret = Base64.getEncoder()
                .encodeToString(
                        "abcdefghijklmnopqrstuvwxyz123456"
                                .getBytes(StandardCharsets.UTF_8)
                );

        JwtProperties anotherProperties = new JwtProperties(
                anotherSecret,
                3600,
                issuer
        );

        JwtConfiguration anotherConfiguration =
                new JwtConfiguration(anotherProperties);

        SecretKey anotherKey = anotherConfiguration.jwtSecretKey();

        JwtDecoder anotherDecoder =
                anotherConfiguration.jwtDecoder(anotherKey);

        assertThrows(
                JwtException.class,
                () -> anotherDecoder.decode(token)
        );
    }

    @Test
    void shouldRejectExpiredToken() {

        Instant now = Instant.now();

        JwtClaimsSet expiredClaims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject("tester@example.com")
                .issuedAt(now.minusSeconds(120))
                .expiresAt(now.minusSeconds(60))
                .claim("userId", 101L)
                .claim("role", "USER")
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        String expiredToken = jwtEncoder.encode(
                JwtEncoderParameters.from(header, expiredClaims)
        ).getTokenValue();

        assertThrows(
                JwtException.class,
                () -> jwtDecoder.decode(expiredToken)
        );
    }
}