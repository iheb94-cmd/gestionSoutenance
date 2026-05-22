package com.example.gestionsoutenance.property;

import com.example.gestionsoutenance.entity.AuthLog;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.repository.AuthLogRepository;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.SoutenanceRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import net.jqwik.api.*;
import net.jqwik.spring.JqwikSpringSupport;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Property-based test for authentication logging using jqwik 1.9.0.
 *
 * <p>P22 — For any authentication attempt (success or failure), an {@code auth_log}
 * entry is created with non-null timestamp, non-null IP address, and non-null
 * user identifier.
 *
 * <p><b>Validates: Requirements 10.5</b>
 */
@JqwikSpringSupport
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AuthLoggingPropertyTest {

    @LocalServerPort
    private int port;

    /** Plain RestTemplate — Spring Boot 4.x does not ship TestRestTemplate. */
    private final RestTemplate restTemplate = new RestTemplate();

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuthLogRepository authLogRepository;

    @Autowired
    private DemandeEncadrementRepository demandeEncadrementRepository;

    @Autowired
    private SoutenanceRepository soutenanceRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    /** Counter used to generate unique emails across property tries. */
    private static final AtomicInteger emailCounter = new AtomicInteger(0);

    // ── Database cleanup ──────────────────────────────────────────────────────

    @BeforeEach
    void cleanDatabase() {
        soutenanceRepository.deleteAll();
        demandeEncadrementRepository.deleteAll();
        authLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ── Generators ────────────────────────────────────────────────────────────

    /**
     * Generates passwords of at least 8 characters (lowercase alpha only) to
     * avoid encoding issues.
     */
    @Provide
    Arbitrary<String> validPassword() {
        return Arbitraries.strings()
                .withCharRange('a', 'z')
                .ofMinLength(8)
                .ofMaxLength(20);
    }

    /**
     * Generates a boolean indicating whether the login attempt should succeed
     * (true) or fail with a wrong password (false).
     */
    @Provide
    Arbitrary<Boolean> attemptSucceeds() {
        return Arbitraries.of(true, false);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    /**
     * Creates and persists a STUDENT user with the given password, returning the saved entity.
     */
    private User createUser(String password) {
        int n = emailCounter.incrementAndGet();
        User user = User.builder()
                .nom("Logging")
                .prenom("Test" + n)
                .email("logtest_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode(password))
                .role(Role.STUDENT)
                .build();
        return userRepository.save(user);
    }

    /**
     * Posts a login request to {@code POST /api/v1/auth/login}.
     * Returns the HTTP status code — catches 4xx/5xx exceptions from RestTemplate.
     */
    private HttpStatusCode postLoginAndGetStatus(String email, String password) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String body = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        HttpEntity<String> entity = new HttpEntity<>(body, headers);
        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    baseUrl() + "/api/v1/auth/login",
                    HttpMethod.POST,
                    entity,
                    String.class);
            return response.getStatusCode();
        } catch (HttpClientErrorException ex) {
            // 4xx responses (e.g. 401 Unauthorized) are thrown as exceptions by RestTemplate
            return ex.getStatusCode();
        }
    }

    // ── P22: Every auth attempt creates an auth_log entry with non-null fields ──

    /**
     * P22 — For any authentication attempt (success or failure) against a known
     * user account, the system SHALL create an {@code auth_log} entry containing:
     * <ul>
     *   <li>a non-null {@code timestamp}</li>
     *   <li>a non-null {@code ipAddress}</li>
     *   <li>a non-null {@code userId} (the identifier of the targeted user)</li>
     * </ul>
     *
     * <p><b>Validates: Requirements 10.5</b>
     */
    @Property(tries = 100)
    void p22_anyAuthAttempt_createsAuthLogWithNonNullFields(
            @ForAll("validPassword") String correctPassword,
            @ForAll("attemptSucceeds") boolean shouldSucceed) {

        // Persist a user with the generated password
        User user = createUser(correctPassword);
        String email = user.getEmail();

        // Snapshot the auth_log count before the attempt
        long countBefore = authLogRepository.count();

        // Perform the login attempt — use correct or wrong password
        String passwordToUse = shouldSucceed ? correctPassword : correctPassword + "WRONG";
        HttpStatusCode status = postLoginAndGetStatus(email, passwordToUse);

        // Verify the HTTP response matches the expected outcome
        if (shouldSucceed) {
            assertThat(status.value())
                    .as("Successful login should return HTTP 200")
                    .isEqualTo(200);
        } else {
            assertThat(status.value())
                    .as("Failed login should return HTTP 401")
                    .isEqualTo(401);
        }

        // Exactly one new auth_log entry must have been created
        long countAfter = authLogRepository.count();
        assertThat(countAfter)
                .as("Exactly one auth_log entry should be created per attempt (before=%d, after=%d)",
                        countBefore, countAfter)
                .isEqualTo(countBefore + 1);

        // Retrieve the most recently created log entry for this user
        List<AuthLog> allLogs = authLogRepository.findAll();
        AuthLog latestLog = allLogs.stream()
                .filter(log -> user.getId().equals(log.getUserId()))
                .reduce((first, second) -> second) // last element
                .orElseThrow(() -> new AssertionError(
                        "No auth_log entry found for userId=" + user.getId()));

        // ── Core property assertions ──────────────────────────────────────────

        assertThat(latestLog.getTimestamp())
                .as("auth_log.timestamp must be non-null for userId=%d (attempt=%s)",
                        user.getId(), shouldSucceed ? "SUCCESS" : "FAILURE")
                .isNotNull();

        assertThat(latestLog.getIpAddress())
                .as("auth_log.ipAddress must be non-null for userId=%d (attempt=%s)",
                        user.getId(), shouldSucceed ? "SUCCESS" : "FAILURE")
                .isNotNull()
                .isNotBlank();

        assertThat(latestLog.getUserId())
                .as("auth_log.userId must be non-null for userId=%d (attempt=%s)",
                        user.getId(), shouldSucceed ? "SUCCESS" : "FAILURE")
                .isNotNull()
                .isEqualTo(user.getId());

        // ── Bonus: statut must reflect the outcome ────────────────────────────
        String expectedStatut = shouldSucceed ? "SUCCESS" : "FAILURE";
        assertThat(latestLog.getStatut())
                .as("auth_log.statut should be %s for userId=%d", expectedStatut, user.getId())
                .isEqualTo(expectedStatut);
    }
}
