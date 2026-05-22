package com.example.gestionsoutenance.dto.response;

import com.example.gestionsoutenance.enums.Role;

public record UserResponse(
        Long id,
        String nom,
        String prenom,
        String email,
        Role role,
        Long departementId,
        int nbEtudiantsEncadres
) {}
