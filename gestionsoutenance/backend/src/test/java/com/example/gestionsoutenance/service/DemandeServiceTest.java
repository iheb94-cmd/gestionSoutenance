package com.example.gestionsoutenance.service;

import com.example.gestionsoutenance.dto.request.DemandeEncadrementRequest;
import com.example.gestionsoutenance.dto.response.DemandeResponse;
import com.example.gestionsoutenance.entity.DemandeEncadrement;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.exception.ConflictException;
import com.example.gestionsoutenance.exception.QuotaExceededException;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link DemandeService}.
 *
 * Note: "submit with missing fields → 400" is a Bean Validation concern handled by the
 * framework (MethodArgumentNotValidException), not by DemandeService directly.
 * That behaviour is tested at the controller/integration level.
 */
@ExtendWith(MockitoExtension.class)
class DemandeServiceTest {

    @Mock
    private DemandeEncadrementRepository demandeRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private DemandeService demandeService;

    // ── Helper builders ───────────────────────────────────────────────────────

    private DemandeEncadrementRequest buildRequest(Long enseignantId) {
        return new DemandeEncadrementRequest(
                enseignantId,
                "Alice Dupont",
                "Bob Martin",
                "Titre du projet",
                "Description du projet",
                "http://example.com/photo.jpg",
                "http://example.com/lettre.pdf"
        );
    }

    private User buildTeacher(Long id, int nbEncadres) {
        return User.builder()
                .id(id)
                .nom("Enseignant")
                .prenom("Test")
                .email("enseignant" + id + "@test.com")
                .role(Role.TEACHER)
                .nbEtudiantsEncadres(nbEncadres)
                .build();
    }

    private DemandeEncadrement buildDemande(Long id, Long etudiantId, Long enseignantId, StatutDemande statut) {
        return DemandeEncadrement.builder()
                .id(id)
                .etudiantId(etudiantId)
                .enseignantId(enseignantId)
                .nomBinome1("Alice Dupont")
                .nomBinome2("Bob Martin")
                .titreProjet("Titre du projet")
                .statut(statut)
                .build();
    }

    // ── submitDemande ─────────────────────────────────────────────────────────

    @Test
    void submitDemande_withExistingActiveDemande_throwsConflictException() {
        Long studentId = 1L;
        DemandeEncadrementRequest request = buildRequest(10L);

        when(demandeRepository.existsByEtudiantIdAndStatutIn(
                eq(studentId),
                eq(List.of(StatutDemande.EN_ATTENTE, StatutDemande.ACCEPTEE))))
                .thenReturn(true);

        assertThatThrownBy(() -> demandeService.submitDemande(request, studentId))
                .isInstanceOf(ConflictException.class);

        verify(demandeRepository, never()).save(any());
    }

    @Test
    void submitDemande_whenQuotaReached_throwsQuotaExceededException() {
        Long studentId = 2L;
        Long enseignantId = 10L;
        DemandeEncadrementRequest request = buildRequest(enseignantId);
        User teacher = buildTeacher(enseignantId, 5); // quota = 5 → full

        when(demandeRepository.existsByEtudiantIdAndStatutIn(
                eq(studentId),
                eq(List.of(StatutDemande.EN_ATTENTE, StatutDemande.ACCEPTEE))))
                .thenReturn(false);
        when(userRepository.findById(enseignantId)).thenReturn(Optional.of(teacher));

        assertThatThrownBy(() -> demandeService.submitDemande(request, studentId))
                .isInstanceOf(QuotaExceededException.class);

        verify(demandeRepository, never()).save(any());
    }

