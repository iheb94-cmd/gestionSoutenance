package com.example.gestionsoutenance.dto.response;

import java.util.List;

public record EnseignantDetailResponse(
        UserResponse enseignant,
        List<DemandeResponse> etudiantsEncadres
) {}
