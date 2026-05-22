package com.example.gestionsoutenance.repository;

import com.example.gestionsoutenance.entity.Soutenance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface SoutenanceRepository extends JpaRepository<Soutenance, Long> {

    Optional<Soutenance> findByDemandeId(Long demandeId);

    List<Soutenance> findByDate(LocalDate date);

    List<Soutenance> findByRapporteurIdOrPresidentJuryId(Long rapporteurId, Long presidentJuryId);

    boolean existsByRapporteurIdOrPresidentJuryId(Long rapporteurId, Long presidentJuryId);

    @Query("SELECT s FROM Soutenance s WHERE s.salle = :salle AND s.date = :date " +
           "AND (:excludeId IS NULL OR s.id <> :excludeId) " +
           "AND (s.heureDebut < :heureFin AND s.heureFin > :heureDebut)")
    List<Soutenance> findConflictingByRoomAndSlot(
            @Param("salle") String salle,
            @Param("date") LocalDate date,
            @Param("heureDebut") LocalTime heureDebut,
            @Param("heureFin") LocalTime heureFin,
            @Param("excludeId") Long excludeId);

    @Query("SELECT s FROM Soutenance s WHERE (s.rapporteurId = :enseignantId OR s.presidentJuryId = :enseignantId) " +
           "AND s.date = :date " +
           "AND (:excludeId IS NULL OR s.id <> :excludeId) " +
           "AND (s.heureDebut < :heureFin AND s.heureFin > :heureDebut)")
    List<Soutenance> findConflictingByJuryMemberAndSlot(
            @Param("enseignantId") Long enseignantId,
            @Param("date") LocalDate date,
            @Param("heureDebut") LocalTime heureDebut,
            @Param("heureFin") LocalTime heureFin,
            @Param("excludeId") Long excludeId);

    /**
     * Count soutenances linked to a set of accepted demandes — used for nbSoutenancesPlanifiees.
     * Returns 0 when the list is empty.
     */
    @Query("SELECT COUNT(s) FROM Soutenance s WHERE s.demandeId IN :demandeIds")
    long countByDemandeIdIn(@Param("demandeIds") List<Long> demandeIds);
}
