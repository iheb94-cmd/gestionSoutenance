package com.example.gestionsoutenance.service;

import com.example.gestionsoutenance.dto.response.StatsDepartementResponse;
import com.example.gestionsoutenance.entity.Departement;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.DepartementRepository;
import com.example.gestionsoutenance.repository.SoutenanceRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link StatistiquesService}.
 *
 * <p>Uses Mockito to isolate the service from its repository dependencies,
 * verifying the computation logic for tauxAcceptation, nbSoutenancesPlanifiees,
 * and multi-department aggregation.
 */
@ExtendWith(MockitoExtension.class)
class StatistiquesServiceTest {

    @Mock
    private DepartementRepository departementRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private DemandeEncadrementRepository demandeRepository;

    @Mock
    private SoutenanceRepository soutenanceRepository;

    @InjectMocks
    private StatistiquesService statistiquesService;

    // ── Helper ────────────────────────────────────────────────────────────────

    private Departement buildDept(Long id, String nom) {
        return Departement.builder().id(id).nom(nom).build();
    }

    /**
     * Stubs all repository calls needed by computeStats() for a given department,
     * using the supplied teacher IDs, student IDs, and soutenance count.
     */
    private void stubDeptCounts(Long deptId,
                                long nbStudents,
                                long nbTeachers,
                                List<Long> teacherIds,
                                List<Long> studentIds) {
        when(userRepository.countByDepartementIdAndRole(deptId, Role.STUDENT)).thenReturn(nbStudents);
        when(userRepository.countByDepartementIdAndRole(deptId, Role.TEACHER)).thenReturn(nbTeachers);
        when(userRepository.findIdsByDepartementIdAndRole(deptId, Role.TEACHER)).thenReturn(teacherIds);
        when(userRepository.findIdsByDepartementIdAndRole(deptId, Role.STUDENT)).thenReturn(studentIds);
    }

    // ── Test 1: zero demandes → tauxAcceptation == 0.0 ───────────────────────

    @Test
    void getStatsDepartement_zeroDemandes_tauxAcceptationIsZero() {
        // Arrange
        Long deptId = 1L;
        Departement dept = buildDept(deptId, "Dept A");
        List<Long> teacherIds = List.of(10L, 11L, 12L);
        List<Long> studentIds = List.of(1L, 2L, 3L, 4L, 5L);

        when(departementRepository.findById(deptId)).thenReturn(Optional.of(dept));
        stubDeptCounts(deptId, 5L, 3L, teacherIds, studentIds);

        // No demandes at all
        when(demandeRepository.countByEnseignantIdIn(teacherIds)).thenReturn(0L);
        // No accepted demandes for students either
        when(demandeRepository.findIdsByEtudiantIdInAndStatut(studentIds, StatutDemande.ACCEPTEE))
                .thenReturn(Collections.emptyList());

        // Act
        StatsDepartementResponse result = statistiquesService.getStatsDepartement(deptId);

        // Assert
        assertThat(result.tauxAcceptation()).isEqualTo(0.0);
        assertThat(result.departementId()).isEqualTo(deptId);
        assertThat(result.nomDepartement()).isEqualTo("Dept A");
        assertThat(result.nbEtudiants()).isEqualTo(5L);
        assertThat(result.nbEnseignantsActifs()).isEqualTo(3L);
    }

    // ── Test 2: mixed demandes → correct ratio ────────────────────────────────

    @Test
    void getStatsDepartement_mixedDemandes_correctRatio() {
        // Arrange
        Long deptId = 1L;
        Departement dept = buildDept(deptId, "Dept A");
        List<Long> teacherIds = List.of(10L, 11L, 12L);
        List<Long> studentIds = List.of(1L, 2L, 3L, 4L, 5L);

        when(departementRepository.findById(deptId)).thenReturn(Optional.of(dept));
        stubDeptCounts(deptId, 5L, 3L, teacherIds, studentIds);

        // 10 total demandes, 4 accepted → taux = 0.4
        when(demandeRepository.countByEnseignantIdIn(teacherIds)).thenReturn(10L);
        when(demandeRepository.countByEnseignantIdInAndStatut(teacherIds, StatutDemande.ACCEPTEE))
                .thenReturn(4L);
        when(demandeRepository.findIdsByEtudiantIdInAndStatut(studentIds, StatutDemande.ACCEPTEE))
                .thenReturn(Collections.emptyList());

        // Act
        StatsDepartementResponse result = statistiquesService.getStatsDepartement(deptId);

        // Assert
        assertThat(result.tauxAcceptation()).isEqualTo(0.4);
    }

    // ── Test 3: aggregation covers all departments ────────────────────────────

