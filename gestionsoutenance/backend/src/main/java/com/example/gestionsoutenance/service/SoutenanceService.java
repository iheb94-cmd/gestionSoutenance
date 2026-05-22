package com.example.gestionsoutenance.service;

import com.example.gestionsoutenance.dto.request.CreateSoutenanceRequest;
import com.example.gestionsoutenance.dto.request.UpdateSoutenanceRequest;
import com.example.gestionsoutenance.dto.response.SoutenanceResponse;
import com.example.gestionsoutenance.entity.DemandeEncadrement;
import com.example.gestionsoutenance.entity.Soutenance;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.exception.ConflictException;
import com.example.gestionsoutenance.exception.ResourceNotFoundException;
import com.example.gestionsoutenance.exception.UnauthorizedException;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.SoutenanceRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SoutenanceService {

    private final SoutenanceRepository soutenanceRepository;
    private final DemandeEncadrementRepository demandeRepository;
    private final UserRepository userRepository;

    // ── Conflict helpers ─────────────────────────────────────────────────────

    /**
     * Returns true if any soutenance in the same room on the same date has an overlapping
     * time slot with [heureDebut, heureFin). When excludeId is non-null (update scenario),
     * that soutenance is excluded from the check.
     *
     * Overlap condition: existingStart < heureFin AND existingEnd > heureDebut
     */
    public boolean hasRoomConflict(String salle, LocalDate date,
                                   LocalTime heureDebut, LocalTime heureFin,
                                   Long excludeId) {
        return !soutenanceRepository
                .findConflictingByRoomAndSlot(salle, date, heureDebut, heureFin, excludeId)
                .isEmpty();
    }

    /**
     * Returns true if the given teacher (rapporteur or presidentJury) already has a
     * soutenance on the same date with an overlapping time slot. When excludeId is
     * non-null (update scenario), that soutenance is excluded from the check.
     *
     * Overlap condition: existingStart < heureFin AND existingEnd > heureDebut
     */
    public boolean hasJuryConflict(Long enseignantId, LocalDate date,
                                   LocalTime heureDebut, LocalTime heureFin,
                                   Long excludeId) {
        return !soutenanceRepository
                .findConflictingByJuryMemberAndSlot(enseignantId, date, heureDebut, heureFin, excludeId)
                .isEmpty();
    }

    // ── Create ───────────────────────────────────────────────────────────────

    /**
     * Creates a new soutenance.
     * <ol>
     *   <li>Finds the demande (404 if absent).</li>
     *   <li>Verifies the student belongs to the chef's department (403 otherwise).</li>
     *   <li>Checks room conflict (409 if conflict).</li>
     *   <li>Checks jury conflicts for rapporteur and presidentJury (409 if conflict).</li>
     *   <li>Persists and returns the mapped response.</li>
     * </ol>
     */
    public SoutenanceResponse createSoutenance(CreateSoutenanceRequest request, Long chefDeptId) {
        // 1. Find demande
        DemandeEncadrement demande = demandeRepository.findById(request.demandeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Demande introuvable avec l'id : " + request.demandeId()));

        // 2. Department ownership check
        verifyDepartmentOwnership(demande.getEtudiantId(), chefDeptId);

        // 3. Room conflict
        if (hasRoomConflict(request.salle(), request.date(),
                request.heureDebut(), request.heureFin(), null)) {
            throw new ConflictException(
                    "Conflit de salle : la salle " + request.salle()
                            + " est déjà réservée sur ce créneau.");
        }

        // 4. Jury conflicts
        if (hasJuryConflict(request.rapporteurId(), request.date(),
                request.heureDebut(), request.heureFin(), null)) {
            throw new ConflictException(
                    "Conflit d'agenda : le rapporteur est déjà affecté à une soutenance sur ce créneau.");
        }
        if (hasJuryConflict(request.presidentJuryId(), request.date(),
                request.heureDebut(), request.heureFin(), null)) {
            throw new ConflictException(
                    "Conflit d'agenda : le président du jury est déjà affecté à une soutenance sur ce créneau.");
        }

        // 5. Persist
        Soutenance soutenance = Soutenance.builder()
                .demandeId(request.demandeId())
                .type(request.type())
                .date(request.date())
                .heureDebut(request.heureDebut())
                .heureFin(request.heureFin())
                .salle(request.salle())
                .rapporteurId(request.rapporteurId())
                .presidentJuryId(request.presidentJuryId())
                .build();

        soutenance = soutenanceRepository.save(soutenance);
        return toResponse(soutenance, demande);
    }

    // ── Update ───────────────────────────────────────────────────────────────

    /**
     * Updates an existing soutenance.
     * <ol>
     *   <li>Finds the soutenance (404 if absent).</li>
     *   <li>Verifies the student belongs to the chef's department (403 otherwise).</li>
     *   <li>Applies non-null fields from the request.</li>
     *   <li>Runs the same conflict checks, excluding the current record.</li>
     *   <li>Saves and returns the mapped response.</li>
     * </ol>
     */
    public SoutenanceResponse updateSoutenance(Long id, UpdateSoutenanceRequest request, Long chefDeptId) {
        // 1. Find existing soutenance
        final Soutenance soutenance = soutenanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Soutenance introuvable avec l'id : " + id));

        // 2. Find the associated demande (use the current demandeId before any update)
        final Long originalDemandeId = soutenance.getDemandeId();
        DemandeEncadrement demande = demandeRepository.findById(originalDemandeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Demande introuvable avec l'id : " + originalDemandeId));

        // 3. Department ownership check
        verifyDepartmentOwnership(demande.getEtudiantId(), chefDeptId);

        // 4. Apply non-null fields
        if (request.type() != null)            soutenance.setType(request.type());
        if (request.date() != null)            soutenance.setDate(request.date());
        if (request.heureDebut() != null)      soutenance.setHeureDebut(request.heureDebut());
        if (request.heureFin() != null)        soutenance.setHeureFin(request.heureFin());
        if (request.salle() != null)           soutenance.setSalle(request.salle());
        if (request.rapporteurId() != null)    soutenance.setRapporteurId(request.rapporteurId());
        if (request.presidentJuryId() != null) soutenance.setPresidentJuryId(request.presidentJuryId());
        if (request.demandeId() != null)       soutenance.setDemandeId(request.demandeId());

        // Re-fetch demande in case demandeId changed
        final Long updatedDemandeId = soutenance.getDemandeId();
        final DemandeEncadrement finalDemande = demandeRepository.findById(updatedDemandeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Demande introuvable avec l'id : " + updatedDemandeId));

        // 5. Conflict checks (excluding current record)
        if (hasRoomConflict(soutenance.getSalle(), soutenance.getDate(),
                soutenance.getHeureDebut(), soutenance.getHeureFin(), soutenance.getId())) {
            throw new ConflictException(
                    "Conflit de salle : la salle " + soutenance.getSalle()
                            + " est déjà réservée sur ce créneau.");
        }
        if (hasJuryConflict(soutenance.getRapporteurId(), soutenance.getDate(),
                soutenance.getHeureDebut(), soutenance.getHeureFin(), soutenance.getId())) {
            throw new ConflictException(
                    "Conflit d'agenda : le rapporteur est déjà affecté à une soutenance sur ce créneau.");
        }
        if (hasJuryConflict(soutenance.getPresidentJuryId(), soutenance.getDate(),
                soutenance.getHeureDebut(), soutenance.getHeureFin(), soutenance.getId())) {
            throw new ConflictException(
                    "Conflit d'agenda : le président du jury est déjà affecté à une soutenance sur ce créneau.");
        }

        Soutenance saved = soutenanceRepository.save(soutenance);
        return toResponse(saved, finalDemande);
    }

    // ── Student view ─────────────────────────────────────────────────────────

    /**
     * Returns the soutenance(s) for a student.
     * Finds the student's accepted demande, then looks up the soutenance for it.
     * Returns an empty list if no accepted demande exists or no soutenance has been planned yet.
     */
    public List<SoutenanceResponse> getSoutenancesForStudent(Long studentId) {
        // Find the accepted demande for this student
        return demandeRepository
                .findFirstByEtudiantIdAndStatut(studentId, StatutDemande.ACCEPTEE)
                .flatMap(demande -> soutenanceRepository.findByDemandeId(demande.getId())
                        .map(s -> List.of(toResponse(s, demande))))
                .orElse(List.of());
    }

    // ── Teacher view ─────────────────────────────────────────────────────────

    /**
     * Returns all soutenances where the teacher is rapporteur, presidentJury, or encadrant.
     * The list is deduplicated by soutenance id.
     */
    public List<SoutenanceResponse> getSoutenancesForTeacher(Long teacherId) {
        // Soutenances where teacher is rapporteur or presidentJury
        List<Soutenance> juryList = soutenanceRepository
                .findByRapporteurIdOrPresidentJuryId(teacherId, teacherId);

        // Soutenances where teacher is encadrant (via demande.enseignantId)
        List<DemandeEncadrement> encadrements = demandeRepository.findByEnseignantId(teacherId);
        List<Long> demandeIds = encadrements.stream()
                .map(DemandeEncadrement::getId)
                .collect(Collectors.toList());

        List<Soutenance> encadrantList = demandeIds.isEmpty()
                ? List.of()
                : soutenanceRepository.findAll().stream()
                        .filter(s -> demandeIds.contains(s.getDemandeId()))
                        .collect(Collectors.toList());

        // Merge and deduplicate by id
        Map<Long, Soutenance> merged = new LinkedHashMap<>();
        juryList.forEach(s -> merged.put(s.getId(), s));
        encadrantList.forEach(s -> merged.put(s.getId(), s));

        // Build demande lookup map for efficient response mapping
        Map<Long, DemandeEncadrement> demandeMap = buildDemandeMap(merged.values().stream()
                .map(Soutenance::getDemandeId)
                .distinct()
                .collect(Collectors.toList()));

        return merged.values().stream()
                .map(s -> toResponse(s, demandeMap.get(s.getDemandeId())))
                .collect(Collectors.toList());
    }

    // ── List (role-filtered) ─────────────────────────────────────────────────

    /**
     * Returns a filtered list of soutenances based on the caller's role.
     * <ul>
     *   <li>STUDENT  — only their own soutenance</li>
     *   <li>TEACHER  — soutenances they're involved in (encadrant/rapporteur/presidentJury)</li>
     *   <li>CHEF_DEPT / ADMIN — all soutenances, optionally filtered by date</li>
     * </ul>
     */
    public List<SoutenanceResponse> listSoutenances(LocalDate dateFilter, Role callerRole, Long callerId) {
        return switch (callerRole) {
            case STUDENT -> getSoutenancesForStudent(callerId);
            case TEACHER -> {
                List<SoutenanceResponse> all = getSoutenancesForTeacher(callerId);
                if (dateFilter != null) {
                    yield all.stream()
                            .filter(r -> dateFilter.equals(r.dateSoutenance()))
                            .collect(Collectors.toList());
                }
                yield all;
            }
            case CHEF_DEPT, ADMIN -> {
                List<Soutenance> soutenances = (dateFilter != null)
                        ? soutenanceRepository.findByDate(dateFilter)
                        : soutenanceRepository.findAll();

                Map<Long, DemandeEncadrement> demandeMap = buildDemandeMap(
                        soutenances.stream()
                                .map(Soutenance::getDemandeId)
                                .distinct()
                                .collect(Collectors.toList()));

                yield soutenances.stream()
                        .map(s -> toResponse(s, demandeMap.get(s.getDemandeId())))
                        .collect(Collectors.toList());
            }
        };
    }

    // ── Get by id ────────────────────────────────────────────────────────────

    /**
     * Returns the soutenance with the given id.
     * Throws ResourceNotFoundException if not found.
     */
    public SoutenanceResponse getSoutenanceById(Long id) {
        Soutenance soutenance = soutenanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Soutenance introuvable avec l'id : " + id));

        DemandeEncadrement demande = demandeRepository.findById(soutenance.getDemandeId())
                .orElse(null);

        return toResponse(soutenance, demande);
    }

    // ── Delete ───────────────────────────────────────────────────────────────

    /**
     * Deletes the soutenance with the given id.
     * Throws ResourceNotFoundException if not found.
     */
    public void deleteSoutenance(Long id) {
        if (!soutenanceRepository.existsById(id)) {
            throw new ResourceNotFoundException(
                    "Soutenance introuvable avec l'id : " + id);
        }
        soutenanceRepository.deleteById(id);
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    /**
     * Verifies that the student (etudiantId) belongs to the same department as the chef (chefDeptId).
     * Throws UnauthorizedException (403) if they differ.
     */
    private void verifyDepartmentOwnership(Long etudiantId, Long chefDeptId) {
        User student = userRepository.findById(etudiantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Étudiant introuvable avec l'id : " + etudiantId));
        User chef = userRepository.findById(chefDeptId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Chef de département introuvable avec l'id : " + chefDeptId));

        if (student.getDepartementId() == null
                || !student.getDepartementId().equals(chef.getDepartementId())) {
            throw new UnauthorizedException(
                    "Accès refusé : l'étudiant n'appartient pas à votre département.");
        }
    }

    /**
     * Builds a map of demandeId → DemandeEncadrement for the given list of ids.
     */
    private Map<Long, DemandeEncadrement> buildDemandeMap(List<Long> demandeIds) {
        if (demandeIds.isEmpty()) return Map.of();
        return demandeRepository.findAllById(demandeIds).stream()
                .collect(Collectors.toMap(DemandeEncadrement::getId, d -> d));
    }

    /**
     * Maps a Soutenance entity + its DemandeEncadrement to a SoutenanceResponse DTO.
     * Looks up user names from the UserRepository.
     */
    private SoutenanceResponse toResponse(Soutenance s, DemandeEncadrement demande) {
        String nomEtudiant    = resolveFullName(demande != null ? demande.getEtudiantId()   : null);
        String titreProjet    = demande != null ? demande.getTitreProjet() : null;
        String nomEncadrant   = resolveFullName(demande != null ? demande.getEnseignantId() : null);
        String nomRapporteur  = resolveFullName(s.getRapporteurId());
        String nomPresidentJury = resolveFullName(s.getPresidentJuryId());

        return new SoutenanceResponse(
                s.getId(),
                s.getType(),
                s.getDate(),
                s.getHeureDebut(),
                s.getHeureFin(),
                s.getSalle(),
                nomEtudiant,
                titreProjet,
                nomRapporteur,
                nomPresidentJury,
                nomEncadrant
        );
    }

    /**
     * Returns "nom prenom" for the given userId, or null if the id is null or the user is not found.
     */
    private String resolveFullName(Long userId) {
        if (userId == null) return null;
        return userRepository.findById(userId)
                .map(u -> u.getNom() + " " + u.getPrenom())
                .orElse(null);
    }
}
