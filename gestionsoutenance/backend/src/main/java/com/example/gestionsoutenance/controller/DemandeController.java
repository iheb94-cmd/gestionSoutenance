package com.example.gestionsoutenance.controller;

import com.example.gestionsoutenance.dto.request.DemandeEncadrementRequest;
import com.example.gestionsoutenance.dto.response.DemandeResponse;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.exception.UnauthorizedException;
import com.example.gestionsoutenance.service.DemandeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/demandes")
@RequiredArgsConstructor
public class DemandeController {

    private final DemandeService demandeService;

    /**
     * GET /api/v1/demandes — role-based list.
     * TEACHER → all demandes addressed to them.
     * STUDENT → their own current demande (single-item list or empty list).
     */
    @GetMapping
    public ResponseEntity<List<DemandeResponse>> listDemandes() {
        User caller = getCaller();
        Long callerId = caller.getId();

        if (caller.getRole() == Role.TEACHER) {
            return ResponseEntity.ok(demandeService.getDemandesForTeacher(callerId));
        } else if (caller.getRole() == Role.STUDENT) {
            Optional<DemandeResponse> demande = demandeService.getDemandeForStudent(callerId);
            List<DemandeResponse> result = demande.map(Collections::singletonList)
                    .orElse(Collections.emptyList());
            return ResponseEntity.ok(result);
        }

        throw new UnauthorizedException("Rôle non autorisé pour cette opération.");
    }

    /**
     * POST /api/v1/demandes — STUDENT only.
     * Submit a new encadrement request.
     */
    @PostMapping
    public ResponseEntity<DemandeResponse> submitDemande(
            @Valid @RequestBody DemandeEncadrementRequest request) {
        User caller = getCaller();

        if (caller.getRole() != Role.STUDENT) {
            throw new UnauthorizedException("Seuls les étudiants peuvent soumettre une demande.");
        }

        DemandeResponse created = demandeService.submitDemande(request, caller.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * GET /api/v1/demandes/{id} — STUDENT or TEACHER.
     * Get a demande by its id.
     */
    @GetMapping("/{id}")
    public ResponseEntity<DemandeResponse> getDemandeById(@PathVariable Long id) {
        DemandeResponse demande = demandeService.getDemandeById(id);
        return ResponseEntity.ok(demande);
    }

    /**
     * PATCH /api/v1/demandes/{id}/accepter — TEACHER only.
     * Accept a pending demande.
     */
    @PatchMapping("/{id}/accepter")
    public ResponseEntity<DemandeResponse> accepterDemande(@PathVariable Long id) {
        User caller = getCaller();

        if (caller.getRole() != Role.TEACHER) {
            throw new UnauthorizedException("Seuls les enseignants peuvent accepter une demande.");
        }

        DemandeResponse updated = demandeService.acceptDemande(id, caller.getId());
        return ResponseEntity.ok(updated);
    }

    /**
     * PATCH /api/v1/demandes/{id}/refuser — TEACHER only.
     * Refuse a pending demande.
     */
    @PatchMapping("/{id}/refuser")
    public ResponseEntity<DemandeResponse> refuserDemande(@PathVariable Long id) {
        User caller = getCaller();

        if (caller.getRole() != Role.TEACHER) {
            throw new UnauthorizedException("Seuls les enseignants peuvent refuser une demande.");
        }

        DemandeResponse updated = demandeService.refuserDemande(id, caller.getId());
        return ResponseEntity.ok(updated);
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private User getCaller() {
        return (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
