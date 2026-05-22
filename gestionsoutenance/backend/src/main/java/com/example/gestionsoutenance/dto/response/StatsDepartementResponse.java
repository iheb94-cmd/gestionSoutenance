package com.example.gestionsoutenance.dto.response;

/**
 * DTO de réponse pour les statistiques d'un département.
 *
 * @param departementId           identifiant du département
 * @param nomDepartement          nom du département
 * @param nbEtudiants             nombre d'étudiants rattachés au département
 * @param nbSoutenancesPlanifiees nombre de soutenances planifiées pour ce département
 * @param nbEnseignantsActifs     nombre d'enseignants actifs (encadrant au moins un étudiant)
 * @param tauxAcceptation         taux d'acceptation des demandes (0.0 si aucune demande)
 */
public record StatsDepartementResponse(
        Long departementId,
        String nomDepartement,
        long nbEtudiants,
        long nbSoutenancesPlanifiees,
        long nbEnseignantsActifs,
        double tauxAcceptation   // 0.0 si aucune demande
) {}
