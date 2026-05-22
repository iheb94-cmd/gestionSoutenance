package com.example.gestionsoutenance.service;

import com.example.gestionsoutenance.dto.request.CreateSoutenanceRequest;
import com.example.gestionsoutenance.dto.request.UpdateSoutenanceRequest;
import com.example.gestionsoutenance.dto.response.SoutenanceResponse;
import com.example.gestionsoutenance.entity.DemandeEncadrement;
import com.example.gestionsoutenance.entity.Soutenance;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.enums.TypeSoutenance;
import com.example.gestionsoutenance.exception.ConflictException;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.SoutenanceRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link SoutenanceService}.
 */
@ExtendWith(MockitoExtension.class)
class SoutenanceServiceTest {

    // ── Test constants ────────────────────────────────────────────────────────

    private static final LocalDate DATE        = LocalDate.of(2025, 6, 15);
    private static final LocalTime HEURE_DEBUT = LocalTime.of(9, 0);
    private static final LocalTime HEURE_FIN   = LocalTime.of(11, 0);
    private static final String    SALLE       = "Salle A";

    private static final Long DEMANDE_ID       = 10L;
    private static final Long ETUDIANT_ID      = 1L;
    private static final Long CHEF_ID          = 2L;
    private static final Long RAPPORTEUR_ID    = 3L;
    private static final Long PRESIDENT_ID     = 4L;
    private static final Long DEPT_ID          = 10L;

    // ── Mocks ─────────────────────────────────────────────────────────────────

    @Mock
    private SoutenanceRepository soutenanceRepository;

    @Mock
    private DemandeEncadrementRepository demandeRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private SoutenanceService soutenanceService;

    // ── Helper builders ───────────────────────────────────────────────────────

    private DemandeEncadrement buildDemande(Long id, Long etudiantId, Long enseignantId) {
        return DemandeEncadrement.builder()
                .id(id)
                .etudiantId(etudiantId)
                .enseignantId(enseignantId)
                .titreProjet("Projet Test")
                .statut(StatutDemande.ACCEPTEE)
                .build();
    }

    private User buildUser(Long id, Long departementId) {
        return User.builder()
                .id(id)
                .nom("Nom")
                .prenom("Prenom")
                .departementId(departementId)
                .build();
    }

    private Soutenance buildSoutenance(Long id, Long demandeId) {
        return Soutenance.builder()
                .id(id)
                .demandeId(demandeId)
                .type(TypeSoutenance.FINALE)
                .date(DATE)
                .heureDebut(HEURE_DEBUT)
                .heureFin(HEURE_FIN)
                .salle(SALLE)
                .rapporteurId(RAPPORTEUR_ID)
                .presidentJuryId(PRESIDENT_ID)
                .build();
    }

    private CreateSoutenanceRequest buildCreateRequest() {
        return new CreateSoutenanceRequest(
                TypeSoutenance.FINALE,
                DEMANDE_ID,
                DATE,
                HEURE_DEBUT,
                HEURE_FIN,
                SALLE,
                RAPPORTEUR_ID,
                PRESIDENT_ID
        );
    }

    /** Stubs the department ownership check so it passes (same dept for student and chef). */
    private void stubDepartmentCheck() {
        when(userRepository.findById(ETUDIANT_ID)).thenReturn(Optional.of(buildUser(ETUDIANT_ID, DEPT_ID)));
        when(userRepository.findById(CHEF_ID)).thenReturn(Optional.of(buildUser(CHEF_ID, DEPT_ID)));
    }

    // ── createSoutenance ──────────────────────────────────────────────────────

    @Test
    void createSoutenance_roomConflict_throwsConflictException() {
        CreateSoutenanceRequest request = buildCreateRequest();

        when(demandeRepository.findById(DEMANDE_ID))
                .thenReturn(Optional.of(buildDemande(DEMANDE_ID, ETUDIANT_ID, 5L)));
        stubDepartmentCheck();

        // Room conflict → non-empty list
        when(soutenanceRepository.findConflictingByRoomAndSlot(
                eq(SALLE), eq(DATE), eq(HEURE_DEBUT), eq(HEURE_FIN), isNull()))
                .thenReturn(List.of(buildSoutenance(99L, DEMANDE_ID)));

        assertThatThrownBy(() -> soutenanceService.createSoutenance(request, CHEF_ID))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("salle");
    }

