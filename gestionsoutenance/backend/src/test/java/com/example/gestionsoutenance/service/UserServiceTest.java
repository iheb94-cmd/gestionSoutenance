package com.example.gestionsoutenance.service;

import com.example.gestionsoutenance.dto.request.CreateTeacherRequest;
import com.example.gestionsoutenance.dto.request.UpdateUserRequest;
import com.example.gestionsoutenance.dto.response.UserResponse;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.exception.ConflictException;
import com.example.gestionsoutenance.exception.ResourceNotFoundException;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.SoutenanceRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private DemandeEncadrementRepository demandeEncadrementRepository;

    @Mock
    private SoutenanceRepository soutenanceRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    // ── createEnseignant ──────────────────────────────────────────────────────

    @Test
    void createEnseignant_duplicateEmail_throwsConflictException() {
        CreateTeacherRequest request = new CreateTeacherRequest(
                "Dupont", "Marie", "marie@test.com", "password123", 1L);

        when(userRepository.existsByEmail("marie@test.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.createEnseignant(request, Role.CHEF_DEPT, 1L))
                .isInstanceOf(ConflictException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    void createEnseignant_success_returnsUserResponse() {
        CreateTeacherRequest request = new CreateTeacherRequest(
                "Dupont", "Marie", "marie@test.com", "password123", 1L);

        User savedUser = User.builder()
                .id(10L)
                .nom("Dupont")
                .prenom("Marie")
                .email("marie@test.com")
                .passwordHash("hashed")
                .role(Role.TEACHER)
                .departementId(1L)
                .build();

        when(userRepository.existsByEmail("marie@test.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        UserResponse response = userService.createEnseignant(request, Role.CHEF_DEPT, 1L);

        assertThat(response.role()).isEqualTo(Role.TEACHER);
        assertThat(response.email()).isEqualTo("marie@test.com");
        assertThat(response.id()).isEqualTo(10L);
    }

    // ── deleteUser ────────────────────────────────────────────────────────────

    @Test
    void deleteUser_teacherWithActiveEncadrements_throwsConflictException() {
        User teacher = User.builder()
                .id(1L)
                .nom("Test")
                .prenom("User")
                .email("test@test.com")
                .role(Role.TEACHER)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(demandeEncadrementRepository.existsByEnseignantIdAndStatutIn(
                eq(1L), eq(List.of(StatutDemande.EN_ATTENTE, StatutDemande.ACCEPTEE))))
                .thenReturn(true);

        assertThatThrownBy(() -> userService.deleteUser(1L))
                .isInstanceOf(ConflictException.class);

        verify(userRepository, never()).delete(any());
    }

    @Test
    void deleteUser_teacherWithPlannedSoutenance_throwsConflictException() {
        User teacher = User.builder()
                .id(1L)
                .nom("Test")
                .prenom("User")
                .email("test@test.com")
                .role(Role.TEACHER)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(demandeEncadrementRepository.existsByEnseignantIdAndStatutIn(
                eq(1L), eq(List.of(StatutDemande.EN_ATTENTE, StatutDemande.ACCEPTEE))))
                .thenReturn(false);
        when(soutenanceRepository.existsByRapporteurIdOrPresidentJuryId(1L, 1L))
                .thenReturn(true);

        assertThatThrownBy(() -> userService.deleteUser(1L))
                .isInstanceOf(ConflictException.class);

        verify(userRepository, never()).delete(any());
    }

    @Test
    void deleteUser_teacherWithNoConstraints_success() {
        User teacher = User.builder()
                .id(1L)
                .nom("Test")
                .prenom("User")
                .email("test@test.com")
                .role(Role.TEACHER)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(demandeEncadrementRepository.existsByEnseignantIdAndStatutIn(
                eq(1L), eq(List.of(StatutDemande.EN_ATTENTE, StatutDemande.ACCEPTEE))))
                .thenReturn(false);
        when(soutenanceRepository.existsByRapporteurIdOrPresidentJuryId(1L, 1L))
                .thenReturn(false);

        userService.deleteUser(1L);

        verify(userRepository, times(1)).delete(teacher);
    }

    @Test
    void deleteUser_chefDeptWithPlannedSoutenances_throwsConflictException() {
        User chefDept = User.builder()
                .id(2L)
                .nom("Chef")
                .prenom("Dept")
                .email("chef@test.com")
                .role(Role.CHEF_DEPT)
                .build();

        when(userRepository.findById(2L)).thenReturn(Optional.of(chefDept));
        when(demandeEncadrementRepository.existsByEnseignantIdAndStatutIn(
                eq(2L), eq(List.of(StatutDemande.EN_ATTENTE, StatutDemande.ACCEPTEE))))
                .thenReturn(false);
        when(soutenanceRepository.existsByRapporteurIdOrPresidentJuryId(2L, 2L))
                .thenReturn(true);

        assertThatThrownBy(() -> userService.deleteUser(2L))
                .isInstanceOf(ConflictException.class);

        verify(userRepository, never()).delete(any());
    }

    // ── updateUser ────────────────────────────────────────────────────────────

    @Test
    void updateUser_notFound_throwsResourceNotFoundException() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        UpdateUserRequest request = new UpdateUserRequest("Nouveau", "Nom", null);

        assertThatThrownBy(() -> userService.updateUser(99L, request))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(userRepository, never()).save(any());
    }
}
