package com.example.gestionsoutenance.property;

import com.example.gestionsoutenance.entity.DemandeEncadrement;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.repository.AuthLogRepository;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import com.example.gestionsoutenance.security.JwtUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Property-based tests for EnseignantService using jqwik 1.9.0.
 *
 * P6  — Validates: Requirements 2.1
 * P13 — Validates: Requirements 4.5
 */
@JqwikSpringSupport
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EnseignantServicePropertyTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DemandeEncadrementRepository demandeEncadrementRepository;

    @Autowired
    private AuthLogRepository authLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /** Counter used to generate unique emails across property tries. */
    private static final AtomicInteger emailCounter = new AtomicInteger(0);

    // ── Database cleanup ──────────────────────────────────────────────────────

    @BeforeEach
    void cleanDatabase() {
        demandeEncadrementRepository.deleteAll();
        authLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ── Generators ────────────────────────────────────────────────────────────

    /**
     * Generates a list of 1–8 encadrement counts in the range [0, 6].
     * This covers both below-quota (< 5) and at/above-quota (≥ 5) teachers.
     */
    @Provide
    Arbitrary<List<Integer>> teacherEncadrementCounts() {
        Arbitrary<Integer> count = Arbitraries.integers().between(0, 6);
        return count.list().ofMinSize(1).ofMaxSize(8);
    }

    /**
     * Generates a single encadrement count in the range [0, 4] (below quota).
     * Used for P13 where we need a valid teacher with a known count.
     */
    @Provide
    Arbitrary<Integer> belowQuotaCount() {
        return Arbitraries.integers().between(0, 4);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Creates and persists a TEACHER user with the given nbEtudiantsEncadres.
     */
    private User createTeacher(int nbEncadres) {
        int n = emailCounter.incrementAndGet();
        User teacher = User.builder()
                .nom("Enseignant")
                .prenom("Test" + n)
                .email("teacher_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.TEACHER)
                .nbEtudiantsEncadres(nbEncadres)
                .build();
        return userRepository.save(teacher);
    }

    /**
     * Creates and persists a STUDENT user.
     */
    private User createStudent() {
        int n = emailCounter.incrementAndGet();
        User student = User.builder()
                .nom("Etudiant")
                .prenom("Test" + n)
                .email("student_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.STUDENT)
                .build();
        return userRepository.save(student);
    }

    /**
     * Creates and persists an ADMIN user and returns a valid JWT for them.
     */
    private String adminToken() {
        int n = emailCounter.incrementAndGet();
        User admin = User.builder()
                .nom("Admin")
                .prenom("Test" + n)
                .email("admin_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.ADMIN)
                .build();
        User saved = userRepository.save(admin);
        return jwtUtil.generateToken(saved);
    }

    /**
     * Creates and persists a STUDENT user and returns a valid JWT for them.
     */
    private String studentToken() {
        int n = emailCounter.incrementAndGet();
        User student = User.builder()
                .nom("Student")
                .prenom("Test" + n)
                .email("student_tok_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.STUDENT)
                .build();
        User saved = userRepository.save(student);
        return jwtUtil.generateToken(saved);
    }

    /**
     * Creates N accepted DemandeEncadrement records for the given teacher,
     * each linked to a distinct student.
     */
    private void createAcceptedDemandes(User teacher, int count) {
        for (int i = 0; i < count; i++) {
            User student = createStudent();
            DemandeEncadrement demande = DemandeEncadrement.builder()
                    .etudiantId(student.getId())
                    .enseignantId(teacher.getId())
                    .nomBinome1(student.getNom() + " " + student.getPrenom())
                    .nomBinome2(null)
                    .titreProjet("Projet " + i)
                    .descriptionProjet("Description du projet " + i)
                    .photoUrl(null)
                    .lettreMotivationUrl(null)
                    .statut(StatutDemande.ACCEPTEE)
                    .build();
            demandeEncadrementRepository.save(demande);
        }
    }

    // ── P6: GET /api/v1/enseignants returns only teachers with nbEtudiantsEncadres < 5 ──

    /**
     * P6 — For any set of teachers with varying encadrement counts,
     * {@code GET /api/v1/enseignants} returns only teachers with count < 5.
     *
     * Validates: Requirements 2.1
     */
    @Property(tries = 100)
    void p6_listEnseignants_returnsOnlyTeachersWithCountLessThan5(
            @ForAll("teacherEncadrementCounts") List<Integer> counts) throws Exception {

        // Persist teachers with the generated encadrement counts
        List<User> savedTeachers = new ArrayList<>();
        for (int count : counts) {
            savedTeachers.add(createTeacher(count));
        }

        // Use a STUDENT token (STUDENT, CHEF_DEPT, ADMIN are all allowed)
        String token = studentToken();

        // Call GET /api/v1/enseignants
        MvcResult result = mockMvc.perform(get("/api/v1/enseignants")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        JsonNode responseArray = objectMapper.readTree(responseBody);

        assertThat(responseArray.isArray())
                .as("Response should be a JSON array")
                .isTrue();

        // Every teacher in the response must have nbEtudiantsEncadres < 5
        for (JsonNode teacherNode : responseArray) {
            int nbEncadres = teacherNode.get("nbEtudiantsEncadres").asInt();
            assertThat(nbEncadres)
                    .as("Every teacher in the response must have nbEtudiantsEncadres < 5, but found %d", nbEncadres)
                    .isLessThan(5);
        }

        // Collect the IDs of teachers created in this try
        java.util.Set<Long> createdIds = savedTeachers.stream()
                .map(User::getId)
                .collect(java.util.stream.Collectors.toSet());

        // Collect the IDs returned in the response
        java.util.Set<Long> returnedIds = new java.util.HashSet<>();
        for (JsonNode teacherNode : responseArray) {
            returnedIds.add(teacherNode.get("id").asLong());
        }

        // For each teacher created in this try:
        // - if count < 5, it MUST appear in the response
        // - if count >= 5, it MUST NOT appear in the response
        for (User teacher : savedTeachers) {
            boolean shouldBeIncluded = teacher.getNbEtudiantsEncadres() < 5;
            if (shouldBeIncluded) {
                assertThat(returnedIds)
                        .as("Teacher with id=%d and nbEncadres=%d should be in the response",
                                teacher.getId(), teacher.getNbEtudiantsEncadres())
                        .contains(teacher.getId());
            } else {
                assertThat(returnedIds)
                        .as("Teacher with id=%d and nbEncadres=%d should NOT be in the response",
                                teacher.getId(), teacher.getNbEtudiantsEncadres())
                        .doesNotContain(teacher.getId());
            }
        }
    }

    // ── P13: nbEtudiantsEncadres from API equals the length of the encadrés list ──

    /**
     * P13 — For any teacher, {@code nbEtudiantsEncadres} from the API equals
     * the length of the encadrés list returned by {@code GET /api/v1/enseignants/{id}/etudiants}.
     *
     * Validates: Requirements 4.5
     */
    @Property(tries = 100)
    void p13_nbEtudiantsEncadres_equalsLengthOfEncadresList(
            @ForAll("belowQuotaCount") int nbEncadres) throws Exception {

        // Create a teacher with the given encadrement count
        User teacher = createTeacher(nbEncadres);

        // Create exactly nbEncadres accepted demandes for this teacher
        createAcceptedDemandes(teacher, nbEncadres);

        // Use an ADMIN token (TEACHER and ADMIN are allowed for /{id}/etudiants)
        String token = adminToken();

        // Call GET /api/v1/enseignants/{id}/etudiants
        MvcResult result = mockMvc.perform(get("/api/v1/enseignants/" + teacher.getId() + "/etudiants")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        JsonNode responseNode = objectMapper.readTree(responseBody);

        // The response is an EnseignantDetailResponse with fields: enseignant, etudiantsEncadres
        assertThat(responseNode.has("enseignant"))
                .as("Response should have an 'enseignant' field")
                .isTrue();
        assertThat(responseNode.has("etudiantsEncadres"))
                .as("Response should have an 'etudiantsEncadres' field")
                .isTrue();

        // nbEtudiantsEncadres from the enseignant object
        int nbFromApi = responseNode.get("enseignant").get("nbEtudiantsEncadres").asInt();

        // Length of the etudiantsEncadres list
        int listLength = responseNode.get("etudiantsEncadres").size();

        assertThat(nbFromApi)
                .as("nbEtudiantsEncadres from API (%d) should equal the teacher's set count (%d)",
                        nbFromApi, nbEncadres)
                .isEqualTo(nbEncadres);

        assertThat(listLength)
                .as("etudiantsEncadres list length (%d) should equal nbEtudiantsEncadres (%d)",
                        listLength, nbFromApi)
                .isEqualTo(nbFromApi);
    }
}
