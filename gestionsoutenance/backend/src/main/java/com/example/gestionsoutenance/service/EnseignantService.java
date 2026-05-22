package com.example.gestionsoutenance.service;

import com.example.gestionsoutenance.dto.response.DemandeResponse;
import com.example.gestionsoutenance.dto.response.EnseignantDetailResponse;
import com.example.gestionsoutenance.dto.response.UserResponse;
import com.example.gestionsoutenance.entity.DemandeEncadrement;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.exception.ResourceNotFoundException;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EnseignantService {

    private final UserRepository userRepository;
    private final DemandeEncadrementRepository demandeEncadrementRepository;

    /**
     * Returns all teachers (role TEACHER) whose encadrement count is strictly less than 5.
     *
     * @return list of available teachers as UserResponse
     */
    public List<UserResponse> listAvailableEnseignants() {
        return userRepository
                .findByRoleAndNbEtudiantsEncadresLessThan(Role.TEACHER, 5)
                .stream()
                .map(this::toUserResponse)
                .toList();
    }

    /**
     * Returns the teacher identified by {@code id} together with the list of accepted
     * encadrement demandes (status ACCEPTEE).
     *
     * @param id the teacher's user id
     * @return an EnseignantDetailResponse containing the teacher and their encadrés
     * @throws ResourceNotFoundException if no user with the given id exists or the user is not a TEACHER
     */
    public EnseignantDetailResponse getEnseignantWithEtudiants(Long id) {
        User enseignant = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Enseignant introuvable avec l'id : " + id));

        if (enseignant.getRole() != Role.TEACHER) {
            throw new ResourceNotFoundException(
                    "L'utilisateur avec l'id " + id + " n'est pas un enseignant.");
        }

        List<DemandeResponse> etudiantsEncadres = demandeEncadrementRepository
                .findByEnseignantIdAndStatut(id, StatutDemande.ACCEPTEE)
                .stream()
                .map(this::toDemandeResponse)
                .toList();

        return new EnseignantDetailResponse(toUserResponse(enseignant), etudiantsEncadres);
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private UserResponse toUserResponse(User user) {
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

    private DemandeResponse toDemandeResponse(DemandeEncadrement demande) {
        return new DemandeResponse(
                demande.getId(),
                demande.getEtudiantId(),
                demande.getEnseignantId(),
                demande.getNomBinome1(),
                demande.getNomBinome2(),
                demande.getTitreProjet(),
                demande.getStatut(),
                demande.getCreatedAt()
        );
    }
}
