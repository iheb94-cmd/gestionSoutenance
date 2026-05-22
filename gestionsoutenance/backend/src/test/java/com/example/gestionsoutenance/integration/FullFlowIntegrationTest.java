package com.example.gestionsoutenance.integration;

import com.example.gestionsoutenance.dto.request.CreateSoutenanceRequest;
import com.example.gestionsoutenance.dto.request.DemandeEncadrementRequest;
import com.example.gestionsoutenance.dto.request.LoginRequest;
import com.example.gestionsoutenance.dto.request.RegisterRequest;
import com.example.gestionsoutenance.dto.response.AuthResponse;
import com.example.gestionsoutenance.dto.response.DemandeResponse;
import com.example.gestionsoutenance.dto.response.SoutenanceResponse;
import com.example.gestionsoutenance.entity.Departement;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.enums.TypeSoutenance;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full happy-path integration test covering the complete workflow:
 * register → login → submit demande → accept demande → create soutenance → student views soutenance.
 *
 * <p>Extends {@link IntegrationTestBase} which starts the full Spring Boot application
 * on a random port backed by an H2 in-memory database (profile {@code test}).
 * The database is reset before each test by the base class {@code @BeforeEach} hook.
 */
class FullFlowIntegrationTest extends IntegrationTestBase {

    /**
     * Configure the RestTemplate to use Apache HttpClient 5 so that PATCH requests
     * are supported (Java's default HttpURLConnection does not support PATCH).
     */
    @BeforeEach
    void configureRestTemplate() {
        restTemplate.setRequestFactory(new HttpComponentsClientHttpRequestFactory());
    }

