package com.example.gestionsoutenance.controller;

import com.example.gestionsoutenance.dto.request.CreateSoutenanceRequest;
import com.example.gestionsoutenance.dto.request.UpdateSoutenanceRequest;
import com.example.gestionsoutenance.dto.response.SoutenanceResponse;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.exception.UnauthorizedException;
import com.example.gestionsoutenance.service.SoutenanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/soutenances")
@RequiredArgsConstructor
public class SoutenanceController {

    private final SoutenanceService soutenanceService;

    /**
     * GET /api/v1/soutenances?date=YYYY-MM-DD — ALL roles.
     * Returns a role-filtered list of soutenances, optionally filtered by date.
     */
    @GetMapping
    public ResponseEntity<List<SoutenanceResponse>> listSoutenances(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {

        User caller = getCaller();
        List<SoutenanceResponse> result =
                soutenanceService.listSoutenances(date, caller.getRole(), caller.getId());
        return ResponseEntity.ok(result);
    }

    /**
     * POST /api/v1/soutenances — CHEF_DEPT only.
     * Creates a new soutenance.
     */
    @PostMapping
    public ResponseEntity<SoutenanceResponse> createSoutenance(
            @Valid @RequestBody CreateSoutenanceRequest request) {

        User caller = getCaller();
        if (caller.getRole() != Role.CHEF_DEPT) {
            throw new UnauthorizedException(
                    "Seuls les chefs de département peuvent créer une soutenance.");
        }

        SoutenanceResponse created = soutenanceService.createSoutenance(request, caller.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * GET /api/v1/soutenances/{id} — ALL roles.
     * Returns the soutenance with the given id.
     */
    @GetMapping("/{id}")
    public ResponseEntity<SoutenanceResponse> getSoutenanceById(@PathVariable Long id) {
        SoutenanceResponse response = soutenanceService.getSoutenanceById(id);
        return ResponseEntity.ok(response);
    }

    /**
     * PUT /api/v1/soutenances/{id} — CHEF_DEPT only.
     * Updates an existing soutenance (all fields optional).
     */
    @PutMapping("/{id}")
    public ResponseEntity<SoutenanceResponse> updateSoutenance(
            @PathVariable Long id,
            @RequestBody UpdateSoutenanceRequest request) {

        User caller = getCaller();
        if (caller.getRole() != Role.CHEF_DEPT) {
            throw new UnauthorizedException(
                    "Seuls les chefs de département peuvent modifier une soutenance.");
        }

        SoutenanceResponse updated = soutenanceService.updateSoutenance(id, request, caller.getId());
        return ResponseEntity.ok(updated);
    }

    /**
     * DELETE /api/v1/soutenances/{id} — CHEF_DEPT or ADMIN.
     * Deletes the soutenance with the given id.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSoutenance(@PathVariable Long id) {
        User caller = getCaller();
        if (caller.getRole() != Role.CHEF_DEPT && caller.getRole() != Role.ADMIN) {
            throw new UnauthorizedException(
                    "Seuls les chefs de département et les administrateurs peuvent supprimer une soutenance.");
        }

        soutenanceService.deleteSoutenance(id);
        return ResponseEntity.noContent().build();
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private User getCaller() {
        return (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
