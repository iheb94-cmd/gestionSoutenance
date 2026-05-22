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

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Property-based tests for SoutenanceService / SoutenanceController using jqwik 1.9.0.
 *
 * P14 — Validates: Requirements 3.1, 5.2
 * P15 — Validates: Requirements 3.3, 6.5
 * P16 — Validates: Requirements 6.1
 * P17 — Validates: Requirements 6.3
 * P18 — Validates: Requirements 6.4
 */
@JqwikSpringSupport
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SoutenanceServicePropertyTest {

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
            .findAndRegisterModules(); // registers JavaTimeModule for LocalDate/LocalTime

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
     * Generates a LocalDate in the range [2025-01-01, 2030-12-31].
     */
    @Provide
    Arbitrary<LocalDate> validDates() {
        long minEpoch = LocalDate.of(2025, 1, 1).toEpochDay();
        long maxEpoch = LocalDate.of(2030, 12, 31).toEpochDay();
        return Arbitraries.longs().between(minEpoch, maxEpoch)
                .map(LocalDate::ofEpochDay);
    }

    /**
     * Generates a start hour in [8, 15] so that a 1-hour slot fits within [8, 17].
     */
    @Provide
    Arbitrary<Integer> validStartHour() {
        return Arbitraries.integers().between(8, 15);
    }

    /**
     * Generates a room name (e.g., "A101", "B202").
     */
    @Provide
    Arbitrary<String> validRoomNames() {
        Arbitrary<String> letter = Arbitraries.of("A", "B", "C", "D");
        Arbitrary<Integer> number = Arbitraries.integers().between(100, 999);
        return Combinators.combine(letter, number).as((l, n) -> l + n);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Creates and persists a STUDENT user with the given departementId.
     */
    private User createStudent(Long departementId) {
        int n = emailCounter.incrementAndGet();
        User student = User.builder()
                .nom("Etudiant")
                .prenom("Test" + n)
                .email("student_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.STUDENT)
                .departementId(departementId)
                .build();
        return userRepository.save(student);
    }

    /**
     * Creates and persists a TEACHER user with the given departementId.
     */
    private User createTeacher(Long departementId) {
        int n = emailCounter.incrementAndGet();
        User teacher = User.builder()
                .nom("Enseignant")
                .prenom("Test" + n)
                .email("teacher_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.TEACHER)
                .departementId(departementId)
                .nbEtudiantsEncadres(0)
                .build();
        return userRepository.save(teacher);
    }

    /**
     * Creates and persists a CHEF_DEPT user with the given departementId.
     */
    private User createChefDept(Long departementId) {
        int n = emailCounter.incrementAndGet();
        User chef = User.builder()
                .nom("Chef")
                .prenom("Dept" + n)
                .email("chef_" + n + "@example.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.CHEF_DEPT)
                .departementId(departementId)
                .build();
        return userRepository.save(chef);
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
     * Creates and persists a DemandeEncadrement with status ACCEPTEE.
     */
    private DemandeEncadrement createAcceptedDemande(Long studentId, Long teacherId, String titreProjet) {
        DemandeEncadrement demande = DemandeEncadrement.builder()
                .etudiantId(studentId)
                .enseignantId(teacherId)
                .nomBinome1("Binome1")
                .nomBinome2(null)
                .titreProjet(titreProjet)
                .descriptionProjet("Description du projet")
                .photoUrl(null)
                .lettreMotivationUrl(null)
                .statut(StatutDemande.ACCEPTEE)
                .build();
        return demandeEncadrementRepository.save(demande);
    }

    /**
     * Creates and persists a Soutenance directly in the DB (bypassing the controller).
     */
    private Soutenance createSoutenanceDirectly(Long demandeId, LocalDate date,
                                                 LocalTime heureDebut, LocalTime heureFin,
                                                 String salle, Long rapporteurId, Long presidentJuryId) {
        Soutenance soutenance = Soutenance.builder()
                .demandeId(demandeId)
                .type(TypeSoutenance.FINALE)
                .date(date)
                .heureDebut(heureDebut)
                .heureFin(heureFin)
                .salle(salle)
                .rapporteurId(rapporteurId)
                .presidentJuryId(presidentJuryId)
                .build();
        return soutenanceRepository.save(soutenance);
    }

    /**
     * Builds the JSON body for POST /api/v1/soutenances.
     */
    private String buildCreateSoutenanceJson(Long demandeId, LocalDate date,
                                              LocalTime heureDebut, LocalTime heureFin,
                                              String salle, Long rapporteurId, Long presidentJuryId) {
        return String.format(
                "{\"type\":\"FINALE\",\"demandeId\":%d,\"date\":\"%s\",\"heureDebut\":\"%s\",\"heureFin\":\"%s\",\"salle\":\"%s\",\"rapporteurId\":%d,\"presidentJuryId\":%d}",
                demandeId,
                date.format(DateTimeFormatter.ISO_LOCAL_DATE),
                heureDebut.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                heureFin.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                salle,
                rapporteurId,
                presidentJuryId
        );
    }

    /** Simple value holder for user + token. */
    private record UserWithToken(User user, String token) {}

    /**
     * Creates a complete soutenance setup: student, encadrant, rapporteur, presidentJury,
     * accepted demande, and soutenance — all in the same department.
     * Returns the soutenance id.
     */
    private long createCompleteSoutenance(Long deptId, LocalDate date,
                                          LocalTime heureDebut, LocalTime heureFin,
                                          String salle, String titreProjet) {
        User student = createStudent(deptId);
        User encadrant = createTeacher(deptId);
        User rapporteur = createTeacher(deptId);
        User presidentJury = createTeacher(deptId);

        DemandeEncadrement demande = createAcceptedDemande(student.getId(), encadrant.getId(), titreProjet);
        Soutenance soutenance = createSoutenanceDirectly(
                demande.getId(), date, heureDebut, heureFin, salle,
                rapporteur.getId(), presidentJury.getId());
        return soutenance.getId();
    }

    // ── P14: All required fields non-null in soutenance visible to student/teacher ──

    /**
     * P14 — Any soutenance visible to a student or teacher includes all required fields
     * (date, heureDebut, heureFin, salle, nomEtudiant, titreProjet, nomRapporteur,
     * nomPresidentJury, nomEncadrant) — none null.
     *
     * <p><b>Validates: Requirements 3.1, 5.2</b>
     */
    @Property(tries = 100)
    void p14_soutenanceVisibleToStudentOrTeacher_allRequiredFieldsNonNull(
            @ForAll("validDates") LocalDate date,
            @ForAll("validStartHour") int startHour,
            @ForAll("validRoomNames") String salle) throws Exception {

        final Long deptId = 1L;
        LocalTime heureDebut = LocalTime.of(startHour, 0);
        LocalTime heureFin = LocalTime.of(startHour + 1, 0);
        String titreProjet = "Projet P14 " + emailCounter.get();

        // Create a complete soutenance setup
        User student = createStudent(deptId);
        User encadrant = createTeacher(deptId);
        User rapporteur = createTeacher(deptId);
        User presidentJury = createTeacher(deptId);

        DemandeEncadrement demande = createAcceptedDemande(student.getId(), encadrant.getId(), titreProjet);
        Soutenance soutenance = createSoutenanceDirectly(
                demande.getId(), date, heureDebut, heureFin, salle,
                rapporteur.getId(), presidentJury.getId());

        // Generate a STUDENT JWT for the student who owns the soutenance
        String studentToken = jwtUtil.generateToken(student);

        // Call GET /api/v1/soutenances/{id} with STUDENT JWT
        MvcResult result = mockMvc.perform(get("/api/v1/soutenances/" + soutenance.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        JsonNode responseNode = objectMapper.readTree(responseBody);

        // Assert all required fields are present and non-null
        assertFieldNonNull(responseNode, "dateSoutenance");
        assertFieldNonNull(responseNode, "heureDebut");
        assertFieldNonNull(responseNode, "heureFin");
        assertFieldNonNull(responseNode, "salle");
        assertFieldNonNull(responseNode, "nomEtudiant");
        assertFieldNonNull(responseNode, "titreProjet");
        assertFieldNonNull(responseNode, "nomRapporteur");
        assertFieldNonNull(responseNode, "nomPresidentJury");
        assertFieldNonNull(responseNode, "nomEncadrant");

        // Also verify with a TEACHER JWT (the encadrant)
        String teacherToken = jwtUtil.generateToken(encadrant);

        MvcResult teacherResult = mockMvc.perform(get("/api/v1/soutenances/" + soutenance.getId())
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andReturn();

        String teacherResponseBody = teacherResult.getResponse().getContentAsString();
        JsonNode teacherResponseNode = objectMapper.readTree(teacherResponseBody);

        assertFieldNonNull(teacherResponseNode, "dateSoutenance");
        assertFieldNonNull(teacherResponseNode, "heureDebut");
        assertFieldNonNull(teacherResponseNode, "heureFin");
        assertFieldNonNull(teacherResponseNode, "salle");
        assertFieldNonNull(teacherResponseNode, "nomEtudiant");
        assertFieldNonNull(teacherResponseNode, "titreProjet");
        assertFieldNonNull(teacherResponseNode, "nomRapporteur");
        assertFieldNonNull(teacherResponseNode, "nomPresidentJury");
        assertFieldNonNull(teacherResponseNode, "nomEncadrant");
    }

    /**
     * Asserts that the given field exists in the JSON node and is not null.
     */
    private void assertFieldNonNull(JsonNode node, String fieldName) {
        assertThat(node.has(fieldName))
                .as("SoutenanceResponse should have field '%s'", fieldName)
                .isTrue();
        assertThat(node.get(fieldName).isNull())
                .as("Field '%s' should not be null in SoutenanceResponse", fieldName)
                .isFalse();
    }

    // ── P15: Date filter → all results have dateSoutenance equal to filter date ──

    /**
     * P15 — Any date filter applied to the soutenance list returns only soutenances
     * with {@code dateSoutenance} equal to the filter date; no other dates are present.
     *
     * <p><b>Validates: Requirements 3.3, 6.5</b>
     */
    @Property(tries = 100)
    void p15_dateFilter_returnsOnlySoutenancesWithMatchingDate(
            @ForAll("validDates") LocalDate targetDate,
            @ForAll("validStartHour") int startHour,
            @ForAll("validRoomNames") String salle) throws Exception {

        final Long deptId = 2L;
        LocalTime heureDebut = LocalTime.of(startHour, 0);
        LocalTime heureFin = LocalTime.of(startHour + 1, 0);

        // Create a soutenance on the target date
        createCompleteSoutenance(deptId, targetDate, heureDebut, heureFin, salle + "T", "Projet cible");

        // Create a soutenance on a different date (targetDate + 1 day)
        LocalDate otherDate = targetDate.plusDays(1);
        createCompleteSoutenance(deptId, otherDate, heureDebut, heureFin, salle + "O", "Projet autre");

        // Use an ADMIN JWT (ADMIN sees all soutenances)
        String adminToken = adminToken();

        // Call GET /api/v1/soutenances?date=targetDate with ADMIN JWT
        MvcResult result = mockMvc.perform(get("/api/v1/soutenances")
                        .param("date", targetDate.format(DateTimeFormatter.ISO_LOCAL_DATE))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        JsonNode responseArray = objectMapper.readTree(responseBody);

        assertThat(responseArray.isArray())
                .as("Response should be a JSON array")
                .isTrue();

        // There should be at least one result (the one on targetDate)
        assertThat(responseArray.size())
                .as("Filtered list should contain at least the soutenance on targetDate")
                .isGreaterThan(0);

        // Every returned soutenance must have dateSoutenance equal to targetDate
        for (JsonNode soutenanceNode : responseArray) {
            assertThat(soutenanceNode.has("dateSoutenance"))
                    .as("Each soutenance should have a 'dateSoutenance' field")
                    .isTrue();

            String dateStr = soutenanceNode.get("dateSoutenance").asText();
            LocalDate returnedDate = LocalDate.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE);

            assertThat(returnedDate)
                    .as("All returned soutenances should have dateSoutenance=%s, but found %s",
                            targetDate, returnedDate)
                    .isEqualTo(targetDate);
        }
    }

    // ── P16: Chef from different department → HTTP 401 ────────────────────────

    /**
     * P16 — Any chef de département attempting to create a soutenance for a student
     * in a different department is rejected with HTTP 401 (UnauthorizedException is
     * mapped to 401 by GlobalExceptionHandler).
     *
     * <p><b>Validates: Requirements 6.1</b>
     */
    @Property(tries = 100)
    void p16_chefFromDifferentDepartment_returns401(
            @ForAll("validDates") LocalDate date,
            @ForAll("validStartHour") int startHour,
            @ForAll("validRoomNames") String salle) throws Exception {

        // Chef belongs to department 1, student belongs to department 2
        final Long chefDeptId = 1L;
        final Long studentDeptId = 2L;

        LocalTime heureDebut = LocalTime.of(startHour, 0);
        LocalTime heureFin = LocalTime.of(startHour + 1, 0);

        // Create chef in dept 1
        User chef = createChefDept(chefDeptId);
        String chefToken = jwtUtil.generateToken(chef);

        // Create student in dept 2 (different from chef's dept)
        User student = createStudent(studentDeptId);
        User encadrant = createTeacher(studentDeptId);
        User rapporteur = createTeacher(studentDeptId);
        User presidentJury = createTeacher(studentDeptId);

        DemandeEncadrement demande = createAcceptedDemande(student.getId(), encadrant.getId(), "Projet P16");

        String body = buildCreateSoutenanceJson(
                demande.getId(), date, heureDebut, heureFin, salle,
                rapporteur.getId(), presidentJury.getId());

        // Act: POST /api/v1/soutenances with chef's JWT (chef is from a different dept)
        // verifyDepartmentOwnership throws UnauthorizedException → 401
        mockMvc.perform(post("/api/v1/soutenances")
                        .header("Authorization", "Bearer " + chefToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    // ── P17: Room conflict → HTTP 409 ─────────────────────────────────────────

    /**
     * P17 — Any two soutenances sharing the same room with overlapping time slots
     * on the same date: the second creation is rejected with HTTP 409.
     *
     * <p><b>Validates: Requirements 6.3</b>
     */
    @Property(tries = 100)
    void p17_roomConflict_returns409(
            @ForAll("validDates") LocalDate date,
            @ForAll("validStartHour") int startHour,
            @ForAll("validRoomNames") String salle) throws Exception {

        final Long deptId = 3L;
        // First soutenance: 09:00 → 10:00 (using startHour)
        LocalTime firstStart = LocalTime.of(startHour, 0);
        LocalTime firstEnd = LocalTime.of(startHour + 1, 0);

        // Create first soutenance directly in DB (no conflict yet)
        User student1 = createStudent(deptId);
        User encadrant1 = createTeacher(deptId);
        User rapporteur1 = createTeacher(deptId);
        User presidentJury1 = createTeacher(deptId);
        DemandeEncadrement demande1 = createAcceptedDemande(student1.getId(), encadrant1.getId(), "Projet 1");
        createSoutenanceDirectly(demande1.getId(), date, firstStart, firstEnd, salle,
                rapporteur1.getId(), presidentJury1.getId());

        // Create chef in the same dept to attempt the second creation
        User chef = createChefDept(deptId);
        String chefToken = jwtUtil.generateToken(chef);

        // Second soutenance: overlapping time slot (startHour:30 → startHour+1:30)
        // This overlaps with [startHour:00, startHour+1:00)
        LocalTime secondStart = LocalTime.of(startHour, 30);
        LocalTime secondEnd = LocalTime.of(startHour + 1, 30);

        // Use different student/teachers for the second soutenance
        User student2 = createStudent(deptId);
        User encadrant2 = createTeacher(deptId);
        User rapporteur2 = createTeacher(deptId);
        User presidentJury2 = createTeacher(deptId);
        DemandeEncadrement demande2 = createAcceptedDemande(student2.getId(), encadrant2.getId(), "Projet 2");

        String body = buildCreateSoutenanceJson(
                demande2.getId(), date, secondStart, secondEnd, salle,
                rapporteur2.getId(), presidentJury2.getId());

        // Act: POST /api/v1/soutenances — same room, overlapping slot → 409
        mockMvc.perform(post("/api/v1/soutenances")
                        .header("Authorization", "Bearer " + chefToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    // ── P18: Teacher already assigned in overlapping slot → HTTP 409 ──────────

    /**
     * P18 — Any teacher already assigned as rapporteur or presidentJury in an overlapping
     * slot: a new assignment for that teacher is rejected with HTTP 409.
     *
     * <p><b>Validates: Requirements 6.4</b>
     */
    @Property(tries = 100)
    void p18_juryConflict_returns409(
            @ForAll("validDates") LocalDate date,
            @ForAll("validStartHour") int startHour,
            @ForAll("validRoomNames") String salle,
            @ForAll("juryRoles") JuryRole juryRole) throws Exception {

        final Long deptId = 4L;
        LocalTime firstStart = LocalTime.of(startHour, 0);
        LocalTime firstEnd = LocalTime.of(startHour + 1, 0);

        // Create the shared teacher who will be assigned in both soutenances
        User sharedTeacher = createTeacher(deptId);

        // Create first soutenance with sharedTeacher as rapporteur
        User student1 = createStudent(deptId);
        User encadrant1 = createTeacher(deptId);
        User otherTeacher1 = createTeacher(deptId);
        DemandeEncadrement demande1 = createAcceptedDemande(student1.getId(), encadrant1.getId(), "Projet 1");

        // sharedTeacher is rapporteur in the first soutenance
        createSoutenanceDirectly(demande1.getId(), date, firstStart, firstEnd,
                salle + "1", sharedTeacher.getId(), otherTeacher1.getId());

        // Create chef in the same dept to attempt the second creation
        User chef = createChefDept(deptId);
        String chefToken = jwtUtil.generateToken(chef);

        // Second soutenance: overlapping time slot in a different room
        LocalTime secondStart = LocalTime.of(startHour, 30);
        LocalTime secondEnd = LocalTime.of(startHour + 1, 30);

        User student2 = createStudent(deptId);
        User encadrant2 = createTeacher(deptId);
        User otherTeacher2 = createTeacher(deptId);
        DemandeEncadrement demande2 = createAcceptedDemande(student2.getId(), encadrant2.getId(), "Projet 2");

        // Assign sharedTeacher as rapporteur or presidentJury in the second soutenance
        Long rapporteurId;
        Long presidentJuryId;
        if (juryRole == JuryRole.RAPPORTEUR) {
            rapporteurId = sharedTeacher.getId();
            presidentJuryId = otherTeacher2.getId();
        } else {
            rapporteurId = otherTeacher2.getId();
            presidentJuryId = sharedTeacher.getId();
        }

        String body = buildCreateSoutenanceJson(
                demande2.getId(), date, secondStart, secondEnd, salle + "2",
                rapporteurId, presidentJuryId);

        // Act: POST /api/v1/soutenances — sharedTeacher already busy → 409
        mockMvc.perform(post("/api/v1/soutenances")
                        .header("Authorization", "Bearer " + chefToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    /**
     * Generates jury role assignments for P18.
     */
    @Provide
    Arbitrary<JuryRole> juryRoles() {
        return Arbitraries.of(JuryRole.values());
    }

    /** Represents the role of the conflicting teacher in the second soutenance. */
    private enum JuryRole {
        RAPPORTEUR,
        PRESIDENT_JURY
    }
}
