package com.example.gestionsoutenance.property;

import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.repository.AuthLogRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import com.example.gestionsoutenance.security.JwtUtil;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import net.jqwik.api.*;
import net.jqwik.spring.JqwikSpringSupport;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Property-based test for GlobalExceptionHandler — P23.
 *
 * P23 — For any unhandled exception thrown in the backend, the HTTP response SHALL be 500
 * with a generic error message, and the response body SHALL NOT contain a stack trace or
 * internal class names.
 *
 * Validates: Requirements 10.4
 *
 * Strategy:
 * - A test-only controller ({@link ThrowingTestController}) is registered in the Spring context.
 *   It exposes {@code GET /api/v1/test/throw?type=<exceptionType>} which deliberately throws
 *   the requested exception type.
 * - jqwik generates various exception type names (RuntimeException, NullPointerException,
 *   IllegalStateException, IllegalArgumentException, ArithmeticException, etc.) and arbitrary
 *   exception messages.
 * - For each generated input the test calls the endpoint and verifies:
 *   1. HTTP status is 500.
 *   2. Response body contains a generic message (not the raw exception message).
 *   3. Response body does NOT contain a stack trace (no "at com.", "at java.", "StackTrace").
 *   4. Response body does NOT contain internal class names (no "Exception" class FQN,
 *      no "com.example" package references in the body).
 */
