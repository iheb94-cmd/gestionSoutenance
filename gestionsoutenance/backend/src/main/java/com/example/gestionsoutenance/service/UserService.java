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
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final DemandeEncadrementRepository demandeEncadrementRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Creates a new teacher (TEACHER role).
     * If request.departementId() is null, the caller's department is used.
     *
     * @param request      the teacher creation data
     * @param callerRole   the role of the caller (used for context)
     * @param callerDeptId the department id of the caller (fallback when request.departementId() is null)
     * @return the created user as a UserResponse
     * @throws ConflictException if the email is already in use
     */
    public UserResponse createEnseignant(CreateTeacherRequest request, Role callerRole, Long callerDeptId) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("Email déjà utilisé : " + request.email());
        }

        Long departementId = (request.departementId() != null) ? request.departementId() : callerDeptId;

        User user = User.builder()
                .nom(request.nom())
                .prenom(request.prenom())
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(Role.TEACHER)
                .departementId(departementId)
                .build();

        User saved = userRepository.save(user);
        return toResponse(saved);
    }

    /**
     * Creates a new chef de département (CHEF_DEPT role).
     *
     * @param request the teacher/chef creation data
     * @return the created user as a UserResponse
     * @throws ConflictException if the email is already in use
     */
    public UserResponse createChefDepartement(CreateTeacherRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("Email déjà utilisé : " + request.email());
        }

        User user = User.builder()
                .nom(request.nom())
                .prenom(request.prenom())
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(Role.CHEF_DEPT)
                .departementId(request.departementId())
                .build();

        User saved = userRepository.save(user);
        return toResponse(saved);
    }

    /**
     * Returns all users in the system.
     *
     * @return list of all users as UserResponse
     */
    public List<UserResponse> listAllUsers() {
        return userRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Returns a single user by id.
     *
     * @param id the id of the user to retrieve
     * @return the user as a UserResponse
     * @throws ResourceNotFoundException if no user with the given id exists
     */
    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable avec l'id : " + id));
        return toResponse(user);
    }

    /**
     * Updates an existing user's non-null fields (nom, prenom, email).
     *
     * @param id      the id of the user to update
     * @param request the update data (null fields are ignored)
     * @return the updated user as a UserResponse
     * @throws ResourceNotFoundException if no user with the given id exists
     */
    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable avec l'id : " + id));

        if (request.nom() != null) {
            user.setNom(request.nom());
        }
        if (request.prenom() != null) {
            user.setPrenom(request.prenom());
        }
        if (request.email() != null) {
            user.setEmail(request.email());
        }

        User saved = userRepository.save(user);
        return toResponse(saved);
    }

    /**
     * Deletes a user by id.
     * Deletion is blocked if the user has active encadrements (EN_ATTENTE or ACCEPTEE)
     * or is assigned to any planned soutenance as rapporteur or presidentJury.
     *
     * @param id the id of the user to delete
     * @throws ResourceNotFoundException if no user with the given id exists
     * @throws ConflictException         if the user has active encadrements or planned soutenances
     */
    public void deleteUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable avec l'id : " + id));

        // Check for active encadrements (EN_ATTENTE or ACCEPTEE) where this user is the enseignant
        boolean hasActiveEncadrements = demandeEncadrementRepository
                .existsByEnseignantIdAndStatutIn(id, List.of(StatutDemande.EN_ATTENTE, StatutDemande.ACCEPTEE));
        if (hasActiveEncadrements) {
            throw new ConflictException(
                    "Impossible de supprimer l'utilisateur : il encadre des étudiants actifs.");
        }

        // Check for planned soutenances where this user is rapporteur or presidentJury
        boolean hasPlannedSoutenances = soutenanceRepository
                .existsByRapporteurIdOrPresidentJuryId(id, id);
        if (hasPlannedSoutenances) {
            throw new ConflictException(
                    "Impossible de supprimer l'utilisateur : il participe à des soutenances planifiées.");
        }

        userRepository.delete(user);
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getNom(),
                user.getPrenom(),
                user.getEmail(),
                user.getRole(),
                user.getDepartementId(),
                user.getNbEtudiantsEncadres()
        );
    }
}
