package com.example.gestionsoutenance.integration;

import com.example.gestionsoutenance.dto.response.StatsDepartementResponse;
import com.example.gestionsoutenance.entity.DemandeEncadrement;
import com.example.gestionsoutenance.entity.Departement;
import com.example.gestionsoutenance.entity.Soutenance;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.enums.TypeSoutenance;
import com.example.gestionsoutenance.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Performance integration test for the statistics endpoint.
 *
 * <p>Seeds the database with 5 departments, each containing:
 * <ul>
 *   <li>20 students (role STUDENT)</li>
 *   <li>10 teachers (role TEACHER)</li>
 *   <li>1 chef de département (role CHEF_DEPT)</li>
 *   <li>25 demandes d'encadrement (mix of EN_ATTENTE, ACCEPTEE, REFUSEE)</li>
 *   <li>15 soutenances (linked to accepted demandes)</li>
 * </ul>
 *
 * <p>Then calls {@code GET /api/v1/stats} as an ADMIN user and asserts:
 * <ol>
 *   <li>The response arrives in less than 3 seconds.</li>
 *   <li>The response contains exactly 5 department stats entries.</li>
 *   <li>Each entry has the correct structure (all required fields present).</li>
 * </ol>
 */
class StatisticsPerformanceIntegrationTest extends IntegrationTestBase {

    private static final int NUM_DEPARTMENTS = 5;
    private static final int STUDENTS_PER_DEPT = 20;
    private static final int TEACHERS_PER_DEPT = 10;
    private static final int DEMANDES_PER_DEPT = 25;
    private static final int SOUTENANCES_PER_DEPT = 15;
    private static final long MAX_RESPONSE_TIME_MS = 3_000L;

    @Autowired
    private JwtUtil jwtUtil;

    @Test
    void statisticsEndpointRespondsUnder3SecondsWithLargeDataset() {

        // ── Step 1: Seed the database ─────────────────────────────────────────
        seedDatabase();

        // ── Step 2: Create an ADMIN user and get a JWT token ──────────────────
        String adminEmail = uniqueEmail("admin_perf");
        User admin = createAdmin(adminEmail, "adminpass123");
        String adminToken = jwtUtil.generateToken(admin);

        // ── Step 3: Call GET /api/v1/stats and measure response time ──────────
        Instant start = Instant.now();

        ResponseEntity<List<StatsDepartementResponse>> response = restTemplate.exchange(
                url("/api/v1/stats"),
                HttpMethod.GET,
                withAuth(adminToken),
                new ParameterizedTypeReference<List<StatsDepartementResponse>>() {}
        );

        long elapsedMs = Instant.now().toEpochMilli() - start.toEpochMilli();

        // ── Step 4: Assert response time < 3 seconds ──────────────────────────
        assertThat(elapsedMs)
                .as("GET /api/v1/stats must respond in less than %d ms (actual: %d ms)",
                        MAX_RESPONSE_TIME_MS, elapsedMs)
                .isLessThan(MAX_RESPONSE_TIME_MS);

        // ── Step 5: Assert HTTP 200 and body is present ───────────────────────
        assertThat(response.getStatusCode())
                .as("GET /api/v1/stats must return HTTP 200")
                .isEqualTo(HttpStatus.OK);

        List<StatsDepartementResponse> stats = response.getBody();
        assertThat(stats)
                .as("Response body must not be null")
                .isNotNull();

        // ── Step 6: Assert exactly 5 department entries ───────────────────────
        assertThat(stats)
                .as("Response must contain exactly %d department stats entries", NUM_DEPARTMENTS)
                .hasSize(NUM_DEPARTMENTS);

        // ── Step 7: Assert each entry has the correct structure ───────────────
        for (StatsDepartementResponse entry : stats) {
            assertThat(entry.departementId())
                    .as("departementId must not be null for entry: %s", entry.nomDepartement())
                    .isNotNull();

            assertThat(entry.nomDepartement())
                    .as("nomDepartement must not be blank")
                    .isNotBlank();

            assertThat(entry.nbEtudiants())
                    .as("nbEtudiants must be >= 0 for dept: %s", entry.nomDepartement())
                    .isGreaterThanOrEqualTo(0);

            assertThat(entry.nbSoutenancesPlanifiees())
                    .as("nbSoutenancesPlanifiees must be >= 0 for dept: %s", entry.nomDepartement())
                    .isGreaterThanOrEqualTo(0);

            assertThat(entry.nbEnseignantsActifs())
                    .as("nbEnseignantsActifs must be >= 0 for dept: %s", entry.nomDepartement())
                    .isGreaterThanOrEqualTo(0);

            assertThat(entry.tauxAcceptation())
                    .as("tauxAcceptation must be between 0.0 and 1.0 for dept: %s", entry.nomDepartement())
                    .isBetween(0.0, 1.0);

            // Verify expected counts match seeded data
            assertThat(entry.nbEtudiants())
                    .as("nbEtudiants must equal %d for dept: %s", STUDENTS_PER_DEPT, entry.nomDepartement())
                    .isEqualTo(STUDENTS_PER_DEPT);

            assertThat(entry.nbEnseignantsActifs())
                    .as("nbEnseignantsActifs must equal %d for dept: %s", TEACHERS_PER_DEPT, entry.nomDepartement())
                    .isEqualTo(TEACHERS_PER_DEPT);

            assertThat(entry.nbSoutenancesPlanifiees())
                    .as("nbSoutenancesPlanifiees must equal %d for dept: %s", SOUTENANCES_PER_DEPT, entry.nomDepartement())
                    .isEqualTo(SOUTENANCES_PER_DEPT);
        }
    }

