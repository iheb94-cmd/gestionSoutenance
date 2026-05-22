package com.example.gestionsoutenance.entity;

import com.example.gestionsoutenance.enums.TypeSoutenance;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "soutenance")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Soutenance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long demandeId;

    @Enumerated(EnumType.STRING)
    private TypeSoutenance type;

    private LocalDate date;

    private LocalTime heureDebut;

    private LocalTime heureFin;

    private String salle;

    private Long rapporteurId;

    private Long presidentJuryId;
}