    @Test
    void fullRegistrationToSoutenanceFlow() {

        // ── Step 1: Register a student ────────────────────────────────────────
        String studentEmail = uniqueEmail("student");
        String studentPassword = "password123";

        RegisterRequest registerRequest = new RegisterRequest(
                "Dupont", "Alice", studentEmail, studentPassword, "Informatique", 3);

        ResponseEntity<AuthResponse> registerResponse = registerUser(registerRequest);

        assertThat(registerResponse.getStatusCode())
                .as("Step 1 — register student: expected 201 CREATED")
                .isEqualTo(HttpStatus.CREATED);
        assertThat(registerResponse.getBody()).isNotNull();
        assertThat(registerResponse.getBody().token())
                .as("Step 1 — register student: token must not be blank")
                .isNotBlank();
        assertThat(registerResponse.getBody().userId())
                .as("Step 1 — register student: userId must be set")
                .isNotNull();

        Long studentId = registerResponse.getBody().userId();

        // ── Step 2: Login as student ──────────────────────────────────────────
        ResponseEntity<AuthResponse> loginStudentResponse =
                loginUser(new LoginRequest(studentEmail, studentPassword));

        assertThat(loginStudentResponse.getStatusCode())
                .as("Step 2 — login student: expected 200 OK")
                .isEqualTo(HttpStatus.OK);
        assertThat(loginStudentResponse.getBody()).isNotNull();
        assertThat(loginStudentResponse.getBody().token())
                .as("Step 2 — login student: token must not be blank")
                .isNotBlank();

        String studentToken = loginStudentResponse.getBody().token();

        // ── Step 3: Create department and teacher via repositories ────────────
        Departement dept = createDepartement("Informatique");
        Long deptId = dept.getId();

        String teacherEmail = uniqueEmail("teacher");
        String teacherPassword = "teacherpass";
        User teacher = createTeacher(teacherEmail, teacherPassword, deptId);
        Long teacherId = teacher.getId();

        // Assign the student to the same department (register doesn't set departementId)
        userRepository.findById(studentId).ifPresent(student -> {
            student.setDepartementId(deptId);
            userRepository.save(student);
        });

        // ── Step 4: Submit a demande d'encadrement as student ─────────────────
        DemandeEncadrementRequest demandeRequest = new DemandeEncadrementRequest(
                teacherId,
                "Alice Dupont",
                null,
                "Système de gestion des soutenances PFE",
                "Développement d'une plateforme web pour gérer les soutenances.",
                null,
                null
        );

        ResponseEntity<DemandeResponse> submitDemandeResponse = restTemplate.postForEntity(
                url("/api/v1/demandes"),
                withAuth(demandeRequest, studentToken),
                DemandeResponse.class);

        assertThat(submitDemandeResponse.getStatusCode())
                .as("Step 4 — submit demande: expected 201 CREATED")
                .isEqualTo(HttpStatus.CREATED);
        assertThat(submitDemandeResponse.getBody()).isNotNull();
        assertThat(submitDemandeResponse.getBody().statut())
                .as("Step 4 — submit demande: status must be EN_ATTENTE")
                .isEqualTo(StatutDemande.EN_ATTENTE);
        assertThat(submitDemandeResponse.getBody().enseignantId())
                .as("Step 4 — submit demande: enseignantId must match")
                .isEqualTo(teacherId);
        assertThat(submitDemandeResponse.getBody().titreProjet())
                .as("Step 4 — submit demande: titreProjet must match")
                .isEqualTo("Système de gestion des soutenances PFE");

        Long demandeId = submitDemandeResponse.getBody().id();

        // ── Step 5: Login as teacher ──────────────────────────────────────────
        ResponseEntity<AuthResponse> loginTeacherResponse =
                loginUser(new LoginRequest(teacherEmail, teacherPassword));

        assertThat(loginTeacherResponse.getStatusCode())
                .as("Step 5 — login teacher: expected 200 OK")
                .isEqualTo(HttpStatus.OK);
        assertThat(loginTeacherResponse.getBody()).isNotNull();
        assertThat(loginTeacherResponse.getBody().token())
                .as("Step 5 — login teacher: token must not be blank")
                .isNotBlank();

        String teacherToken = loginTeacherResponse.getBody().token();

        // ── Step 6: Accept the demande as teacher ─────────────────────────────
        ResponseEntity<DemandeResponse> acceptDemandeResponse = restTemplate.exchange(
                url("/api/v1/demandes/" + demandeId + "/accepter"),
                org.springframework.http.HttpMethod.PATCH,
                withAuth(teacherToken),
                DemandeResponse.class);

        assertThat(acceptDemandeResponse.getStatusCode())
                .as("Step 6 — accept demande: expected 200 OK")
                .isEqualTo(HttpStatus.OK);
        assertThat(acceptDemandeResponse.getBody()).isNotNull();
        assertThat(acceptDemandeResponse.getBody().statut())
                .as("Step 6 — accept demande: status must be ACCEPTEE")
                .isEqualTo(StatutDemande.ACCEPTEE);
        assertThat(acceptDemandeResponse.getBody().id())
                .as("Step 6 — accept demande: id must match")
                .isEqualTo(demandeId);

        // Verify teacher's encadrement counter was incremented
        User updatedTeacher = userRepository.findById(teacherId).orElseThrow();
        assertThat(updatedTeacher.getNbEtudiantsEncadres())
                .as("Step 6 — accept demande: teacher encadrement counter must be 1")
                .isEqualTo(1);

        // ── Step 7: Create a chef de département via repository ───────────────
        String chefEmail = uniqueEmail("chef");
        String chefPassword = "chefpass123";
        User chef = createChefDept(chefEmail, chefPassword, deptId);
        Long chefId = chef.getId();

        // Login as chef to get token
        ResponseEntity<AuthResponse> loginChefResponse =
                loginUser(new LoginRequest(chefEmail, chefPassword));

        assertThat(loginChefResponse.getStatusCode())
                .as("Step 7 — login chef: expected 200 OK")
                .isEqualTo(HttpStatus.OK);
        assertThat(loginChefResponse.getBody()).isNotNull();

        String chefToken = loginChefResponse.getBody().token();

        // ── Step 8: Create a soutenance as chef de département ────────────────
        // Create a second teacher to serve as rapporteur (different from encadrant)
        String rapporteurEmail = uniqueEmail("rapporteur");
        User rapporteur = createTeacher(rapporteurEmail, "rapporteurpass", deptId);
        Long rapporteurId = rapporteur.getId();

        // Create a third teacher to serve as president du jury
        String presidentEmail = uniqueEmail("president");
        User president = createTeacher(presidentEmail, "presidentpass", deptId);
        Long presidentId = president.getId();

        LocalDate soutenanceDate = LocalDate.of(2025, 9, 15);
        LocalTime heureDebut = LocalTime.of(9, 0);
        LocalTime heureFin = LocalTime.of(11, 0);

        CreateSoutenanceRequest createSoutenanceRequest = new CreateSoutenanceRequest(
                TypeSoutenance.FINALE,
                demandeId,
                soutenanceDate,
                heureDebut,
                heureFin,
                "Salle A101",
                rapporteurId,
                presidentId
        );

        ResponseEntity<SoutenanceResponse> createSoutenanceResponse = restTemplate.postForEntity(
                url("/api/v1/soutenances"),
                withAuth(createSoutenanceRequest, chefToken),
                SoutenanceResponse.class);

        assertThat(createSoutenanceResponse.getStatusCode())
                .as("Step 8 — create soutenance: expected 201 CREATED")
                .isEqualTo(HttpStatus.CREATED);
        assertThat(createSoutenanceResponse.getBody()).isNotNull();

        SoutenanceResponse createdSoutenance = createSoutenanceResponse.getBody();
        assertThat(createdSoutenance.id())
                .as("Step 8 — create soutenance: id must be set")
                .isNotNull();
        assertThat(createdSoutenance.type())
                .as("Step 8 — create soutenance: type must be FINALE")
                .isEqualTo(TypeSoutenance.FINALE);
        assertThat(createdSoutenance.dateSoutenance())
                .as("Step 8 — create soutenance: date must match")
                .isEqualTo(soutenanceDate);
        assertThat(createdSoutenance.heureDebut())
                .as("Step 8 — create soutenance: heureDebut must match")
                .isEqualTo(heureDebut);
        assertThat(createdSoutenance.heureFin())
                .as("Step 8 — create soutenance: heureFin must match")
                .isEqualTo(heureFin);
        assertThat(createdSoutenance.salle())
                .as("Step 8 — create soutenance: salle must match")
                .isEqualTo("Salle A101");
        assertThat(createdSoutenance.nomEtudiant())
                .as("Step 8 — create soutenance: nomEtudiant must be present")
                .isNotBlank();
        assertThat(createdSoutenance.titreProjet())
                .as("Step 8 — create soutenance: titreProjet must be present")
                .isNotBlank();
        assertThat(createdSoutenance.nomRapporteur())
                .as("Step 8 — create soutenance: nomRapporteur must be present")
                .isNotBlank();
        assertThat(createdSoutenance.nomPresidentJury())
                .as("Step 8 — create soutenance: nomPresidentJury must be present")
                .isNotBlank();
        assertThat(createdSoutenance.nomEncadrant())
                .as("Step 8 — create soutenance: nomEncadrant must be present")
                .isNotBlank();

        Long soutenanceId = createdSoutenance.id();

        // ── Step 9: Verify student can see their soutenance ───────────────────
        @SuppressWarnings("unchecked")
        ResponseEntity<List> studentSoutenancesResponse = restTemplate.exchange(
                url("/api/v1/soutenances"),
                org.springframework.http.HttpMethod.GET,
                withAuth(studentToken),
                List.class);

        assertThat(studentSoutenancesResponse.getStatusCode())
                .as("Step 9 — student views soutenances: expected 200 OK")
                .isEqualTo(HttpStatus.OK);
        assertThat(studentSoutenancesResponse.getBody())
                .as("Step 9 — student views soutenances: list must not be empty")
                .isNotEmpty();

        // Verify the soutenance details via GET /api/v1/soutenances/{id}
        ResponseEntity<SoutenanceResponse> soutenanceByIdResponse = restTemplate.exchange(
                url("/api/v1/soutenances/" + soutenanceId),
                org.springframework.http.HttpMethod.GET,
                withAuth(studentToken),
                SoutenanceResponse.class);

        assertThat(soutenanceByIdResponse.getStatusCode())
                .as("Step 9 — student views soutenance by id: expected 200 OK")
                .isEqualTo(HttpStatus.OK);
        assertThat(soutenanceByIdResponse.getBody()).isNotNull();

        SoutenanceResponse studentSoutenance = soutenanceByIdResponse.getBody();
        assertThat(studentSoutenance.id())
                .as("Step 9 — soutenance id must match")
                .isEqualTo(soutenanceId);
        assertThat(studentSoutenance.dateSoutenance())
                .as("Step 9 — soutenance date must match")
                .isEqualTo(soutenanceDate);
        assertThat(studentSoutenance.salle())
                .as("Step 9 — soutenance salle must match")
                .isEqualTo("Salle A101");
        assertThat(studentSoutenance.nomEtudiant())
                .as("Step 9 — soutenance nomEtudiant must be present")
                .isNotBlank();
        assertThat(studentSoutenance.titreProjet())
                .as("Step 9 — soutenance titreProjet must be present")
                .isNotBlank();
        assertThat(studentSoutenance.nomRapporteur())
                .as("Step 9 — soutenance nomRapporteur must be present")
                .isNotBlank();
        assertThat(studentSoutenance.nomPresidentJury())
                .as("Step 9 — soutenance nomPresidentJury must be present")
                .isNotBlank();
        assertThat(studentSoutenance.nomEncadrant())
                .as("Step 9 — soutenance nomEncadrant must be present")
                .isNotBlank();
    }
}
