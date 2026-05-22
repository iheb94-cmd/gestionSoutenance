package com.example.gestionsoutenance.property;

import com.example.gestionsoutenance.entity.DemandeEncadrement;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.repository.AuthLogRepository;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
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
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Property-based tests for DemandeService / DemandeController using jqwik 1.9.0.
 *
 * P7  — Validates: Requirements 2.2
 * P8  — Validates: Requirements 2.3
 * P9  — Validates: Requirements 2.4, 2.5, 4.4
 * P10 — Validates: Requirements 2.6
 * P11 — Validates: Requirements 4.2
 * P12 — Validates: Requirements 4.3
 */
@JqwikSpringSupport
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DemandeServicePropertyTest {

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
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .findAndRegisterModules(); // registers JavaTimeModule for LocalDateTime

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
     * Generates a non-blank string of 1–50 alphanumeric characters.
     */
    @Provide
    Arbitrary<String> nonBlankStrings() {
        return Arbitraries.strings()
                .withCharRange('a', 'z')
                .ofMinLength(1)
                .ofMaxLength(50);
    }

    /**
     * Generates a valid titre projet (1–200 chars, well within the 500-char limit).
     */
    @Provide
    Arbitrary<String> validTitreProjet() {
        return Arbitraries.strings()
                .withCharRange('a', 'z')
                .ofMinLength(1)
                .ofMaxLength(200);
    }

    /**
     * Generates an encadrement count strictly below quota (0–4).
     */
    @Provide
    Arbitrary<Integer> belowQuotaCount() {
        return Arbitraries.integers().between(0, 4);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Creates and persists a TEACHER user with the given nbEtudiantsEncadres.
     * Returns the saved entity (with generated id).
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
     * Returns the saved entity (with generated id) and a valid JWT for it.
     */
    private UserWithToken createStudentWithToken() {
        int n = emailCounter.incrementAndGet();
        User student = User.builder()
                .nom("Etudiant")
                .prenom("Test" + n)
                .email("student_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.STUDENT)
                .build();
        User saved = userRepository.save(student);
        String token = jwtUtil.generateToken(saved);
        return new UserWithToken(saved, token);
    }

    /**
     * Creates and persists a TEACHER user and returns a valid JWT for them.
     */
    private UserWithToken createTeacherWithToken(int nbEncadres) {
        User teacher = createTeacher(nbEncadres);
        String token = jwtUtil.generateToken(teacher);
        return new UserWithToken(teacher, token);
    }

    /**
     * Persists a DemandeEncadrement with the given status for the given student/teacher pair.
     */
    private DemandeEncadrement createDemande(Long studentId, Long teacherId, StatutDemande statut) {
        DemandeEncadrement demande = DemandeEncadrement.builder()
                .etudiantId(studentId)
                .enseignantId(teacherId)
                .nomBinome1("Binome1")
                .nomBinome2(null)
                .titreProjet("Projet de test")
                .descriptionProjet("Description")
                .photoUrl(null)
                .lettreMotivationUrl(null)
                .statut(statut)
                .createdAt(LocalDateTime.now())
                .build();
        return demandeEncadrementRepository.save(demande);
    }

    /**
     * Builds a JSON body for POST /api/v1/demandes.
     */
    private String buildDemandeJson(Long enseignantId, String nomBinome1, String titreProjet) {
        return String.format(
                "{\"enseignantId\":%s,\"nomBinome1\":%s,\"titreProjet\":%s}",
                enseignantId == null ? "null" : enseignantId.toString(),
                nomBinome1 == null ? "null" : "\"" + nomBinome1 + "\"",
                titreProjet == null ? "null" : "\"" + titreProjet + "\""
        );
    }

    /** Simple value holder. */
    private record UserWithToken(User user, String token) {}

    // ── P7: Valid demande submission → status EN_ATTENTE ──────────────────────

    /**
     * P7 — For any valid {@code DemandeEncadrementRequest} (all required fields present,
     * teacher below quota, no active demande for the student), submitting the demande
     * SHALL result in a persisted record with status {@code EN_ATTENTE}.
     *
     * <p><b>Validates: Requirements 2.2</b>
     */
    @Property(tries = 100)
    void p7_validDemande_persistedWithStatusEnAttente(
            @ForAll("nonBlankStrings") String nomBinome1,
            @ForAll("validTitreProjet") String titreProjet,
            @ForAll("belowQuotaCount") int teacherEncadres) throws Exception {

        // Arrange: teacher below quota, student with no active demande
        User teacher = createTeacher(teacherEncadres);
        UserWithToken studentUwt = createStudentWithToken();

        String body = buildDemandeJson(teacher.getId(), nomBinome1, titreProjet);

        // Act: POST /api/v1/demandes with STUDENT JWT
        MvcResult result = mockMvc.perform(post("/api/v1/demandes")
                        .header("Authorization", "Bearer " + studentUwt.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        // Assert: response contains statut = EN_ATTENTE
        String responseBody = result.getResponse().getContentAsString();
        JsonNode responseNode = objectMapper.readTree(responseBody);

        assertThat(responseNode.has("statut"))
                .as("Response should contain a 'statut' field")
                .isTrue();

        String statut = responseNode.get("statut").asText();
        assertThat(statut)
                .as("Newly submitted demande should have statut EN_ATTENTE, but got: %s", statut)
                .isEqualTo("EN_ATTENTE");
    }

    // ── P8: Missing required fields → HTTP 400 with fieldErrors ──────────────

    /**
     * P8 — For any {@code DemandeEncadrementRequest} with one or more required fields
     * missing or blank, the response SHALL be HTTP 400 and the {@code fieldErrors} map
     * SHALL contain an entry for each missing/invalid field.
     *
     * <p><b>Validates: Requirements 2.3</b>
     */
    @Property(tries = 100)
    void p8_missingRequiredFields_returns400WithFieldErrors(
            @ForAll("missingFieldCombinations") MissingFieldsCase missingCase) throws Exception {

        // Arrange: a valid teacher and student (we need a valid student JWT)
        User teacher = createTeacher(0);
        UserWithToken studentUwt = createStudentWithToken();

        // Build request body with the specified missing fields
        Long enseignantId = missingCase.missingEnseignantId() ? null : teacher.getId();
        String nomBinome1 = missingCase.missingNomBinome1() ? null : "BinomeName";
        String titreProjet = missingCase.missingTitreProjet() ? null : "TitreProjet";

        String body = buildDemandeJson(enseignantId, nomBinome1, titreProjet);

        // Act: POST /api/v1/demandes with STUDENT JWT
        MvcResult result = mockMvc.perform(post("/api/v1/demandes")
                        .header("Authorization", "Bearer " + studentUwt.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andReturn();

        // Assert: response has fieldErrors containing each missing field
        String responseBody = result.getResponse().getContentAsString();
        JsonNode responseNode = objectMapper.readTree(responseBody);

        assertThat(responseNode.has("fieldErrors"))
                .as("400 response should contain a 'fieldErrors' field")
                .isTrue();

        JsonNode fieldErrors = responseNode.get("fieldErrors");

        if (missingCase.missingEnseignantId()) {
            assertThat(fieldErrors.has("enseignantId"))
                    .as("fieldErrors should contain 'enseignantId' when it is null")
                    .isTrue();
        }
        if (missingCase.missingNomBinome1()) {
            assertThat(fieldErrors.has("nomBinome1"))
                    .as("fieldErrors should contain 'nomBinome1' when it is blank/null")
                    .isTrue();
        }
        if (missingCase.missingTitreProjet()) {
            assertThat(fieldErrors.has("titreProjet"))
                    .as("fieldErrors should contain 'titreProjet' when it is blank/null")
                    .isTrue();
        }
    }

    /**
     * Generates combinations of missing required fields.
     * At least one field must be missing (all-present case is excluded).
     */
    @Provide
    Arbitrary<MissingFieldsCase> missingFieldCombinations() {
        // Generate booleans for each of the 3 required fields
        Arbitrary<Boolean> bool = Arbitraries.of(true, false);
        return Combinators.combine(bool, bool, bool)
                .as(MissingFieldsCase::new)
                .filter(c -> c.missingEnseignantId() || c.missingNomBinome1() || c.missingTitreProjet());
    }

    /** Represents which required fields are missing in a request. */
    private record MissingFieldsCase(
            boolean missingEnseignantId,
            boolean missingNomBinome1,
            boolean missingTitreProjet) {}

    // ── P9: Quota = 5 or active demande → HTTP 409 ───────────────────────────

    /**
     * P9 — For any teacher whose encadrement count equals 5, or for any student who
     * already has an active demande (status {@code EN_ATTENTE} or {@code ACCEPTEE}),
     * any new demande submission SHALL be rejected with HTTP 409.
     *
     * <p><b>Validates: Requirements 2.4, 2.5, 4.4</b>
     */
    @Property(tries = 100)
    void p9_quotaOrActiveDemande_returns409(
            @ForAll("conflictScenarios") ConflictScenario scenario) throws Exception {

        UserWithToken studentUwt = createStudentWithToken();
        User teacher;

        if (scenario == ConflictScenario.TEACHER_QUOTA_FULL) {
            // Teacher has reached quota of 5
            teacher = createTeacher(5);
        } else {
            // Teacher is available, but student already has an active demande
            teacher = createTeacher(0);
            StatutDemande existingStatut = (scenario == ConflictScenario.STUDENT_HAS_EN_ATTENTE)
                    ? StatutDemande.EN_ATTENTE
                    : StatutDemande.ACCEPTEE;
            createDemande(studentUwt.user().getId(), teacher.getId(), existingStatut);
        }

        String body = buildDemandeJson(teacher.getId(), "BinomeName", "TitreProjet");

        // Act: POST /api/v1/demandes with STUDENT JWT
        mockMvc.perform(post("/api/v1/demandes")
                        .header("Authorization", "Bearer " + studentUwt.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    /**
     * Generates conflict scenarios for P9.
     */
    @Provide
    Arbitrary<ConflictScenario> conflictScenarios() {
        return Arbitraries.of(ConflictScenario.values());
    }

    /** Represents the type of conflict that should trigger a 409. */
    private enum ConflictScenario {
        TEACHER_QUOTA_FULL,
        STUDENT_HAS_EN_ATTENTE,
        STUDENT_HAS_ACCEPTEE
    }

    // ── P10: Demande status always in {EN_ATTENTE, ACCEPTEE, REFUSEE} ─────────

    /**
     * P10 — For any student with a submitted demande, the status returned by the API
     * SHALL always be one of {@code EN_ATTENTE}, {@code ACCEPTEE}, or {@code REFUSEE}
     * — never null or an undefined value.
     *
     * <p><b>Validates: Requirements 2.6</b>
     */
    @Property(tries = 100)
    void p10_demandeStatus_alwaysValidEnum(
            @ForAll("validStatuts") StatutDemande statut) throws Exception {

        // Arrange: student with a demande in the given status
        User teacher = createTeacher(0);
        UserWithToken studentUwt = createStudentWithToken();
        createDemande(studentUwt.user().getId(), teacher.getId(), statut);

        // Act: GET /api/v1/demandes with STUDENT JWT
        MvcResult result = mockMvc.perform(get("/api/v1/demandes")
                        .header("Authorization", "Bearer " + studentUwt.token()))
                .andExpect(status().isOk())
                .andReturn();

        // Assert: the returned status is one of the valid enum values, never null
        String responseBody = result.getResponse().getContentAsString();
        JsonNode responseArray = objectMapper.readTree(responseBody);

        assertThat(responseArray.isArray())
                .as("Response should be a JSON array")
                .isTrue();
        assertThat(responseArray.size())
                .as("Student with a demande should see at least one result")
                .isGreaterThan(0);

        for (JsonNode demandeNode : responseArray) {
            assertThat(demandeNode.has("statut"))
                    .as("Each demande should have a 'statut' field")
                    .isTrue();

            JsonNode statutNode = demandeNode.get("statut");
            assertThat(statutNode.isNull())
                    .as("Statut should never be null")
                    .isFalse();

            String statutValue = statutNode.asText();
            assertThat(List.of("EN_ATTENTE", "ACCEPTEE", "REFUSEE"))
                    .as("Statut '%s' should be one of EN_ATTENTE, ACCEPTEE, REFUSEE", statutValue)
                    .contains(statutValue);
        }
    }

    /**
     * Generates all valid StatutDemande values.
     */
    @Provide
    Arbitrary<StatutDemande> validStatuts() {
        return Arbitraries.of(StatutDemande.values());
    }

    // ── P11: Accept demande → ACCEPTEE + counter incremented by 1 ────────────

    /**
     * P11 — For any pending demande, when the targeted teacher accepts it, the demande
     * status SHALL change to {@code ACCEPTEE} and the teacher's encadrement counter
     * SHALL be incremented by exactly 1.
     *
     * <p><b>Validates: Requirements 4.2</b>
     */
    @Property(tries = 100)
    void p11_acceptDemande_statusAccepteeAndCounterIncremented(
            @ForAll("belowQuotaCount") int initialEncadres) throws Exception {

        // Arrange: teacher below quota, student with a pending demande
        UserWithToken teacherUwt = createTeacherWithToken(initialEncadres);
        UserWithToken studentUwt = createStudentWithToken();
        DemandeEncadrement demande = createDemande(
                studentUwt.user().getId(),
                teacherUwt.user().getId(),
                StatutDemande.EN_ATTENTE);

        // Act: PATCH /api/v1/demandes/{id}/accepter with TEACHER JWT
        MvcResult result = mockMvc.perform(patch("/api/v1/demandes/" + demande.getId() + "/accepter")
                        .header("Authorization", "Bearer " + teacherUwt.token()))
                .andExpect(status().isOk())
                .andReturn();

        // Assert: response statut = ACCEPTEE
        String responseBody = result.getResponse().getContentAsString();
        JsonNode responseNode = objectMapper.readTree(responseBody);

        assertThat(responseNode.has("statut"))
                .as("Response should contain a 'statut' field")
                .isTrue();
        assertThat(responseNode.get("statut").asText())
                .as("Accepted demande should have statut ACCEPTEE")
                .isEqualTo("ACCEPTEE");

        // Assert: teacher's nbEtudiantsEncadres incremented by exactly 1
        User updatedTeacher = userRepository.findById(teacherUwt.user().getId())
                .orElseThrow(() -> new AssertionError("Teacher not found after accept"));

        assertThat(updatedTeacher.getNbEtudiantsEncadres())
                .as("Teacher's nbEtudiantsEncadres should be incremented by 1 (was %d, expected %d)",
                        initialEncadres, initialEncadres + 1)
                .isEqualTo(initialEncadres + 1);
    }

    // ── P12: Refuse demande → REFUSEE + counter unchanged ────────────────────

    /**
     * P12 — For any pending demande, when the targeted teacher refuses it, the demande
     * status SHALL change to {@code REFUSEE} and the teacher's encadrement counter
     * SHALL remain unchanged.
     *
     * <p><b>Validates: Requirements 4.3</b>
     */
    @Property(tries = 100)
    void p12_refuseDemande_statusRefuseeAndCounterUnchanged(
            @ForAll("belowQuotaCount") int initialEncadres) throws Exception {

        // Arrange: teacher below quota, student with a pending demande
        UserWithToken teacherUwt = createTeacherWithToken(initialEncadres);
        UserWithToken studentUwt = createStudentWithToken();
        DemandeEncadrement demande = createDemande(
                studentUwt.user().getId(),
                teacherUwt.user().getId(),
                StatutDemande.EN_ATTENTE);

        // Act: PATCH /api/v1/demandes/{id}/refuser with TEACHER JWT
        MvcResult result = mockMvc.perform(patch("/api/v1/demandes/" + demande.getId() + "/refuser")
                        .header("Authorization", "Bearer " + teacherUwt.token()))
                .andExpect(status().isOk())
                .andReturn();

        // Assert: response statut = REFUSEE
        String responseBody = result.getResponse().getContentAsString();
        JsonNode responseNode = objectMapper.readTree(responseBody);

        assertThat(responseNode.has("statut"))
                .as("Response should contain a 'statut' field")
                .isTrue();
        assertThat(responseNode.get("statut").asText())
                .as("Refused demande should have statut REFUSEE")
                .isEqualTo("REFUSEE");

        // Assert: teacher's nbEtudiantsEncadres is unchanged
        User updatedTeacher = userRepository.findById(teacherUwt.user().getId())
                .orElseThrow(() -> new AssertionError("Teacher not found after refuse"));

        assertThat(updatedTeacher.getNbEtudiantsEncadres())
                .as("Teacher's nbEtudiantsEncadres should remain %d after refusing a demande",
                        initialEncadres)
                .isEqualTo(initialEncadres);
    }
}
