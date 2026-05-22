package com.example.gestionsoutenance.repository;

import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByRoleAndDepartementId(Role role, Long departementId);

    List<User> findByRoleAndNbEtudiantsEncadresLessThan(Role role, int max);

    List<User> findByRole(Role role);

    /**
     * Count users by department and role — used for statistics aggregation.
     */
    long countByDepartementIdAndRole(Long departementId, Role role);

    /**
     * Retrieve only the IDs of users matching a department and role — avoids loading full entities.
     */
    @Query("SELECT u.id FROM User u WHERE u.departementId = :departementId AND u.role = :role")
    List<Long> findIdsByDepartementIdAndRole(@Param("departementId") Long departementId,
                                             @Param("role") Role role);
}
