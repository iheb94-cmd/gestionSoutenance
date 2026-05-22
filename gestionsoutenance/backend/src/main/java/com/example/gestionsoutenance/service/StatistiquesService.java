package com.example.gestionsoutenance.service;

import com.example.gestionsoutenance.dto.response.StatsDepartementResponse;
import com.example.gestionsoutenance.entity.Departement;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.enums.StatutDemande;
import com.example.gestionsoutenance.exception.ResourceNotFoundException;
import com.example.gestionsoutenance.repository.DemandeEncadrementRepository;
import com.example.gestionsoutenance.repository.DepartementRepository;
import com.example.gestionsoutenance.repository.SoutenanceRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

/**
 * Service responsible for computing department-level statistics.
 *
 * <p>All aggregation is performed via optimised JPQL COUNT queries to avoid
 * loading full entity graphs, keeping response times well under 3 seconds
 * even for large datasets.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatistiquesService {

    private final DepartementRepository departementRepository;
    private final UserRepository userRepository;
    private final DemandeEncadrementRepository demandeRepository;
    private final SoutenanceRepository soutenanceRepository;

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Returns statistics for every department in the system.
     *
     * @return list of {@link StatsDepartementResponse}, one entry per department
     */
    public List<StatsDepartementResponse> getStatsAllDepartements() {
        return departementRepository.findAll()
                .stream()
                .map(this::computeStats)
                .toList();
    }

    /**
     * Returns statistics for a single department.
     *
     * @param deptId the department identifier
     * @return {@link StatsDepartementResponse} for the requested department
     * @throws ResourceNotFoundException if no department with the given id exists
     */
    public StatsDepartementResponse getStatsDepartement(Long deptId) {
        Departement dept = departementRepository.findById(deptId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Département introuvable : id=" + deptId));
        return computeStats(dept);
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    /**
     * Computes all statistics for a single department using optimised COUNT queries.
     *
     * <p>Algorithm:
     * <ol>
     *   <li>Count students (role=STUDENT, departementId=deptId) — one COUNT query.</li>
     *   <li>Count active teachers (role=TEACHER, departementId=deptId) — one COUNT query.</li>
     *   <li>Fetch teacher IDs for the department — one lightweight projection query.</li>
     *   <li>Count total demandes for those teachers — one COUNT query (or 0 if no teachers).</li>
     *   <li>Count accepted demandes for those teachers — one COUNT query (or 0 if no teachers).</li>
     *   <li>Compute tauxAcceptation = nbAcceptees / nbTotales (0.0 if nbTotales == 0).</li>
     *   <li>Fetch student IDs for the department — one lightweight projection query.</li>
     *   <li>Fetch accepted-demande IDs for those students — one projection query.</li>
     *   <li>Count soutenances linked to those demande IDs — one COUNT query.</li>
     * </ol>
     */
    private StatsDepartementResponse computeStats(Departement dept) {
        Long deptId = dept.getId();

        // 1. Number of students
        long nbEtudiants = userRepository.countByDepartementIdAndRole(deptId, Role.STUDENT);

        // 2. Number of active teachers
        long nbEnseignantsActifs = userRepository.countByDepartementIdAndRole(deptId, Role.TEACHER);

        // 3. tauxAcceptation — based on demandes addressed to teachers of this department
        List<Long> teacherIds = userRepository.findIdsByDepartementIdAndRole(deptId, Role.TEACHER);
        double tauxAcceptation = computeTauxAcceptation(teacherIds);

        // 4. nbSoutenancesPlanifiees — soutenances linked to accepted demandes of students in this dept
        List<Long> studentIds = userRepository.findIdsByDepartementIdAndRole(deptId, Role.STUDENT);
        long nbSoutenancesPlanifiees = computeNbSoutenances(studentIds);

        return new StatsDepartementResponse(
                deptId,
                dept.getNom(),
                nbEtudiants,
                nbSoutenancesPlanifiees,
                nbEnseignantsActifs,
                tauxAcceptation
        );
    }

    /**
     * Computes the acceptance rate for a list of teacher IDs.
     *
     * @param teacherIds list of teacher user IDs (may be empty)
     * @return ratio of accepted to total demandes, or 0.0 if no demandes exist
     */
    private double computeTauxAcceptation(List<Long> teacherIds) {
        if (teacherIds.isEmpty()) {
            return 0.0;
        }
        long nbTotales = demandeRepository.countByEnseignantIdIn(teacherIds);
        if (nbTotales == 0) {
            return 0.0;
        }
        long nbAcceptees = demandeRepository.countByEnseignantIdInAndStatut(teacherIds, StatutDemande.ACCEPTEE);
        return (double) nbAcceptees / nbTotales;
    }

    /**
     * Counts planned soutenances for a list of student IDs.
     *
     * <p>A soutenance is "planned" when it is linked to an accepted demande
     * submitted by a student belonging to the department.
     *
     * @param studentIds list of student user IDs (may be empty)
     * @return number of soutenances
     */
    private long computeNbSoutenances(List<Long> studentIds) {
        if (studentIds.isEmpty()) {
            return 0L;
        }
        List<Long> acceptedDemandeIds = demandeRepository
                .findIdsByEtudiantIdInAndStatut(studentIds, StatutDemande.ACCEPTEE);
        if (acceptedDemandeIds.isEmpty()) {
            return 0L;
        }
        return soutenanceRepository.countByDemandeIdIn(acceptedDemandeIds);
    }
}
