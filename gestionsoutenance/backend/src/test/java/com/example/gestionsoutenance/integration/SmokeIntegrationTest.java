package com.example.gestionsoutenance.integration;

import com.example.gestionsoutenance.entity.Departement;
import com.example.gestionsoutenance.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Smoke integration tests that verify:
 * <ol>
 *   <li>The Spring application context loads without errors (guaranteed by {@code @SpringBootTest}
 *       inherited from {@link IntegrationTestBase}).</li>
 *   <li>Every documented endpoint returns {@code Content-Type: application/json} regardless of
 *       whether the request is authenticated or not.</li>
 * </ol>
 *
 * <p>Uses {@link MockMvc} (via {@code @AutoConfigureMockMvc}) so no real TCP port is needed for
 * the assertions, while still exercising the full Spring Security filter chain.
 *
 * <p>Strategy per endpoint category:
 * <ul>
 *   <li><b>Public endpoints</b> (register, login): send an empty / invalid JSON body → expect
 *       HTTP 400 or 401 with {@code Content-Type: application/json}.</li>
 *   <li><b>Protected endpoints — unauthenticated</b>: send request without {@code Authorization}
 *       header → expect HTTP 401 with {@code Content-Type: application/json}.</li>
 *   <li><b>Protected endpoints — authenticated</b>: send request with a valid Bearer token for a
 *       user that has the required role → expect a 2xx or 4xx (business error) response with
 *       {@code Content-Type: application/json}.</li>
 * </ul>
 */
@AutoConfigureMockMvc
class SmokeIntegrationTest extends IntegrationTestBase {

    @Autowired
    private MockMvc mockMvc;

    // ── Tokens created once per test (database is reset by base class @BeforeEach) ──

    private String studentToken;
    private String teacherToken;
    private String adminToken;

    /**
     * Seeds the minimum data required for authenticated smoke calls and obtains JWT tokens.
     * This runs AFTER the base-class {@code @BeforeEach} that wipes the database.
     */
    @BeforeEach
    void seedUsersAndTokens() {
        // Create a department so teachers can be assigned to it
        Departement dept = createDepartement("Informatique");

        // Student — registered via the API so the password is properly hashed
        String studentEmail = uniqueEmail("smoke_student");
        String studentPassword = "password123";
        registerStudent(studentEmail, studentPassword);
        studentToken = loginAndGetToken(studentEmail, studentPassword);

        // Teacher — created directly via repository (same pattern as FullFlowIntegrationTest)
        String teacherEmail = uniqueEmail("smoke_teacher");
        String teacherPassword = "teacherpass";
        createTeacher(teacherEmail, teacherPassword, dept.getId());
        teacherToken = loginAndGetToken(teacherEmail, teacherPassword);

        // Admin — created directly via repository
        String adminEmail = uniqueEmail("smoke_admin");
        String adminPassword = "adminpass123";
        createAdmin(adminEmail, adminPassword);
        adminToken = loginAndGetToken(adminEmail, adminPassword);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // Context load
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Verifies that the Spring application context loads without errors.
     * The mere fact that this test class is instantiated (and {@code @SpringBootTest} bootstraps
     * the context) is sufficient — no explicit assertion is needed.
     */
    @Test
    @DisplayName("Spring context loads without errors")
    void contextLoads() {
        // No assertion needed: if the context failed to load, the test would not reach this point.
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // POST /api/v1/auth/register — public
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("POST /api/v1/auth/register — empty body returns application/json")
    void register_emptyBody_returnsJson() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // POST /api/v1/auth/login — public
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("POST /api/v1/auth/login — empty body returns application/json")
    void login_emptyBody_returnsJson() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GET /api/v1/enseignants — requires STUDENT, CHEF_DEPT, or ADMIN
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("GET /api/v1/enseignants — unauthenticated returns application/json (401)")
    void enseignants_unauthenticated_returnsJson() throws Exception {
        mockMvc.perform(get("/api/v1/enseignants"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("GET /api/v1/enseignants — authenticated as STUDENT returns application/json")
    void enseignants_authenticatedAsStudent_returnsJson() throws Exception {
        mockMvc.perform(get("/api/v1/enseignants")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GET /api/v1/demandes — requires TEACHER or STUDENT
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("GET /api/v1/demandes — unauthenticated returns application/json (401)")
    void demandes_get_unauthenticated_returnsJson() throws Exception {
        mockMvc.perform(get("/api/v1/demandes"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("GET /api/v1/demandes — authenticated as STUDENT returns application/json")
    void demandes_get_authenticatedAsStudent_returnsJson() throws Exception {
        mockMvc.perform(get("/api/v1/demandes")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // POST /api/v1/demandes — requires STUDENT
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("POST /api/v1/demandes — unauthenticated returns application/json (401)")
    void demandes_post_unauthenticated_returnsJson() throws Exception {
        mockMvc.perform(post("/api/v1/demandes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("POST /api/v1/demandes — authenticated as STUDENT with invalid body returns application/json")
    void demandes_post_authenticatedAsStudent_invalidBody_returnsJson() throws Exception {
        // Empty body → 400 validation error, but still JSON
        mockMvc.perform(post("/api/v1/demandes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GET /api/v1/soutenances — requires any authenticated role
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("GET /api/v1/soutenances — unauthenticated returns application/json (401)")
    void soutenances_unauthenticated_returnsJson() throws Exception {
        mockMvc.perform(get("/api/v1/soutenances"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("GET /api/v1/soutenances — authenticated as STUDENT returns application/json")
    void soutenances_authenticatedAsStudent_returnsJson() throws Exception {
        mockMvc.perform(get("/api/v1/soutenances")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GET /api/v1/stats — requires ADMIN
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("GET /api/v1/stats — unauthenticated returns application/json (401)")
    void stats_unauthenticated_returnsJson() throws Exception {
        mockMvc.perform(get("/api/v1/stats"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("GET /api/v1/stats — authenticated as ADMIN returns application/json")
    void stats_authenticatedAsAdmin_returnsJson() throws Exception {
        mockMvc.perform(get("/api/v1/stats")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GET /api/v1/users — requires ADMIN
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("GET /api/v1/users — unauthenticated returns application/json (401)")
    void users_unauthenticated_returnsJson() throws Exception {
        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("GET /api/v1/users — authenticated as ADMIN returns application/json")
    void users_authenticatedAsAdmin_returnsJson() throws Exception {
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }
}
