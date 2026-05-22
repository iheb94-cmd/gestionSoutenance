package com.example.gestionsoutenance.dto.response;

import com.example.gestionsoutenance.enums.StatutDemande;

import java.time.LocalDateTime;

public record DemandeResponse(
        Long id,
        Long etudiantId,
        Long enseignantId,
        String nomBinome1,
        String nomBinome2,
        String titreProjet,
        StatutDemande statut,
        LocalDateTime createdAt
) {}
