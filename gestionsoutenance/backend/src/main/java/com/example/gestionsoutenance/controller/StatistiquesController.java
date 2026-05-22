package com.example.gestionsoutenance.controller;

import com.example.gestionsoutenance.dto.response.StatsDepartementResponse;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.service.StatistiquesService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller exposing department-level statistics.
 *
 * <ul>
 *   <li>GET /api/v1/stats                    — ADMIN only: all departments</li>
 *   <li>GET /api/v1/stats/departements/{id}  — ADMIN or CHEF_DEPT: single department</li>
 * </ul>
 *
 * Access control is enforced at the Spring Security layer (SecurityConfig).
 * The controller itself does not perform role checks.
 */
@RestController
@RequestMapping("/api/v1/stats")
@RequiredArgsConstructor
public class StatistiquesController {

    private final StatistiquesService statistiquesService;

    /**
     * GET /api/v1/stats — ADMIN only.
     * Returns statistics for every department in the system.
     *
     * @return 200 with a list of {@link StatsDepartementResponse}
     */
    @GetMapping
    public ResponseEntity<List<StatsDepartementResponse>> getAllStats() {
        return ResponseEntity.ok(statistiquesService.getStatsAllDepartements());
    }

    /**
     * GET /api/v1/stats/departements/{id} — ADMIN or CHEF_DEPT.
     * Returns statistics for a single department.
     *
     * @param id the department identifier
     * @return 200 with a {@link StatsDepartementResponse}
     */
    @GetMapping("/departements/{id}")
    public ResponseEntity<StatsDepartementResponse> getStatsDepartement(@PathVariable Long id) {
        return ResponseEntity.ok(statistiquesService.getStatsDepartement(id));
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private User getCaller() {
        return (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
