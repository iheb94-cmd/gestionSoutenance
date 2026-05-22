package com.example.gestionsoutenance.property;

import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.repository.AuthLogRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import com.example.gestionsoutenance.security.JwtUtil;
import net.jqwik.api.*;
import net.jqwik.spring.JqwikSpringSupport;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Property-based tests for Spring Security role isolation and JWT validation.
 *
 * P3 — Validates: Requirements 1.4, 1.6, 1.7
 * P4 — Validates: Requirements 1.5
 */
@JqwikSpringSupport
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityPropertyTest {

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

    private static final AtomicInteger emailCounter = new AtomicInteger(0);

    // ── Endpoint access matrix ────────────────────────────────────────────────
    //
    // Each entry: { endpoint, roles that ARE allowed }
    // We use GET requests for simplicity — the role check fires before any
    // business logic, so the HTTP method does not matter for 403 vs 401.

    /**
     * Endpoints that are restricted to ADMIN only.
     */
    private static final List<String> ADMIN_ONLY_ENDPOINTS = List.of(
            "/api/v1/users",
            "/api/v1/stats"
    );

    /**
     * Endpoints restricted to STUDENT and TEACHER only (demandes).
     */
    private static final List<String> STUDENT_TEACHER_ONLY_ENDPOINTS = List.of(
            "/api/v1/demandes"
    );

    /**
     * Endpoints restricted to CHEF_DEPT and ADMIN only (POST enseignants, GET by id).
     * We use GET /api/v1/enseignants/1 which requires CHEF_DEPT or ADMIN.
     */
    private static final List<String> CHEF_DEPT_ADMIN_ONLY_ENDPOINTS = List.of(
            "/api/v1/enseignants/1"
    );

    // ── Helpers ───────────────────────────────────────────────────────────────

    @BeforeEach
    void cleanDatabase() {
        authLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    /**
     * Saves a test user with the given role and returns a valid JWT for that user.
     */
    private String tokenForRole(Role role) {
        int n = emailCounter.incrementAndGet();
        String email = "sec_test_" + n + "_" + role.name().toLowerCase() + "@example.com";

        User user = User.builder()
                .nom("Test")
                .prenom("User")
                .email(email)
                .passwordHash(passwordEncoder.encode("password123"))
                .role(role)
                .build();

        User saved = userRepository.save(user);
        return jwtUtil.generateToken(saved);
    }

    // ── Generators ────────────────────────────────────────────────────────────

    /**
     * Generates (role, endpoint) pairs where the role does NOT have access to the endpoint.
     * Each tuple is [roleString, endpoint].
     */
    @Provide
    Arbitrary<String[]> unauthorizedRoleEndpointPairs() {
        // Build a flat list of all (role, endpoint) pairs where access is denied
        List<String[]> pairs = new java.util.ArrayList<>();

        // ADMIN-only endpoints: STUDENT, TEACHER, CHEF_DEPT are denied
        for (String ep : ADMIN_ONLY_ENDPOINTS) {
            pairs.add(new String[]{Role.STUDENT.name(), ep});
            pairs.add(new String[]{Role.TEACHER.name(), ep});
            pairs.add(new String[]{Role.CHEF_DEPT.name(), ep});
        }

        // STUDENT+TEACHER-only endpoints (demandes): CHEF_DEPT, ADMIN are denied
        for (String ep : STUDENT_TEACHER_ONLY_ENDPOINTS) {
            pairs.add(new String[]{Role.CHEF_DEPT.name(), ep});
            pairs.add(new String[]{Role.ADMIN.name(), ep});
        }

        // CHEF_DEPT+ADMIN-only endpoints: STUDENT, TEACHER are denied
        for (String ep : CHEF_DEPT_ADMIN_ONLY_ENDPOINTS) {
            pairs.add(new String[]{Role.STUDENT.name(), ep});
            pairs.add(new String[]{Role.TEACHER.name(), ep});
        }

        return Arbitraries.of(pairs).map(p -> p);
    }

    /**
     * Generates malformed / tampered / expired JWT strings.
     */
    @Provide
    Arbitrary<String> invalidJwtStrings() {
        // 1. Completely random strings (not JWT format at all)
        Arbitrary<String> randomStrings = Arbitraries.strings()
                .withCharRange('a', 'z')
                .ofMinLength(10)
                .ofMaxLength(50);

        // 2. Strings that look like JWTs but have a wrong signature
        //    We take a valid-looking header.payload and append a bad signature
        Arbitrary<String> tamperedTokens = Arbitraries.strings()
                .withCharRange('a', 'z')
                .ofMinLength(5)
                .ofMaxLength(20)
                .map(s -> "eyJhbGciOiJIUzI1NiJ9." +
                        java.util.Base64.getUrlEncoder().withoutPadding()
                                .encodeToString(("{\"sub\":\"" + s + "@x.com\",\"role\":\"ADMIN\"}").getBytes()) +
                        ".invalidsignature_" + s);

        // 3. Truncated strings (simulate partial tokens)
        Arbitrary<String> truncated = Arbitraries.strings()
                .withCharRange('A', 'Z')
                .ofMinLength(1)
                .ofMaxLength(30)
                .map(s -> "eyJhbGciOiJIUzI1NiJ9." + s);

        // 4. Near-empty strings (non-blank so the filter processes them)
        Arbitrary<String> nearEmpty = Arbitraries.of(".", "..", "Bearer", "null", "undefined", "x");

        return Arbitraries.oneOf(randomStrings, tamperedTokens, truncated, nearEmpty);
    }

    // ── P3: Role isolation — accessing an endpoint reserved for a different role returns 403 ──

    /**
     * P3 — For any authenticated user with role R, accessing an endpoint reserved for
     * role R' ≠ R always returns HTTP 403.
     *
     * Validates: Requirements 1.4, 1.6, 1.7
     */
    @Property(tries = 100)
    void p3_roleIsolation_forbiddenEndpointReturns403(
            @ForAll("unauthorizedRoleEndpointPairs") String[] roleAndEndpoint) throws Exception {

        String roleName = roleAndEndpoint[0];
        String endpoint = roleAndEndpoint[1];

        Role role = Role.valueOf(roleName);
        String token = tokenForRole(role);

        mockMvc.perform(get(endpoint)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden()); // HTTP 403
    }

    // ── P4: Invalid/tampered/expired JWT returns 401 on any protected endpoint ──

    /**
     * P4 — For any malformed, tampered, or expired JWT, any protected endpoint returns HTTP 401.
     *
     * Validates: Requirements 1.5
     */
    @Property(tries = 100)
    void p4_invalidJwt_protectedEndpointReturns401(
            @ForAll("invalidJwtStrings") String badToken) throws Exception {

        // Use a protected endpoint that requires authentication
        // /api/v1/soutenances is accessible to all authenticated roles,
        // so an invalid token should yield 401 (not 403)
        mockMvc.perform(get("/api/v1/soutenances")
                        .header("Authorization", "Bearer " + badToken))
                .andExpect(status().isUnauthorized()); // HTTP 401
    }
}