    // ── Seeding helpers ───────────────────────────────────────────────────────

    /**
     * Seeds the database with {@value #NUM_DEPARTMENTS} departments, each containing
     * students, teachers, a chef, demandes, and soutenances.
     *
     * <p>Uses direct repository saves (not HTTP calls) to keep setup fast.
     */
    private void seedDatabase() {
        for (int d = 0; d < NUM_DEPARTMENTS; d++) {
            seedDepartment(d);
        }
    }

    /**
     * Seeds a single department with all required data.
     *
     * @param deptIndex zero-based department index (used to generate unique names/emails)
     */
    private void seedDepartment(int deptIndex) {
        // Create department
        Departement dept = departementRepository.save(
                Departement.builder()
                        .nom("Département " + deptIndex)
                        .build()
        );
        Long deptId = dept.getId();

        // Create 1 chef de département
        createChefDept(uniqueEmail("chef_d" + deptIndex), "chefpass123", deptId);

        // Create 10 teachers
        List<User> teachers = new ArrayList<>();
        for (int t = 0; t < TEACHERS_PER_DEPT; t++) {
            User teacher = userRepository.save(User.builder()
                    .nom("Enseignant" + t)
                    .prenom("Dept" + deptIndex)
                    .email(uniqueEmail("teacher_d" + deptIndex + "_t" + t))
                    .passwordHash(passwordEncoder.encode("pass"))
                    .role(Role.TEACHER)
                    .departementId(deptId)
                    .nbEtudiantsEncadres(0)
                    .build());
            teachers.add(teacher);
        }

        // Create 20 students
        List<User> students = new ArrayList<>();
        for (int s = 0; s < STUDENTS_PER_DEPT; s++) {
            User student = userRepository.save(User.builder()
                    .nom("Etudiant" + s)
                    .prenom("Dept" + deptIndex)
                    .email(uniqueEmail("student_d" + deptIndex + "_s" + s))
                    .passwordHash(passwordEncoder.encode("pass"))
                    .role(Role.STUDENT)
                    .departementId(deptId)
                    .nbEtudiantsEncadres(0)
                    .build());
            students.add(student);
        }

        // Create 25 demandes with a mix of statuses
        // Distribution: 10 EN_ATTENTE, 10 ACCEPTEE, 5 REFUSEE
        // We need at least 15 ACCEPTEE demandes to link to 15 soutenances,
        // but we only have 25 demandes total. Use 15 ACCEPTEE + 5 REFUSEE + 5 EN_ATTENTE.
        List<Long> acceptedDemandeIds = new ArrayList<>();
        StatutDemande[] statutCycle = {
                StatutDemande.ACCEPTEE,   // 0
                StatutDemande.ACCEPTEE,   // 1
                StatutDemande.ACCEPTEE,   // 2
                StatutDemande.EN_ATTENTE, // 3
                StatutDemande.REFUSEE     // 4
        };

        for (int i = 0; i < DEMANDES_PER_DEPT; i++) {
            User student = students.get(i % students.size());
            User teacher = teachers.get(i % teachers.size());
            StatutDemande statut = statutCycle[i % statutCycle.length];

            DemandeEncadrement demande = demandeEncadrementRepository.save(
                    DemandeEncadrement.builder()
                            .etudiantId(student.getId())
                            .enseignantId(teacher.getId())
                            .nomBinome1(student.getNom() + " " + student.getPrenom())
                            .titreProjet("Projet " + deptIndex + "-" + i)
                            .statut(statut)
                            .build()
            );

            if (statut == StatutDemande.ACCEPTEE) {
                acceptedDemandeIds.add(demande.getId());
            }
        }

        // Create 15 soutenances linked to the first 15 accepted demandes
        // Use two extra teachers as rapporteur and presidentJury
        User rapporteur = teachers.get(0);
        User presidentJury = teachers.get(1);

        int soutenancesCreated = 0;
        for (Long demandeId : acceptedDemandeIds) {
            if (soutenancesCreated >= SOUTENANCES_PER_DEPT) {
                break;
            }
            // Spread soutenances across different dates and rooms to avoid conflicts
            LocalDate date = LocalDate.of(2025, 9, 1).plusDays(soutenancesCreated);
            LocalTime heureDebut = LocalTime.of(9, 0);
            LocalTime heureFin = LocalTime.of(11, 0);
            String salle = "Salle_D" + deptIndex + "_" + soutenancesCreated;

            soutenanceRepository.save(Soutenance.builder()
                    .demandeId(demandeId)
                    .type(TypeSoutenance.FINALE)
                    .date(date)
                    .heureDebut(heureDebut)
                    .heureFin(heureFin)
                    .salle(salle)
                    .rapporteurId(rapporteur.getId())
                    .presidentJuryId(presidentJury.getId())
                    .build());

            soutenancesCreated++;
        }
    }
}
