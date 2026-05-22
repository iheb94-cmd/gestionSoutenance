package com.example.gestionsoutenance.property;

import com.example.gestionsoutenance.entity.DemandeEncadrement;
import com.example.gestionsoutenance.entity.Departement;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.repository.AuthLogRepository;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.DepartementRepository;
import com.example.gestionsoutenance.repository.SoutenanceRepository;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Property-based tests for StatistiquesService using jqwik 1.9.0.
 *
 * <p>P21 — Validates: Requirements 9.1, 9.3
 */
@JqwikSpringSupport
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StatistiquesServicePropertyTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DemandeEncadrementRepository demandeEncadrementRepository;

    @Autowired
    private DepartementRepository departementRepository;

    @Autowired
    private SoutenanceRepository soutenanceRepository;

    @Autowired
    private AuthLogRepository authLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .findAndRegisterModules();

    /** Counter used to generate unique emails and names across property tries. */
    private static final AtomicInteger counter = new AtomicInteger(0);

    // ── Database cleanup ──────────────────────────────────────────────────────

    @BeforeEach
    void cleanDatabase() {
        soutenanceRepository.deleteAll();
        demandeEncadrementRepository.deleteAll();
        authLogRepository.deleteAll();
        userRepository.deleteAll();
        departementRepository.deleteAll();
    }

    // ── Generators ────────────────────────────────────────────────────────────

    /**
     * Generates a scenario with:
     * - nbAcceptees: number of ACCEPTEE demandes (0–5)
     * - nbRefusees:  number of REFUSEE demandes  (0–5)
     * - nbEnAttente: number of EN_ATTENTE demandes (0–5)
     *
     * At least one demande is guaranteed (sum ≥ 1) for the "with demandes" branch.
     */
    @Provide
    Arbitrary<DemandeScenario> scenariosWithDemandes() {
        Arbitrary<Integer> count = Arbitraries.integers().between(0, 5);
        return Combinators.combine(count, count, count)
                .as(DemandeScenario::new)
                .filter(s -> s.total() >= 1);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Creates and persists a new Departement with a unique name.
     */
    private Departement createDepartement() {
        int n = counter.incrementAndGet();
        Departement dept = Departement.builder()
                .nom("Departement_" + n)
                .chefDepartementId(null)
                .build();
        return departementRepository.save(dept);
    }

    /**
     * Creates and persists a TEACHER user belonging to the given department.
     */
    private User createTeacher(Long departementId) {
        int n = counter.incrementAndGet();
        User teacher = User.builder()
                .nom("Enseignant")
                .prenom("Test" + n)
                .email("teacher_stats_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.TEACHER)
                .departementId(departementId)
                .nbEtudiantsEncadres(0)
                .build();
        return userRepository.save(teacher);
    }

    /**
     * Creates and persists a STUDENT user belonging to the given department.
     */
    private User createStudent(Long departementId) {
        int n = counter.incrementAndGet();
        User student = User.builder()
                .nom("Etudiant")
                .prenom("Test" + n)
                .email("student_stats_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.STUDENT)
                .departementId(departementId)
                .build();
        return userRepository.save(student);
    }

    /**
     * Creates and persists an ADMIN user and returns a valid JWT for them.
     */
    private String adminToken() {
        int n = counter.incrementAndGet();
        User admin = User.builder()
                .nom("Admin")
                .prenom("Test" + n)
                .email("admin_stats_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.ADMIN)
                .build();
        User saved = userRepository.save(admin);
        return jwtUtil.generateToken(saved);
    }

    /**
     * Creates a DemandeEncadrement with the given statut, linking a student to a teacher.
     */
    private void createDemande(Long studentId, Long teacherId, StatutDemande statut) {
        int n = counter.incrementAndGet();
        DemandeEncadrement demande = DemandeEncadrement.builder()
                .etudiantId(studentId)
                .enseignantId(teacherId)
                .nomBinome1("Binome_" + n)
                .nomBinome2(null)
                .titreProjet("Projet_" + n)
                .descriptionProjet("Description_" + n)
                .photoUrl(null)
                .lettreMotivationUrl(null)
                .statut(statut)
                .build();
        demandeEncadrementRepository.save(demande);
    }

    // ── P21: tauxAcceptation is computed correctly ────────────────────────────

    /**
     * P21 — For any department with ≥ 1 demande, {@code tauxAcceptation = nbAcceptees / nbTotales}.
     * For any department with 0 demandes, {@code tauxAcceptation = 0.0}.
     *
     * <p>Each try uses a freshly created department (unique ID) to avoid
     * cross-contamination between tries.
     *
     * <p><b>Validates: Requirements 9.1, 9.3</b>
     */
    @Property(tries = 100)
    void p21_tauxAcceptation_computedCorrectly(
            @ForAll("scenariosWithDemandes") DemandeScenario scenario) throws Exception {

        // ── Arrange: create an isolated department for this try ───────────────
        Departement dept = createDepartement();
        Long deptId = dept.getId();

        // Create one teacher in this department (all demandes will be addressed to them)
        User teacher = createTeacher(deptId);

        // Create enough students and demandes according to the scenario
        for (int i = 0; i < scenario.nbAcceptees(); i++) {
            User student = createStudent(deptId);
            createDemande(student.getId(), teacher.getId(), StatutDemande.ACCEPTEE);
        }
        for (int i = 0; i < scenario.nbRefusees(); i++) {
            User student = createStudent(deptId);
            createDemande(student.getId(), teacher.getId(), StatutDemande.REFUSEE);
        }
        for (int i = 0; i < scenario.nbEnAttente(); i++) {
            User student = createStudent(deptId);
            createDemande(student.getId(), teacher.getId(), StatutDemande.EN_ATTENTE);
        }

        String token = adminToken();

        // ── Act: GET /api/v1/stats/departements/{id} ──────────────────────────
        MvcResult result = mockMvc.perform(
                        get("/api/v1/stats/departements/" + deptId)
                                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        JsonNode responseNode = objectMapper.readTree(responseBody);

        // ── Assert ────────────────────────────────────────────────────────────
        assertThat(responseNode.has("tauxAcceptation"))
                .as("Response should contain 'tauxAcceptation' field")
                .isTrue();

        double tauxAcceptation = responseNode.get("tauxAcceptation").asDouble();
        int nbTotales = scenario.total();
        int nbAcceptees = scenario.nbAcceptees();

        if (nbTotales == 0) {
            // No demandes → rate must be exactly 0.0
            assertThat(tauxAcceptation)
                    .as("tauxAcceptation should be 0.0 when there are no demandes")
                    .isEqualTo(0.0);
        } else {
            // At least one demande → rate = nbAcceptees / nbTotales
            double expectedTaux = (double) nbAcceptees / nbTotales;
            assertThat(tauxAcceptation)
                    .as("tauxAcceptation should equal nbAcceptees(%d) / nbTotales(%d) = %.4f, but was %.4f",
                            nbAcceptees, nbTotales, expectedTaux, tauxAcceptation)
                    .isCloseTo(expectedTaux, org.assertj.core.data.Offset.offset(1e-9));
        }
    }

    /**
     * P21 (zero-demandes branch) — For any department with 0 demandes,
     * {@code tauxAcceptation = 0.0}.
     *
     * <p><b>Validates: Requirements 9.3</b>
     */
    @Property(tries = 100)
    void p21_tauxAcceptation_isZero_whenNoDemandes() throws Exception {

        // ── Arrange: create an isolated department with no demandes ───────────
        Departement dept = createDepartement();
        Long deptId = dept.getId();

        // Optionally create a teacher in the department (but no demandes)
        createTeacher(deptId);

        String token = adminToken();

        // ── Act: GET /api/v1/stats/departements/{id} ──────────────────────────
        MvcResult result = mockMvc.perform(
                        get("/api/v1/stats/departements/" + deptId)
                                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        JsonNode responseNode = objectMapper.readTree(responseBody);

        // ── Assert ────────────────────────────────────────────────────────────
        assertThat(responseNode.has("tauxAcceptation"))
                .as("Response should contain 'tauxAcceptation' field")
                .isTrue();

        double tauxAcceptation = responseNode.get("tauxAcceptation").asDouble();

        assertThat(tauxAcceptation)
                .as("tauxAcceptation should be exactly 0.0 when there are no demandes, but was %.4f",
                        tauxAcceptation)
                .isEqualTo(0.0);
    }

    // ── Value object for demande scenario ────────────────────────────────────

    /**
     * Holds the counts of demandes by status for a single property try.
     *
     * @param nbAcceptees  number of ACCEPTEE demandes
     * @param nbRefusees   number of REFUSEE demandes
     * @param nbEnAttente  number of EN_ATTENTE demandes
     */
    record DemandeScenario(int nbAcceptees, int nbRefusees, int nbEnAttente) {
        /** Total number of demandes across all statuses. */
        int total() {
            return nbAcceptees + nbRefusees + nbEnAttente;
        }
    }
}