@JqwikSpringSupport
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GlobalExceptionHandlerPropertyTest {

    // ── Test-only controller ──────────────────────────────────────────────────

    /**
     * A controller that deliberately throws various unhandled exceptions.
     * It is only registered in the test Spring context via {@link ThrowingTestControllerConfig}.
     *
     * The endpoint is secured: callers must provide a valid JWT.
     * The endpoint is mapped under {@code /api/v1/test/throw} so that it falls under
     * the {@code .anyRequest().authenticated()} rule in SecurityConfig.
     */
    @RestController
    @RequestMapping("/api/v1/test")
    static class ThrowingTestController {

        /** Holds the exception to throw on the next request. Set by the test before each call. */
        static final AtomicReference<RuntimeException> NEXT_EXCEPTION = new AtomicReference<>();

        @GetMapping("/throw")
        public String throwException(@RequestParam(required = false) String type) {
            RuntimeException ex = NEXT_EXCEPTION.getAndSet(null);
            if (ex != null) {
                throw ex;
            }
            // Fallback: throw a plain RuntimeException
            throw new RuntimeException("fallback unhandled exception");
        }
    }

    /**
     * Registers the test controller as a Spring bean so it is picked up by MockMvc.
     */
    @TestConfiguration
    static class ThrowingTestControllerConfig {
        @Bean
        ThrowingTestController throwingTestController() {
            return new ThrowingTestController();
        }
    }

    // ── Spring beans ──────────────────────────────────────────────────────────

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuthLogRepository authLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private static final AtomicInteger emailCounter = new AtomicInteger(0);

    // ── Database cleanup ──────────────────────────────────────────────────────

    @BeforeEach
    void cleanDatabase() {
        authLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Creates and persists an ADMIN user and returns a valid JWT for them.
     * ADMIN is used because the test endpoint falls under {@code anyRequest().authenticated()}.
     */
    private String adminToken() {
        int n = emailCounter.incrementAndGet();
        User admin = User.builder()
                .nom("Admin")
                .prenom("Test" + n)
                .email("geh_admin_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.ADMIN)
                .build();
        User saved = userRepository.save(admin);
        return jwtUtil.generateToken(saved);
    }

    /**
     * Builds a RuntimeException of the given type with the given message.
     * Supported types: RuntimeException, NullPointerException, IllegalStateException,
     * IllegalArgumentException, ArithmeticException, UnsupportedOperationException,
     * IndexOutOfBoundsException, ClassCastException, NumberFormatException.
     */
    private RuntimeException buildException(String type, String message) {
        return switch (type) {
            case "NullPointerException"          -> new NullPointerException(message);
            case "IllegalStateException"         -> new IllegalStateException(message);
            case "IllegalArgumentException"      -> new IllegalArgumentException(message);
            case "ArithmeticException"           -> new ArithmeticException(message);
            case "UnsupportedOperationException" -> new UnsupportedOperationException(message);
            case "IndexOutOfBoundsException"     -> new IndexOutOfBoundsException(message);
            case "ClassCastException"            -> new ClassCastException(message);
            case "NumberFormatException"         -> new NumberFormatException(message);
            default                              -> new RuntimeException(message);
        };
    }

    // ── Generators ────────────────────────────────────────────────────────────

    /**
     * Generates exception type names from the set of common unhandled runtime exceptions.
     */
    @Provide
    Arbitrary<String> exceptionTypes() {
        return Arbitraries.of(
                "RuntimeException",
                "NullPointerException",
                "IllegalStateException",
                "IllegalArgumentException",
                "ArithmeticException",
                "UnsupportedOperationException",
                "IndexOutOfBoundsException",
                "ClassCastException",
                "NumberFormatException"
        );
    }

    /**
     * Generates arbitrary exception messages (printable ASCII, 0–100 chars).
     * Messages may contain class-name-like strings to verify they are NOT leaked.
     */
    @Provide
    Arbitrary<String> exceptionMessages() {
        // Mix of plain messages and messages that contain class-name-like content
        Arbitrary<String> plain = Arbitraries.strings()
                .withCharRange(' ', '~')
                .ofMinLength(0)
                .ofMaxLength(80)
                .filter(s -> !s.contains("\"") && !s.contains("\\"));

        Arbitrary<String> withClassNames = Arbitraries.of(
                "com.example.gestionsoutenance.service.SomeService failed",
                "java.lang.NullPointerException: something was null",
                "at com.example.gestionsoutenance.controller.AuthController.login(AuthController.java:42)",
                "Internal error in com.example.gestionsoutenance.repository.UserRepository",
                "Caused by: java.sql.SQLException: connection refused"
        );

        return Arbitraries.oneOf(plain, withClassNames);
    }

    // ── P23: Unhandled exception → HTTP 500 with generic message, no stack trace ──

    /**
     * P23 — For any unhandled exception thrown in the backend, the HTTP response SHALL be 500
     * with a generic message, and the response body SHALL NOT contain a stack trace or
     * internal class names.
     *
     * Validates: Requirements 10.4
     */
    @Property(tries = 100)
    void p23_unhandledException_returns500WithGenericMessageAndNoStackTrace(
            @ForAll("exceptionTypes") String exceptionType,
            @ForAll("exceptionMessages") String exceptionMessage) throws Exception {

        // Arrange: register the exception to be thrown on the next request
        RuntimeException ex = buildException(exceptionType, exceptionMessage);
        ThrowingTestController.NEXT_EXCEPTION.set(ex);

        String token = adminToken();

        // Act: call the test endpoint that will throw the exception
        MvcResult result = mockMvc.perform(get("/api/v1/test/throw")
                        .param("type", exceptionType)
                        .header("Authorization", "Bearer " + token)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isInternalServerError()) // HTTP 500
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();

        // Assert 1: response body must be valid JSON
        JsonNode responseNode = objectMapper.readTree(responseBody);
        assertThat(responseNode).as("Response body should be valid JSON").isNotNull();

        // Assert 2: status field must be 500
        assertThat(responseNode.has("status"))
                .as("Response JSON should have a 'status' field")
                .isTrue();
        assertThat(responseNode.get("status").asInt())
                .as("Response status field should be 500")
                .isEqualTo(500);

        // Assert 3: message field must be present and generic (not the raw exception message)
        assertThat(responseNode.has("message"))
                .as("Response JSON should have a 'message' field")
                .isTrue();
        String message = responseNode.get("message").asText();
        assertThat(message)
                .as("Response message should not be blank")
                .isNotBlank();

        // The generic message must NOT be the raw exception message
        // (unless the exception message happens to be the same as the generic message,
        //  which is extremely unlikely given our generators)
        if (exceptionMessage != null && !exceptionMessage.isBlank()) {
            assertThat(message)
                    .as("Response message should be generic, not the raw exception message '%s'",
                            exceptionMessage)
                    .doesNotContain(exceptionMessage);
        }

        // Assert 4: response body must NOT contain stack trace indicators
        String lowerBody = responseBody.toLowerCase();
        assertThat(lowerBody)
                .as("Response body should not contain 'at com.' (stack trace indicator)")
                .doesNotContain("at com.");
        assertThat(lowerBody)
                .as("Response body should not contain 'at java.' (stack trace indicator)")
                .doesNotContain("at java.");
        assertThat(lowerBody)
                .as("Response body should not contain 'at org.' (stack trace indicator)")
                .doesNotContain("at org.");
        assertThat(lowerBody)
                .as("Response body should not contain 'stacktrace' (stack trace field)")
                .doesNotContain("stacktrace");
        assertThat(lowerBody)
                .as("Response body should not contain 'caused by:' (stack trace indicator)")
                .doesNotContain("caused by:");

        // Assert 5: response body must NOT contain internal class names
        // (i.e., fully-qualified class names from the application package)
        assertThat(responseBody)
                .as("Response body should not contain internal package 'com.example.gestionsoutenance'")
                .doesNotContain("com.example.gestionsoutenance");

        // Assert 6: fieldErrors should be null for a generic 500 (not a validation error)
        if (responseNode.has("fieldErrors") && !responseNode.get("fieldErrors").isNull()) {
            // If fieldErrors is present and non-null, it should be empty
            assertThat(responseNode.get("fieldErrors").size())
                    .as("fieldErrors should be empty for a generic 500 error")
                    .isEqualTo(0);
        }
    }
}