    @Test
    void getStatsAllDepartements_aggregatesAllDepartments() {
        // Arrange
        Departement dept1 = buildDept(1L, "Dept A");
        Departement dept2 = buildDept(2L, "Dept B");

        when(departementRepository.findAll()).thenReturn(List.of(dept1, dept2));

        // Dept 1 — no teachers, no students
        when(userRepository.countByDepartementIdAndRole(1L, Role.STUDENT)).thenReturn(0L);
        when(userRepository.countByDepartementIdAndRole(1L, Role.TEACHER)).thenReturn(0L);
        when(userRepository.findIdsByDepartementIdAndRole(1L, Role.TEACHER))
                .thenReturn(Collections.emptyList());
        when(userRepository.findIdsByDepartementIdAndRole(1L, Role.STUDENT))
                .thenReturn(Collections.emptyList());

        // Dept 2 — 2 teachers, 3 students, 5 demandes, 2 accepted
        List<Long> teacherIds2 = List.of(20L, 21L);
        List<Long> studentIds2 = List.of(30L, 31L, 32L);
        when(userRepository.countByDepartementIdAndRole(2L, Role.STUDENT)).thenReturn(3L);
        when(userRepository.countByDepartementIdAndRole(2L, Role.TEACHER)).thenReturn(2L);
        when(userRepository.findIdsByDepartementIdAndRole(2L, Role.TEACHER)).thenReturn(teacherIds2);
        when(userRepository.findIdsByDepartementIdAndRole(2L, Role.STUDENT)).thenReturn(studentIds2);
        when(demandeRepository.countByEnseignantIdIn(teacherIds2)).thenReturn(5L);
        when(demandeRepository.countByEnseignantIdInAndStatut(teacherIds2, StatutDemande.ACCEPTEE))
                .thenReturn(2L);
        when(demandeRepository.findIdsByEtudiantIdInAndStatut(studentIds2, StatutDemande.ACCEPTEE))
                .thenReturn(Collections.emptyList());

        // Act
        List<StatsDepartementResponse> results = statistiquesService.getStatsAllDepartements();

        // Assert
        assertThat(results).hasSize(2);
        assertThat(results).extracting(StatsDepartementResponse::departementId)
                .containsExactlyInAnyOrder(1L, 2L);
    }

    // ── Test 4: no teachers → tauxAcceptation == 0.0 ─────────────────────────

    @Test
    void getStatsDepartement_noTeachers_tauxAcceptationIsZero() {
        // Arrange
        Long deptId = 3L;
        Departement dept = buildDept(deptId, "Dept C");
        List<Long> studentIds = List.of(50L, 51L);

        when(departementRepository.findById(deptId)).thenReturn(Optional.of(dept));
        when(userRepository.countByDepartementIdAndRole(deptId, Role.STUDENT)).thenReturn(2L);
        when(userRepository.countByDepartementIdAndRole(deptId, Role.TEACHER)).thenReturn(0L);
        // No teachers → empty list → service short-circuits to 0.0 without calling demandeRepository
        when(userRepository.findIdsByDepartementIdAndRole(deptId, Role.TEACHER))
                .thenReturn(Collections.emptyList());
        when(userRepository.findIdsByDepartementIdAndRole(deptId, Role.STUDENT))
                .thenReturn(studentIds);
        when(demandeRepository.findIdsByEtudiantIdInAndStatut(studentIds, StatutDemande.ACCEPTEE))
                .thenReturn(Collections.emptyList());

        // Act
        StatsDepartementResponse result = statistiquesService.getStatsDepartement(deptId);

        // Assert
        assertThat(result.tauxAcceptation()).isEqualTo(0.0);
    }

    // ── Test 5: with soutenances → correct count ──────────────────────────────

    @Test
    void getStatsDepartement_withSoutenances_correctCount() {
        // Arrange
        Long deptId = 4L;
        Departement dept = buildDept(deptId, "Dept D");
        List<Long> teacherIds = List.of(60L, 61L);
        List<Long> studentIds = List.of(70L, 71L, 72L);
        List<Long> acceptedDemandeIds = List.of(100L, 101L);

        when(departementRepository.findById(deptId)).thenReturn(Optional.of(dept));
        stubDeptCounts(deptId, 3L, 2L, teacherIds, studentIds);

        when(demandeRepository.countByEnseignantIdIn(teacherIds)).thenReturn(5L);
        when(demandeRepository.countByEnseignantIdInAndStatut(teacherIds, StatutDemande.ACCEPTEE))
                .thenReturn(2L);
        // 2 accepted demandes → 2 soutenances planned
        when(demandeRepository.findIdsByEtudiantIdInAndStatut(studentIds, StatutDemande.ACCEPTEE))
                .thenReturn(acceptedDemandeIds);
        when(soutenanceRepository.countByDemandeIdIn(acceptedDemandeIds)).thenReturn(2L);

        // Act
        StatsDepartementResponse result = statistiquesService.getStatsDepartement(deptId);

        // Assert
        assertThat(result.nbSoutenancesPlanifiees()).isEqualTo(2L);
    }
}
