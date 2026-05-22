package com.example.gestionsoutenance.property;

import com.example.gestionsoutenance.entity.DemandeEncadrement;
import com.example.gestionsoutenance.entity.Soutenance;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.enums.TypeSoutenance;
import com.example.gestionsoutenance.repository.AuthLogRepository;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.SoutenanceRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import com.example.gestionsoutenance.security.JwtUtil;
import com.fasterxml.jackson.databind.DeserializationFeature;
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

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Property-based tests for UserService / EnseignantController using jqwik 1.9.0.
 *
 * P19 — Validates: Requirements 7.2, 8.2
 * P20 — Validates: Requirements 7.4, 7.5, 8.4, 8.5
 */
@JqwikSpringSupport
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserServicePropertyTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DemandeEncadrementRepository demandeEncadrementRepository;

    @Autowired
    private SoutenanceRepository soutenanceRepository;

    @Autowired
    private AuthLogRepository authLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .findAndRegisterModules();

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
     * Generates a valid role for the caller creating a teacher: CHEF_DEPT or ADMIN.
     */
    @Provide
    Arbitrary<Role> callerRoles() {
        return Arbitraries.of(Role.CHEF_DEPT, Role.ADMIN);
    }

    /**
     * Generates a boolean indicating whether the teacher has an active encadrement (true)
     * or a planned soutenance (false) — used for P20 constraint testing.
     */
    @Provide
    Arbitrary<DeletionConstraint> deletionConstraints() {
        return Arbitraries.of(DeletionConstraint.values());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Creates and persists a TEACHER user with no encadrements.
     */
    private User createTeacher() {
        int n = emailCounter.incrementAndGet();
        User teacher = User.builder()
                .nom("Enseignant")
                .prenom("Test" + n)
                .email("teacher_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.TEACHER)
                .departementId(1L)
                .nbEtudiantsEncadres(0)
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
                .departementId(1L)
                .build();
        return userRepository.save(student);
    }

    /**
     * Creates and persists a caller user (CHEF_DEPT or ADMIN) and returns a valid JWT.
     */
    private String callerToken(Role callerRole) {
        int n = emailCounter.incrementAndGet();
        User caller = User.builder()
                .nom("Caller")
                .prenom("Test" + n)
                .email("caller_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(callerRole)
                .departementId(1L)
                .build();
        User saved = userRepository.save(caller);
        return jwtUtil.generateToken(saved);
    }

    /**
     * Creates and persists an ADMIN user and returns a valid JWT.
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
     * Creates an accepted DemandeEncadrement linking the given student and teacher.
     */
    private DemandeEncadrement createAcceptedDemande(Long studentId, Long teacherId) {
        DemandeEncadrement demande = DemandeEncadrement.builder()
                .etudiantId(studentId)
                .enseignantId(teacherId)
                .nomBinome1("Binome1")
                .nomBinome2(null)
                .titreProjet("Projet Test")
                .descriptionProjet("Description du projet")
                .photoUrl(null)
                .lettreMotivationUrl(null)
                .statut(StatutDemande.ACCEPTEE)
                .build();
        return demandeEncadrementRepository.save(demande);
    }

    /**
     * Creates a Soutenance where the given teacher is rapporteur.
     */
    private Soutenance createSoutenanceWithRapporteur(Long demandeId, Long rapporteurId, Long presidentJuryId) {
        Soutenance soutenance = Soutenance.builder()
                .demandeId(demandeId)
                .type(TypeSoutenance.FINALE)
                .date(LocalDate.of(2026, 6, 15))
                .heureDebut(LocalTime.of(9, 0))
                .heureFin(LocalTime.of(10, 0))
                .salle("A101")
                .rapporteurId(rapporteurId)
                .presidentJuryId(presidentJuryId)
                .build();
        return soutenanceRepository.save(soutenance);
    }

    /**
     * Builds the JSON body for POST /api/v1/enseignants.
     */
    private String buildCreateTeacherJson(String nom, String prenom, String email) {
        return String.format(
                "{\"nom\":\"%s\",\"prenom\":\"%s\",\"email\":\"%s\",\"password\":\"password123\",\"departementId\":1}",
                nom, prenom, email);
    }

    // ── P19: Duplicate email → HTTP 409 ───────────────────────────────────────

    /**
     * P19 — For any existing user email, creating a new user (via POST /api/v1/enseignants)
     * with that same email returns HTTP 409.
     *
     * <p><b>Validates: Requirements 7.2, 8.2</b>
     */
    @Property(tries = 100)
    void p19_duplicateEmail_returns409(
            @ForAll("callerRoles") Role callerRole) throws Exception {

        // Create an existing user (teacher) with a unique email
        int n = emailCounter.incrementAndGet();
        String existingEmail = "existing_" + n + "@example.com";

        User existingUser = User.builder()
                .nom("Existing")
                .prenom("User" + n)
                .email(existingEmail)
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.TEACHER)
                .departementId(1L)
                .nbEtudiantsEncadres(0)
                .build();
        userRepository.save(existingUser);

        // Get a token for the caller (CHEF_DEPT or ADMIN)
        String token = callerToken(callerRole);

        // Attempt to create a new teacher with the same email
        String body = buildCreateTeacherJson("Nouveau", "Enseignant", existingEmail);

        // Act: POST /api/v1/enseignants with duplicate email → 409
        mockMvc.perform(post("/api/v1/enseignants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    // ── P20: Deletion constraints respected ───────────────────────────────────

    /**
     * P20 — Teacher with ≥ 1 encadré or ≥ 1 planned soutenance → deletion rejected with HTTP 409.
     * Teacher with 0 encadrés and 0 planned soutenances → deletion succeeds (HTTP 204).
     *
     * <p><b>Validates: Requirements 7.4, 7.5, 8.4, 8.5</b>
     */
    @Property(tries = 100)
    void p20_teacherDeletion_respectsIntegrityConstraints(
            @ForAll("deletionConstraints") DeletionConstraint constraint) throws Exception {

        String adminToken = adminToken();

        switch (constraint) {
            case HAS_ACTIVE_ENCADREMENT -> {
                // Teacher has an active (ACCEPTEE) encadrement → deletion must be rejected
                User teacher = createTeacher();
                User student = createStudent();
                createAcceptedDemande(student.getId(), teacher.getId());

                // Act: DELETE /api/v1/enseignants/{id} → 409
                mockMvc.perform(delete("/api/v1/enseignants/" + teacher.getId())
                                .header("Authorization", "Bearer " + adminToken))
                        .andExpect(status().isConflict());
            }

            case HAS_PLANNED_SOUTENANCE_AS_RAPPORTEUR -> {
                // Teacher is rapporteur in a planned soutenance → deletion must be rejected
                User teacher = createTeacher();
                User otherTeacher = createTeacher();
                User student = createStudent();
                // Need a demande to link to the soutenance
                User encadrant = createTeacher();
                DemandeEncadrement demande = createAcceptedDemande(student.getId(), encadrant.getId());
                createSoutenanceWithRapporteur(demande.getId(), teacher.getId(), otherTeacher.getId());

                // Act: DELETE /api/v1/enseignants/{id} → 409
                mockMvc.perform(delete("/api/v1/enseignants/" + teacher.getId())
                                .header("Authorization", "Bearer " + adminToken))
                        .andExpect(status().isConflict());
            }

            case HAS_PLANNED_SOUTENANCE_AS_PRESIDENT_JURY -> {
                // Teacher is presidentJury in a planned soutenance → deletion must be rejected
                User teacher = createTeacher();
                User otherTeacher = createTeacher();
                User student = createStudent();
                User encadrant = createTeacher();
                DemandeEncadrement demande = createAcceptedDemande(student.getId(), encadrant.getId());
                // teacher is presidentJury here
                createSoutenanceWithRapporteur(demande.getId(), otherTeacher.getId(), teacher.getId());

                // Act: DELETE /api/v1/enseignants/{id} → 409
                mockMvc.perform(delete("/api/v1/enseignants/" + teacher.getId())
                                .header("Authorization", "Bearer " + adminToken))
                        .andExpect(status().isConflict());
            }

            case NO_CONSTRAINTS -> {
                // Teacher has no encadrés and no planned soutenances → deletion must succeed
                User teacher = createTeacher();

                // Act: DELETE /api/v1/enseignants/{id} → 204 No Content
                mockMvc.perform(delete("/api/v1/enseignants/" + teacher.getId())
                                .header("Authorization", "Bearer " + adminToken))
                        .andExpect(status().isNoContent());
            }
        }
    }

    // ── Enum for P20 constraint scenarios ────────────────────────────────────

    /**
     * Represents the different deletion constraint scenarios for P20.
     */
    private enum DeletionConstraint {
        /** Teacher has at least one active (EN_ATTENTE or ACCEPTEE) encadrement. */
        HAS_ACTIVE_ENCADREMENT,
        /** Teacher is assigned as rapporteur in at least one planned soutenance. */
        HAS_PLANNED_SOUTENANCE_AS_RAPPORTEUR,
        /** Teacher is assigned as presidentJury in at least one planned soutenance. */
        HAS_PLANNED_SOUTENANCE_AS_PRESIDENT_JURY,
        /** Teacher has no encadrés and no planned soutenances — deletion should succeed. */
        NO_CONSTRAINTS
    }
}
