package com.example.gestionsoutenance.dto.request;

import com.example.gestionsoutenance.enums.TypeSoutenance;

import java.time.LocalDate;
import java.time.LocalTime;

public record UpdateSoutenanceRequest(
        TypeSoutenance type,
        Long demandeId,
        LocalDate date,
        LocalTime heureDebut,
        LocalTime heureFin,
        String salle,
        Long rapporteurId,
        Long presidentJuryId
) {}
