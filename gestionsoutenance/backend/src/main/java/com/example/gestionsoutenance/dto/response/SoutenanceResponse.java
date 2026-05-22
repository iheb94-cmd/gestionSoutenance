package com.example.gestionsoutenance.dto.response;

import com.example.gestionsoutenance.enums.TypeSoutenance;

import java.time.LocalDate;
import java.time.LocalTime;

public record SoutenanceResponse(
        Long id,
        TypeSoutenance type,
        LocalDate dateSoutenance,
        LocalTime heureDebut,
        LocalTime heureFin,
        String salle,
        String nomEtudiant,
        String titreProjet,
        String nomRapporteur,
        String nomPresidentJury,
        String nomEncadrant
) {}
