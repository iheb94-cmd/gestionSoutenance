package com.example.gestionsoutenance.dto.request;

import com.example.gestionsoutenance.enums.TypeSoutenance;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

public record CreateSoutenanceRequest(
        @NotNull TypeSoutenance type,
        @NotNull Long demandeId,
        @NotNull LocalDate date,
        @NotNull LocalTime heureDebut,
        @NotNull LocalTime heureFin,
        @NotBlank String salle,
        @NotNull Long rapporteurId,
        @NotNull Long presidentJuryId
) {}
