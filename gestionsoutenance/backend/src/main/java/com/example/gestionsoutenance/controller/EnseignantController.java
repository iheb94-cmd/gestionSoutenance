package com.example.gestionsoutenance.controller;

import com.example.gestionsoutenance.dto.request.CreateTeacherRequest;
import com.example.gestionsoutenance.dto.request.UpdateUserRequest;
import com.example.gestionsoutenance.dto.response.EnseignantDetailResponse;
import com.example.gestionsoutenance.dto.response.UserResponse;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.service.EnseignantService;
import com.example.gestionsoutenance.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/enseignants")
@RequiredArgsConstructor
public class EnseignantController {

    private final EnseignantService enseignantService;
    private final UserService userService;

    /**
     * GET /api/v1/enseignants — list available teachers (quota < 5).
     * Accessible by STUDENT, CHEF_DEPT, ADMIN (enforced by SecurityConfig).
     */
    @GetMapping
    public ResponseEntity<List<UserResponse>> listEnseignants() {
        return ResponseEntity.ok(enseignantService.listAvailableEnseignants());
    }

    /**
     * POST /api/v1/enseignants — create a new teacher.
     * Accessible by CHEF_DEPT, ADMIN (enforced by SecurityConfig).
     * The caller's role and departementId are extracted from the authenticated principal.
     */
    @PostMapping
    public ResponseEntity<UserResponse> createEnseignant(@Valid @RequestBody CreateTeacherRequest request) {
        User caller = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        UserResponse created = userService.createEnseignant(request, caller.getRole(), caller.getDepartementId());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * GET /api/v1/enseignants/{id} — get a teacher by id.
     * Accessible by CHEF_DEPT, ADMIN (enforced by SecurityConfig).
     */
    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getEnseignantById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    /**
     * PUT /api/v1/enseignants/{id} — update a teacher.
     * Accessible by CHEF_DEPT, ADMIN (enforced by SecurityConfig).
     */
    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> updateEnseignant(@PathVariable Long id,
                                                          @RequestBody UpdateUserRequest request) {
        return ResponseEntity.ok(userService.updateUser(id, request));
    }

    /**
     * DELETE /api/v1/enseignants/{id} — delete a teacher, returns 204 No Content.
     * Accessible by CHEF_DEPT, ADMIN (enforced by SecurityConfig).
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEnseignant(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * GET /api/v1/enseignants/{id}/etudiants — get teacher with their supervised students.
     * Accessible by TEACHER, ADMIN (enforced by SecurityConfig).
     */
    @GetMapping("/{id}/etudiants")
    public ResponseEntity<EnseignantDetailResponse> getEnseignantWithEtudiants(@PathVariable Long id) {
        return ResponseEntity.ok(enseignantService.getEnseignantWithEtudiants(id));
    }
}
