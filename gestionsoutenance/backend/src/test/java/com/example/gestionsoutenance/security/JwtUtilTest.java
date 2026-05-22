package com.example.gestionsoutenance.security;

import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Unit tests for {@link JwtUtil}.
 *
 * Uses plain JUnit 5 + ReflectionTestUtils to inject the jwt.secret value
 * without starting the Spring context (no DB required).
 */
class JwtUtilTest {

    /**
     * A valid Base64-encoded secret of at least 256 bits (32 bytes).
     * Decodes to: "testSecretKeyForJwtTestingPurposesOnly12345678"
     */
    private static final String TEST_SECRET =
            "dGVzdFNlY3JldEtleUZvckp3dFRlc3RpbmdQdXJwb3Nlc09ubHkxMjM0NTY3OA==";

    private JwtUtil jwtUtil;
    private User testUser;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        // Inject the secret via ReflectionTestUtils (mirrors @Value injection)
        ReflectionTestUtils.setField(jwtUtil, "secret", TEST_SECRET);

        testUser = User.builder()
                .id(1L)
                .email("test@test.com")
                .role(Role.STUDENT)
                .nom("Test")
                .prenom("User")
                .passwordHash("hash")
                .build();
    }

    // ── 1. Role claim ────────────────────────────────────────────────────────

    @Test
    void generateToken_containsCorrectRoleClaim() {
        String token = jwtUtil.generateToken(testUser);

        Claims claims = parseClaims(token);

        assertThat(claims.get("role", String.class)).isEqualTo("STUDENT");
    }

    // ── 2. Expiry ────────────────────────────────────────────────────────────

    @Test
    void generateToken_expiresIn24Hours() {
        long beforeMs = System.currentTimeMillis();
        String token = jwtUtil.generateToken(testUser);

        Claims claims = parseClaims(token);
        long expirationMs = claims.getExpiration().getTime();

        long expectedExpiry = beforeMs + 86_400_000L; // 24 h in ms
        // Allow a 5-second tolerance for test execution time
        assertThat(expirationMs).isBetween(expectedExpiry - 5_000L, expectedExpiry + 5_000L);
    }

    // ── 3. extractEmail round-trip ───────────────────────────────────────────

    @Test
    void extractEmail_roundTrip() {
        String token = jwtUtil.generateToken(testUser);

        assertThat(jwtUtil.extractEmail(token)).isEqualTo("test@test.com");
    }

    // ── 4. extractRole round-trip ────────────────────────────────────────────

    @Test
    void extractRole_roundTrip() {
        String token = jwtUtil.generateToken(testUser);

        assertThat(jwtUtil.extractRole(token)).isEqualTo("STUDENT");
    }

    // ── 5. Tampered token ────────────────────────────────────────────────────

    @Test
    void validateToken_returnsFalseForTamperedToken() {
        String token = jwtUtil.generateToken(testUser);
        String tampered = token + "tampered";

        assertThat(jwtUtil.validateToken(tampered)).isFalse();
    }

    // ── 6. Expired token ─────────────────────────────────────────────────────

    @Test
    void validateToken_returnsFalseForExpiredToken() {
        // Build a token that expired 1 second ago using the same signing key
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        String expiredToken = Jwts.builder()
                .subject("test@test.com")
                .claim("role", "STUDENT")
                .issuedAt(new Date(System.currentTimeMillis() - 2_000L))
                .expiration(new Date(System.currentTimeMillis() - 1_000L))
                .signWith(key)
                .compact();

        assertThat(jwtUtil.validateToken(expiredToken)).isFalse();
    }

    // ── 7. Valid token ───────────────────────────────────────────────────────

    @Test
    void validateToken_returnsTrueForValidToken() {
        String token = jwtUtil.generateToken(testUser);

        assertThat(jwtUtil.validateToken(token)).isTrue();
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private Claims parseClaims(String token) {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
