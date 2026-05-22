package com.example.gestionsoutenance.integration;

import com.example.gestionsoutenance.dto.request.LoginRequest;
import com.example.gestionsoutenance.dto.request.RegisterRequest;
import com.example.gestionsoutenance.dto.response.AuthResponse;
import com.example.gestionsoutenance.entity.Departement;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.repository.AuthLogRepository;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.DepartementRepository;
import com.example.gestionsoutenance.repository.SoutenanceRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestTemplate;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Abstract base class for integration tests.
 *
 * <p>Starts the full Spring Boot application on a random port backed by an H2
 * in-memory database (profile {@code test}).  Every test method gets a clean
 * database state thanks to the {@link #resetDatabase()} {@code @BeforeEach}
 * hook, which deletes all rows in the correct order to respect foreign-key
 * constraints.
 *
 * <p>Subclasses inherit:
 * <ul>
 *   <li>All five JPA repositories for direct data setup / assertions.</li>
 *   <li>A {@link RestTemplate} pre-configured to follow redirects and
 *       deserialise JSON responses.</li>
 *   <li>The random server {@link #port} for building absolute URLs.</li>
 *   <li>Convenience helpers: {@link #registerUser}, {@link #loginUser},
 *       {@link #getAuthHeader}, {@link #createDepartement},
 *       {@link #createTeacher}, {@link #createChefDept}.</li>
 * </ul>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class IntegrationTestBase {

    // ── Server port ───────────────────────────────────────────────────────────

    @LocalServerPort
    protected int port;

    // ── HTTP client ───────────────────────────────────────────────────────────

    /**
     * Plain {@link RestTemplate} for making HTTP calls to the running server.
     * Spring Boot 4.x no longer ships {@code TestRestTemplate}; use this
     * instance together with {@link #url(String)} to build absolute URLs.
     */
    protected final RestTemplate restTemplate = new RestTemplate();

    // ── Repositories ──────────────────────────────────────────────────────────

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected DepartementRepository departementRepository;

    @Autowired
    protected DemandeEncadrementRepository demandeEncadrementRepository;

    @Autowired
    protected SoutenanceRepository soutenanceRepository;

    @Autowired
    protected AuthLogRepository authLogRepository;

    // ── Other beans ───────────────────────────────────────────────────────────

    @Autowired
    protected PasswordEncoder passwordEncoder;

    // ── Unique-value counter (shared across all subclasses) ───────────────────

    private static final AtomicInteger counter = new AtomicInteger(0);

    // ── Database reset ────────────────────────────────────────────────────────

    /**
     * Deletes all rows from every table before each test, respecting FK order:
     * <ol>
     *   <li>{@code auth_log} — references {@code user}</li>
     *   <li>{@code soutenance} — references {@code demande_encadrement} and {@code user}</li>
     *   <li>{@code demande_encadrement} — references {@code user}</li>
     *   <li>{@code user} — references {@code departement}</li>
     *   <li>{@code departement}</li>
     * </ol>
     */
    @BeforeEach
    void resetDatabase() {
        authLogRepository.deleteAll();
        soutenanceRepository.deleteAll();
        demandeEncadrementRepository.deleteAll();
        userRepository.deleteAll();
        departementRepository.deleteAll();
    }

    // ── URL helpers ───────────────────────────────────────────────────────────

    /**
     * Returns the base URL for the running server, e.g. {@code http://localhost:54321}.
     */
    protected String baseUrl() {
        return "http://localhost:" + port;
    }

    /**
     * Returns the full URL for the given API path, e.g.
     * {@code http://localhost:54321/api/v1/auth/register}.
     */
    protected String url(String path) {
        return baseUrl() + path;
    }

    // ── Auth helpers ──────────────────────────────────────────────────────────

    /**
     * Calls {@code POST /api/v1/auth/register} with the supplied request and
     * returns the raw {@link ResponseEntity}.
     */
    protected ResponseEntity<AuthResponse> registerUser(RegisterRequest request) {
        return restTemplate.postForEntity(
                url("/api/v1/auth/register"),
                request,
                AuthResponse.class);
    }

    /**
     * Registers a student with the given credentials and returns the
     * {@link AuthResponse}.  Throws an assertion error if registration fails.
     */
    protected AuthResponse registerStudent(String email, String password) {
        RegisterRequest req = new RegisterRequest(
                "Nom", "Prenom", email, password, "Informatique", 3);
        ResponseEntity<AuthResponse> resp = registerUser(req);
        if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
            throw new AssertionError(
                    "registerStudent failed with status " + resp.getStatusCode());
        }
        return resp.getBody();
    }

    /**
     * Calls {@code POST /api/v1/auth/login} with the supplied request and
     * returns the raw {@link ResponseEntity}.
     */
    protected ResponseEntity<AuthResponse> loginUser(LoginRequest request) {
        return restTemplate.postForEntity(
                url("/api/v1/auth/login"),
                request,
                AuthResponse.class);
    }

    /**
     * Logs in with the given credentials and returns the JWT token string.
     * Throws an assertion error if login fails.
     */
    protected String loginAndGetToken(String email, String password) {
        ResponseEntity<AuthResponse> resp = loginUser(new LoginRequest(email, password));
        if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
            throw new AssertionError(
                    "loginAndGetToken failed with status " + resp.getStatusCode());
        }
        return resp.getBody().token();
    }

    /**
     * Returns an {@link HttpHeaders} instance with the {@code Authorization}
     * header set to {@code Bearer <token>}.
     */
    protected HttpHeaders getAuthHeader(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    /**
     * Convenience overload: logs in and returns ready-to-use auth headers.
     */
    protected HttpHeaders authHeadersFor(String email, String password) {
        return getAuthHeader(loginAndGetToken(email, password));
    }

    /**
     * Builds an {@link HttpEntity} with the given body and a Bearer token header.
     */
    protected <T> HttpEntity<T> withAuth(T body, String token) {
        return new HttpEntity<>(body, getAuthHeader(token));
    }

    /**
     * Builds an {@link HttpEntity} with no body and a Bearer token header
     * (useful for GET / DELETE requests).
     */
    protected HttpEntity<Void> withAuth(String token) {
        return new HttpEntity<>(getAuthHeader(token));
    }

    // ── Data-creation helpers ─────────────────────────────────────────────────

    /**
     * Persists a {@link Departement} with the given name and returns the saved
     * entity (with its generated id).
     */
    protected Departement createDepartement(String nom) {
        return departementRepository.save(
                Departement.builder().nom(nom).build());
    }

    /**
     * Persists a {@link User} with role {@link Role#TEACHER} in the given
     * department and returns the saved entity.
     *
     * <p>The password is stored as a BCrypt hash so that the user can also log
     * in via the API if needed.
     */
    protected User createTeacher(String email, String plainPassword, Long departementId) {
        return userRepository.save(User.builder()
                .nom("Enseignant")
                .prenom("Test" + counter.incrementAndGet())
                .email(email)
                .passwordHash(passwordEncoder.encode(plainPassword))
                .role(Role.TEACHER)
                .departementId(departementId)
                .nbEtudiantsEncadres(0)
                .build());
    }

    /**
     * Persists a {@link User} with role {@link Role#CHEF_DEPT} in the given
     * department and returns the saved entity.
     *
     * <p>Also updates the {@link Departement#getChefDepartementId()} field to
     * point to the newly created chef.
     */
    protected User createChefDept(String email, String plainPassword, Long departementId) {
        User chef = userRepository.save(User.builder()
                .nom("Chef")
                .prenom("Dept" + counter.incrementAndGet())
                .email(email)
                .passwordHash(passwordEncoder.encode(plainPassword))
                .role(Role.CHEF_DEPT)
                .departementId(departementId)
                .nbEtudiantsEncadres(0)
                .build());
        // Link the department to its chef
        departementRepository.findById(departementId).ifPresent(dept -> {
            dept.setChefDepartementId(chef.getId());
            departementRepository.save(dept);
        });
        return chef;
    }

    /**
     * Persists a {@link User} with role {@link Role#ADMIN} and returns the
     * saved entity.
     */
    protected User createAdmin(String email, String plainPassword) {
        return userRepository.save(User.builder()
                .nom("Admin")
                .prenom("Test" + counter.incrementAndGet())
                .email(email)
                .passwordHash(passwordEncoder.encode(plainPassword))
                .role(Role.ADMIN)
                .departementId(null)
                .nbEtudiantsEncadres(0)
                .build());
    }

    /**
     * Generates a unique email address to avoid collisions between test runs.
     * Format: {@code prefix_<n>@test.example.com}.
     */
    protected String uniqueEmail(String prefix) {
        return prefix + "_" + counter.incrementAndGet() + "@test.example.com";
    }

    /**
     * Performs a GET request to the given path with a Bearer token and returns
     * the raw {@link ResponseEntity}.
     */
    protected <T> ResponseEntity<T> getWithAuth(String path, String token, Class<T> responseType) {
        return restTemplate.exchange(
                url(path),
                HttpMethod.GET,
                withAuth(token),
                responseType);
    }
}