    @Test
    void submitDemande_valid_persistsWithStatusEnAttente() {
        Long studentId = 3L;
        Long enseignantId = 10L;
        DemandeEncadrementRequest request = buildRequest(enseignantId);
        User teacher = buildTeacher(enseignantId, 0); // quota not reached

        DemandeEncadrement saved = buildDemande(100L, studentId, enseignantId, StatutDemande.EN_ATTENTE);

        when(demandeRepository.existsByEtudiantIdAndStatutIn(
                eq(studentId),
                eq(List.of(StatutDemande.EN_ATTENTE, StatutDemande.ACCEPTEE))))
                .thenReturn(false);
        when(userRepository.findById(enseignantId)).thenReturn(Optional.of(teacher));
        when(demandeRepository.save(any(DemandeEncadrement.class))).thenReturn(saved);

        DemandeResponse response = demandeService.submitDemande(request, studentId);

        assertThat(response.statut()).isEqualTo(StatutDemande.EN_ATTENTE);
        assertThat(response.etudiantId()).isEqualTo(studentId);
        assertThat(response.enseignantId()).isEqualTo(enseignantId);
        verify(demandeRepository, times(1)).save(any(DemandeEncadrement.class));
    }

    // ── acceptDemande ─────────────────────────────────────────────────────────

    @Test
    void acceptDemande_valid_statusBecomesAccepteeAndCounterIncremented() {
        Long demandeId = 50L;
        Long teacherId = 10L;
        User teacher = buildTeacher(teacherId, 0); // quota not reached
        DemandeEncadrement demande = buildDemande(demandeId, 3L, teacherId, StatutDemande.EN_ATTENTE);

        when(demandeRepository.findById(demandeId)).thenReturn(Optional.of(demande));
        when(userRepository.findById(teacherId)).thenReturn(Optional.of(teacher));
        when(demandeRepository.save(any(DemandeEncadrement.class))).thenReturn(demande);

        DemandeResponse response = demandeService.acceptDemande(demandeId, teacherId);

        // Demande status must be ACCEPTEE
        assertThat(response.statut()).isEqualTo(StatutDemande.ACCEPTEE);

        // Teacher counter must have been incremented by 1
        ArgumentCaptor<User> teacherCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(1)).save(teacherCaptor.capture());
        assertThat(teacherCaptor.getValue().getNbEtudiantsEncadres()).isEqualTo(1);

        // Both demande and teacher must have been saved
        verify(demandeRepository, times(1)).save(any(DemandeEncadrement.class));
    }

    @Test
    void acceptDemande_whenQuotaReached_throwsQuotaExceededException() {
        Long demandeId = 51L;
        Long teacherId = 10L;
        User teacher = buildTeacher(teacherId, 5); // quota = 5 → full
        DemandeEncadrement demande = buildDemande(demandeId, 3L, teacherId, StatutDemande.EN_ATTENTE);

        when(demandeRepository.findById(demandeId)).thenReturn(Optional.of(demande));
        when(userRepository.findById(teacherId)).thenReturn(Optional.of(teacher));

        assertThatThrownBy(() -> demandeService.acceptDemande(demandeId, teacherId))
                .isInstanceOf(QuotaExceededException.class);

        verify(demandeRepository, never()).save(any());
        verify(userRepository, never()).save(any());
    }

    // ── refuserDemande ────────────────────────────────────────────────────────

    @Test
    void refuserDemande_valid_statusBecomesRefuseeAndCounterUnchanged() {
        Long demandeId = 60L;
        Long teacherId = 10L;
        DemandeEncadrement demande = buildDemande(demandeId, 3L, teacherId, StatutDemande.EN_ATTENTE);

        when(demandeRepository.findById(demandeId)).thenReturn(Optional.of(demande));
        when(demandeRepository.save(any(DemandeEncadrement.class))).thenReturn(demande);

        DemandeResponse response = demandeService.refuserDemande(demandeId, teacherId);

        // Demande status must be REFUSEE
        assertThat(response.statut()).isEqualTo(StatutDemande.REFUSEE);

        // userRepository.save must NOT be called (counter unchanged)
        verify(userRepository, never()).save(any());

        // Demande must have been saved
        verify(demandeRepository, times(1)).save(any(DemandeEncadrement.class));
    }
}