    @Test
    void createSoutenance_juryConflictRapporteur_throwsConflictException() {
        CreateSoutenanceRequest request = buildCreateRequest();

        when(demandeRepository.findById(DEMANDE_ID))
                .thenReturn(Optional.of(buildDemande(DEMANDE_ID, ETUDIANT_ID, 5L)));
        stubDepartmentCheck();

        // No room conflict
        when(soutenanceRepository.findConflictingByRoomAndSlot(
                eq(SALLE), eq(DATE), eq(HEURE_DEBUT), eq(HEURE_FIN), isNull()))
                .thenReturn(List.of());

        // Rapporteur conflict → non-empty list
        when(soutenanceRepository.findConflictingByJuryMemberAndSlot(
                eq(RAPPORTEUR_ID), eq(DATE), eq(HEURE_DEBUT), eq(HEURE_FIN), isNull()))
                .thenReturn(List.of(buildSoutenance(99L, DEMANDE_ID)));

        assertThatThrownBy(() -> soutenanceService.createSoutenance(request, CHEF_ID))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("rapporteur");
    }

    @Test
    void createSoutenance_juryConflictPresidentJury_throwsConflictException() {
        CreateSoutenanceRequest request = buildCreateRequest();

        when(demandeRepository.findById(DEMANDE_ID))
                .thenReturn(Optional.of(buildDemande(DEMANDE_ID, ETUDIANT_ID, 5L)));
        stubDepartmentCheck();

        // No room conflict
        when(soutenanceRepository.findConflictingByRoomAndSlot(
                eq(SALLE), eq(DATE), eq(HEURE_DEBUT), eq(HEURE_FIN), isNull()))
                .thenReturn(List.of());

        // No rapporteur conflict
        when(soutenanceRepository.findConflictingByJuryMemberAndSlot(
                eq(RAPPORTEUR_ID), eq(DATE), eq(HEURE_DEBUT), eq(HEURE_FIN), isNull()))
                .thenReturn(List.of());

        // PresidentJury conflict → non-empty list
        when(soutenanceRepository.findConflictingByJuryMemberAndSlot(
                eq(PRESIDENT_ID), eq(DATE), eq(HEURE_DEBUT), eq(HEURE_FIN), isNull()))
                .thenReturn(List.of(buildSoutenance(99L, DEMANDE_ID)));

        assertThatThrownBy(() -> soutenanceService.createSoutenance(request, CHEF_ID))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("président");
    }

