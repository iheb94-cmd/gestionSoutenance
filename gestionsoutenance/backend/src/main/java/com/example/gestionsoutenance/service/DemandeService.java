package com.example.gestionsoutenance.service;

import com.example.gestionsoutenance.dto.request.DemandeEncadrementRequest;
import com.example.gestionsoutenance.dto.response.DemandeResponse;
import com.example.gestionsoutenance.entity.DemandeEncadrement;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.exception.ConflictException;
import com.example.gestionsoutenance.exception.QuotaExceededException;
import com.example.gestionsoutenance.exception.ResourceNotFoundException;
import com.example.gestionsoutenance.exception.UnauthorizedException;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DemandeService {

    private static final int QUOTA_MAX = 5;

    private final DemandeEncadrementRepository demandeRepository;
    private final UserRepository userRepository;

    /**
     * Submit a new encadrement request from a student.
     * Rejects with 409 if the student already has an active demande (EN_ATTENTE or ACCEPTEE).
     * Rejects with 409 if the targeted teacher has reached the quota of 5 students.
     */
    @Transactional
    public DemandeResponse submitDemande(DemandeEncadrementRequest request, Long studentId) {
        // Check no active demande for this student
        boolean hasActiveDemande = demandeRepository.existsByEtudiantIdAndStatutIn(
                studentId,
                List.of(StatutDemande.EN_ATTENTE, StatutDemande.ACCEPTEE)
        );
        if (hasActiveDemande) {
            throw new ConflictException(
                    "Une demande en attente ou acceptée existe déjà pour cet étudiant.");
        }

        // Check teacher quota
        User teacher = userRepository.findById(request.enseignantId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Enseignant introuvable avec l'id : " + request.enseignantId()));

        if (teacher.getNbEtudiantsEncadres() >= QUOTA_MAX) {
            throw new QuotaExceededException(
                    "L'enseignant a atteint son quota maximum de " + QUOTA_MAX + " étudiants encadrés.");
        }

        // Persist the demande
        DemandeEncadrement demande = DemandeEncadrement.builder()
                .etudiantId(studentId)
                .enseignantId(request.enseignantId())
                .nomBinome1(request.nomBinome1())
                .nomBinome2(request.nomBinome2())
                .titreProjet(request.titreProjet())
                .descriptionProjet(request.descriptionProjet())
                .photoUrl(request.photoUrl())
                .lettreMotivationUrl(request.lettreMotivationUrl())
                .statut(StatutDemande.EN_ATTENTE)
                .createdAt(LocalDateTime.now())
                .build();

        DemandeEncadrement saved = demandeRepository.save(demande);
        return toResponse(saved);
    }

    /**
     * Accept a pending demande. Only the targeted teacher may accept it.
     * Increments the teacher's nbEtudiantsEncadres by 1.
     */
    @Transactional
    public DemandeResponse acceptDemande(Long demandeId, Long teacherId) {
        DemandeEncadrement demande = demandeRepository.findById(demandeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Demande introuvable avec l'id : " + demandeId));

        if (!demande.getEnseignantId().equals(teacherId)) {
            throw new UnauthorizedException(
                    "Vous n'êtes pas autorisé à traiter cette demande.");
        }

        if (demande.getStatut() != StatutDemande.EN_ATTENTE) {
            throw new ConflictException(
                    "Seules les demandes en attente peuvent être acceptées. Statut actuel : "
                            + demande.getStatut());
        }

        // Check teacher quota before accepting
        User teacher = userRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Enseignant introuvable avec l'id : " + teacherId));

        if (teacher.getNbEtudiantsEncadres() >= QUOTA_MAX) {
            throw new QuotaExceededException(
                    "L'enseignant a atteint son quota maximum de " + QUOTA_MAX + " étudiants encadrés.");
        }

        // Update demande status
        demande.setStatut(StatutDemande.ACCEPTEE);
        demandeRepository.save(demande);

        // Increment teacher counter
        teacher.setNbEtudiantsEncadres(teacher.getNbEtudiantsEncadres() + 1);
        userRepository.save(teacher);

        return toResponse(demande);
    }

    /**
     * Refuse a pending demande. Only the targeted teacher may refuse it.
     * The teacher's encadrement counter is NOT modified.
     */
    @Transactional
    public DemandeResponse refuserDemande(Long demandeId, Long teacherId) {
        DemandeEncadrement demande = demandeRepository.findById(demandeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Demande introuvable avec l'id : " + demandeId));

        if (!demande.getEnseignantId().equals(teacherId)) {
            throw new UnauthorizedException(
                    "Vous n'êtes pas autorisé à traiter cette demande.");
        }

        if (demande.getStatut() != StatutDemande.EN_ATTENTE) {
            throw new ConflictException(
                    "Seules les demandes en attente peuvent être refusées. Statut actuel : "
                            + demande.getStatut());
        }

        demande.setStatut(StatutDemande.REFUSEE);
        demandeRepository.save(demande);

        return toResponse(demande);
    }

    /**
     * Return a single demande by its id, or throw 404 if not found.
     */
    @Transactional(readOnly = true)
    public DemandeResponse getDemandeById(Long id) {
        DemandeEncadrement demande = demandeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Demande introuvable avec l'id : " + id));
        return toResponse(demande);
    }

    /**
     * Return all demandes addressed to a given teacher.
     */
    @Transactional(readOnly = true)
    public List<DemandeResponse> getDemandesForTeacher(Long teacherId) {
        return demandeRepository.findByEnseignantId(teacherId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    /**
     * Return the most recent demande for a given student, if any.
     * Uses findByEtudiantId and returns the last element (most recently created).
     */
    @Transactional(readOnly = true)
    public Optional<DemandeResponse> getDemandeForStudent(Long studentId) {
        List<DemandeEncadrement> demandes = demandeRepository.findByEtudiantId(studentId);
        if (demandes.isEmpty()) {
            return Optional.empty();
        }
        // Return the most recent one (last in insertion order, or sort by createdAt)
        DemandeEncadrement latest = demandes.stream()
                .max((a, b) -> {
                    if (a.getCreatedAt() == null && b.getCreatedAt() == null) return 0;
                    if (a.getCreatedAt() == null) return -1;
                    if (b.getCreatedAt() == null) return 1;
                    return a.getCreatedAt().compareTo(b.getCreatedAt());
                })
                .orElse(demandes.get(demandes.size() - 1));
        return Optional.of(toResponse(latest));
    }

    // ── Mapping helper ────────────────────────────────────────────────────────

    private DemandeResponse toResponse(DemandeEncadrement demande) {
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
