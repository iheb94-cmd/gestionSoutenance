package com.example.gestionsoutenance.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DemandeEncadrementRequest(
        @NotNull Long enseignantId,
        @NotBlank String nomBinome1,
        String nomBinome2,
        @NotBlank @Size(max = 500) String titreProjet,
        String descriptionProjet,
        String photoUrl,            // URL après upload (JPEG/PNG, max 2 Mo)
        String lettreMotivationUrl
) {}