    @Test
    void createSoutenance_valid_persistsAndReturnsResponse() {
        CreateSoutenanceRequest request = buildCreateRequest();
        DemandeEncadrement demande = buildDemande(DEMANDE_ID, ETUDIANT_ID, 5L);
        Soutenance saved = buildSoutenance(1L, DEMANDE_ID);

        when(demandeRepository.findById(DEMANDE_ID)).thenReturn(Optional.of(demande));
        stubDepartmentCheck();

        // All conflict checks return empty
        when(soutenanceRepository.findConflictingByRoomAndSlot(
                eq(SALLE), eq(DATE), eq(HEURE_DEBUT), eq(HEURE_FIN), isNull()))
                .thenReturn(List.of());
        when(soutenanceRepository.findConflictingByJuryMemberAndSlot(
                eq(RAPPORTEUR_ID), eq(DATE), eq(HEURE_DEBUT), eq(HEURE_FIN), isNull()))
                .thenReturn(List.of());
        when(soutenanceRepository.findConflictingByJuryMemberAndSlot(
                eq(PRESIDENT_ID), eq(DATE), eq(HEURE_DEBUT), eq(HEURE_FIN), isNull()))
                .thenReturn(List.of());

        when(soutenanceRepository.save(any(Soutenance.class))).thenReturn(saved);

        // Name resolution stubs (toResponse calls resolveFullName for each user id)
        when(userRepository.findById(ETUDIANT_ID)).thenReturn(Optional.of(buildUser(ETUDIANT_ID, DEPT_ID)));
        when(userRepository.findById(CHEF_ID)).thenReturn(Optional.of(buildUser(CHEF_ID, DEPT_ID)));
        when(userRepository.findById(5L)).thenReturn(Optional.of(buildUser(5L, DEPT_ID)));
        when(userRepository.findById(RAPPORTEUR_ID)).thenReturn(Optional.of(buildUser(RAPPORTEUR_ID, DEPT_ID)));
        when(userRepository.findById(PRESIDENT_ID)).thenReturn(Optional.of(buildUser(PRESIDENT_ID, DEPT_ID)));

        SoutenanceResponse response = soutenanceService.createSoutenance(request, CHEF_ID);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.type()).isEqualTo(TypeSoutenance.FINALE);
    }

    // ── updateSoutenance ──────────────────────────────────────────────────────

    @Test
    void updateSoutenance_roomConflict_throwsConflictException() {
        Long soutenanceId = 1L;
        Soutenance existing = buildSoutenance(soutenanceId, DEMANDE_ID);
        DemandeEncadrement demande = buildDemande(DEMANDE_ID, ETUDIANT_ID, 5L);

        UpdateSoutenanceRequest request = new UpdateSoutenanceRequest(
                null, null, null, null, null, null, null, null
        );

        when(soutenanceRepository.findById(soutenanceId)).thenReturn(Optional.of(existing));
        when(demandeRepository.findById(DEMANDE_ID)).thenReturn(Optional.of(demande));
        stubDepartmentCheck();

        // Room conflict with excludeId = soutenanceId
        when(soutenanceRepository.findConflictingByRoomAndSlot(
                eq(SALLE), eq(DATE), eq(HEURE_DEBUT), eq(HEURE_FIN), eq(soutenanceId)))
                .thenReturn(List.of(buildSoutenance(99L, DEMANDE_ID)));

        assertThatThrownBy(() -> soutenanceService.updateSoutenance(soutenanceId, request, CHEF_ID))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("salle");
    }

    // ── getSoutenancesForStudent ───────────────────────────────────────────────

    @Test
    void getSoutenancesForStudent_noPlannedSoutenance_returnsEmptyList() {
        Long studentId = 42L;

        when(demandeRepository.findFirstByEtudiantIdAndStatut(studentId, StatutDemande.ACCEPTEE))
                .thenReturn(Optional.empty());

        List<SoutenanceResponse> result = soutenanceService.getSoutenancesForStudent(studentId);

        assertThat(result).isEmpty();
    }

    // ── listSoutenances (date filter) ─────────────────────────────────────────

    @Test
    void listSoutenances_dateFilter_returnsOnlyMatchingDate() {
        Long adminId = 99L;
        Soutenance soutenance = buildSoutenance(1L, DEMANDE_ID);
        DemandeEncadrement demande = buildDemande(DEMANDE_ID, ETUDIANT_ID, 5L);

        when(soutenanceRepository.findByDate(DATE)).thenReturn(List.of(soutenance));
        when(demandeRepository.findAllById(List.of(DEMANDE_ID))).thenReturn(List.of(demande));

        // Name resolution stubs
        when(userRepository.findById(ETUDIANT_ID)).thenReturn(Optional.of(buildUser(ETUDIANT_ID, DEPT_ID)));
        when(userRepository.findById(5L)).thenReturn(Optional.of(buildUser(5L, DEPT_ID)));
        when(userRepository.findById(RAPPORTEUR_ID)).thenReturn(Optional.of(buildUser(RAPPORTEUR_ID, DEPT_ID)));
        when(userRepository.findById(PRESIDENT_ID)).thenReturn(Optional.of(buildUser(PRESIDENT_ID, DEPT_ID)));

        List<SoutenanceResponse> result = soutenanceService.listSoutenances(DATE, Role.ADMIN, adminId);

        assertThat(result).isNotEmpty();
        assertThat(result).allMatch(r -> DATE.equals(r.dateSoutenance()));
    }
}
