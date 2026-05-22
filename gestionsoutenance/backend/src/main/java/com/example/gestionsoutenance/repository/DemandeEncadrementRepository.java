package com.example.gestionsoutenance.repository;

import com.example.gestionsoutenance.entity.DemandeEncadrement;
import com.example.gestionsoutenance.enums.StatutDemande;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DemandeEncadrementRepository extends JpaRepository<DemandeEncadrement, Long> {

    List<DemandeEncadrement> findByEnseignantId(Long enseignantId);

    List<DemandeEncadrement> findByEtudiantId(Long etudiantId);

    Optional<DemandeEncadrement> findFirstByEtudiantId(Long etudiantId);

    boolean existsByEtudiantIdAndStatutIn(Long etudiantId, List<StatutDemande> statuts);

    List<DemandeEncadrement> findByEnseignantIdAndStatut(Long enseignantId, StatutDemande statut);

    long countByEnseignantIdAndStatut(Long enseignantId, StatutDemande statut);

    boolean existsByEnseignantIdAndStatutIn(Long enseignantId, List<StatutDemande> statuts);

    Optional<DemandeEncadrement> findFirstByEtudiantIdAndStatut(Long etudiantId, StatutDemande statut);

    /**
     * Count demandes for a list of teachers filtered by status — used for tauxAcceptation.
     * Returns 0 when the list is empty (no IN clause issued).
     */
    @Query("SELECT COUNT(d) FROM DemandeEncadrement d WHERE d.enseignantId IN :enseignantIds AND d.statut = :statut")
    long countByEnseignantIdInAndStatut(@Param("enseignantIds") List<Long> enseignantIds,
                                        @Param("statut") StatutDemande statut);

    /**
     * Count all demandes for a list of teachers — denominator for tauxAcceptation.
     * Returns 0 when the list is empty.
     */
    @Query("SELECT COUNT(d) FROM DemandeEncadrement d WHERE d.enseignantId IN :enseignantIds")
    long countByEnseignantIdIn(@Param("enseignantIds") List<Long> enseignantIds);

    /**
     * Retrieve IDs of accepted demandes for a list of students — used to count planned soutenances.
     */
    @Query("SELECT d.id FROM DemandeEncadrement d WHERE d.etudiantId IN :etudiantIds AND d.statut = :statut")
    List<Long> findIdsByEtudiantIdInAndStatut(@Param("etudiantIds") List<Long> etudiantIds,
                                              @Param("statut") StatutDemande statut);
}
