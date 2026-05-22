package com.example.gestionsoutenance.entity;

import com.example.gestionsoutenance.enums.StatutDemande;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "demande_encadrement")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DemandeEncadrement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long etudiantId;

    private Long enseignantId;

    private String nomBinome1;

    private String nomBinome2;

    private String titreProjet;

    @Column(length = 2000)
    private String descriptionProjet;

    private String photoUrl;

    private String lettreMotivationUrl;

    @Enumerated(EnumType.STRING)
    private StatutDemande statut;

    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}