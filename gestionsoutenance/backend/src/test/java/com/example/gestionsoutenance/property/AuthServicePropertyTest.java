package com.example.gestionsoutenance.property;

import com.example.gestionsoutenance.dto.request.LoginRequest;
import com.example.gestionsoutenance.dto.request.RegisterRequest;
import com.example.gestionsoutenance.dto.response.AuthResponse;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.exception.UnauthorizedException;
import com.example.gestionsoutenance.repository.AuthLogRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import com.example.gestionsoutenance.security.JwtUtil;
import com.example.gestionsoutenance.service.AuthService;
import net.jqwik.api.*;
import net.jqwik.spring.JqwikSpringSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Property-based tests for AuthService using jqwik 1.9.0.
 *
 * P1 — Validates: Requirements 1.1, 1.2
 * P2 — Validates: Requirements 1.3
 * P5 — Validates: Requirements 1.8
 */
@JqwikSpringSupport
@SpringBootTest
@ActiveProfiles("test")
class AuthServicePropertyTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuthLogRepository authLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    /** Counter used to generate unique emails across property tries. */
    private static final AtomicInteger emailCounter = new AtomicInteger(0);

    @BeforeEach
    void cleanDatabase() {
        authLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ── Generators ────────────────────────────────────────────────────────────

    /**
     * Generates non-empty alphabetic strings (1–30 chars) suitable for nom/prenom.
     */
    @Provide
    Arbitrary<String> nonEmptyName() {
        return Arbitraries.strings()
                .alpha()
                .ofMinLength(1)
                .ofMaxLength(30);
    }

    /**
     * Generates passwords of at least 8 characters using printable ASCII (no spaces
     * to avoid issues with BCrypt and HTTP encoding).
     */
    @Provide
    Arbitrary<String> validPassword() {
        return Arbitraries.strings()
                .withCharRange('a', 'z')
                .ofMinLength(8)
                .ofMaxLength(20);
    }

    /**
     * Generates a unique valid email for each invocation to avoid duplicate-email
     * conflicts across the 100 property tries.
     */
    private String uniqueEmail() {
        int n = emailCounter.incrementAndGet();
        return "user" + n + "@example.com";
    }

    /**
     * Generates a wrong password that is guaranteed to differ from the given correct one.
     */
    private String wrongPassword(String correctPassword) {
        // Append a suffix that cannot appear in the generated correct password
        return correctPassword + "WRONG!";
    }

    // ── P1: Valid registration returns a parseable JWT with STUDENT role and 24h expiry ──

    /**
     * P1 — For any valid registration input (non-empty name, valid email, password ≥ 8 chars)
     * the returned JWT is parseable, contains the STUDENT role claim, and expires in 24 h.
     *
     * Validates: Requirements 1.1, 1.2
     */
    @Property(tries = 100)
    void p1_validRegistration_returnsParseableJwtWithStudentRoleAndExpiry(
            @ForAll("nonEmptyName") String nom,
            @ForAll("nonEmptyName") String prenom,
            @ForAll("validPassword") String password) {

        String email = uniqueEmail();
        RegisterRequest request = new RegisterRequest(nom, prenom, email, password, null, null);

        AuthResponse response = authService.register(request);

        // JWT must be parseable and valid
        assertThat(jwtUtil.validateToken(response.token()))
                .as("JWT token should be valid and parseable")
                .isTrue();

        // Role claim must be STUDENT
        String roleClaim = jwtUtil.extractRole(response.token());
        assertThat(roleClaim)
                .as("JWT role claim should be STUDENT")
                .isEqualTo(Role.STUDENT.name());

        // Response role must be STUDENT
        assertThat(response.role())
                .as("AuthResponse role should be STUDENT")
                .isEqualTo(Role.STUDENT);

        // expiresIn must be 86400 seconds (24h)
        assertThat(response.expiresIn())
                .as("expiresIn should be 86400 seconds (24h)")
                .isEqualTo(86400L);

        // Token must not be expired
        assertThat(jwtUtil.isTokenExpired(response.token()))
                .as("JWT token should not be expired immediately after issuance")
                .isFalse();
    }

    // ── P2: Wrong password always returns HTTP 401 ────────────────────────────

    /**
     * P2 — For any registered user, login with wrong password always returns HTTP 401.
     *
     * Validates: Requirements 1.3
     */
    @Property(tries = 100)
    void p2_wrongPassword_alwaysThrowsUnauthorized(
            @ForAll("nonEmptyName") String nom,
            @ForAll("nonEmptyName") String prenom,
            @ForAll("validPassword") String correctPassword) {

        String email = uniqueEmail();
        RegisterRequest registerRequest = new RegisterRequest(nom, prenom, email, correctPassword, null, null);
        authService.register(registerRequest);

        // Attempt login with a wrong password
        String badPassword = wrongPassword(correctPassword);
        LoginRequest loginRequest = new LoginRequest(email, badPassword);

        assertThatThrownBy(() -> authService.login(loginRequest))
                .as("Login with wrong password should throw UnauthorizedException (HTTP 401)")
                .isInstanceOf(UnauthorizedException.class);
    }

    // ── P5: Stored password hash satisfies BCrypt.checkpw and cost ≥ 10 ──────

    /**
     * P5 — For any registration password, the stored hash satisfies BCrypt.checkpw(plain, hash)
     * and the BCrypt cost factor is ≥ 10.
     *
     * Validates: Requirements 1.8
     */
    @Property(tries = 100)
    void p5_storedPasswordHash_satisfiesBCryptCheckAndCost(
            @ForAll("nonEmptyName") String nom,
            @ForAll("nonEmptyName") String prenom,
            @ForAll("validPassword") String password) {

        String email = uniqueEmail();
        RegisterRequest request = new RegisterRequest(nom, prenom, email, password, null, null);
        AuthResponse response = authService.register(request);

        // Retrieve the stored user to inspect the hash
        com.example.gestionsoutenance.entity.User savedUser =
                userRepository.findByEmail(email)
                        .orElseThrow(() -> new AssertionError("User not found after registration"));

        String storedHash = savedUser.getPasswordHash();

        // BCrypt hash must match the plain password
        assertThat(org.springframework.security.crypto.bcrypt.BCrypt.checkpw(password, storedHash))
                .as("BCrypt.checkpw(plain, storedHash) should return true")
                .isTrue();

        // BCrypt cost factor must be ≥ 10
        // BCrypt hashes have the format: $2a$<cost>$<salt+hash>
        // The cost is the two-digit number after the second '$'
        String[] parts = storedHash.split("\\$");
        // parts[0]="" parts[1]="2a" parts[2]="<cost>" parts[3]="<salt+hash>"
        assertThat(parts).as("BCrypt hash should have the expected format").hasSizeGreaterThanOrEqualTo(4);
        int cost = Integer.parseInt(parts[2]);
        assertThat(cost)
                .as("BCrypt cost factor should be ≥ 10")
                .isGreaterThanOrEqualTo(10);

        // Also verify via PasswordEncoder.matches (Spring wrapper)
        assertThat(passwordEncoder.matches(password, storedHash))
                .as("PasswordEncoder.matches(plain, storedHash) should return true")
                .isTrue();
    }
}
