package com.testpilot.user.repository;

import com.testpilot.user.entity.RoleName;
import com.testpilot.user.entity.User;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    @EntityGraph(attributePaths = "roles")
    @Query("SELECT u FROM User u WHERE LOWER(u.email) = LOWER(:identifier) OR LOWER(u.username) = LOWER(:identifier)")
    Optional<User> findByEmailOrUsernameIgnoreCaseWithRoles(@Param("identifier") String identifier);

    @EntityGraph(attributePaths = "roles")
    @Query("SELECT u FROM User u WHERE LOWER(u.email) = LOWER(:email)")
    Optional<User> findByEmailIgnoreCaseWithRoles(@Param("email") String email);

    @EntityGraph(attributePaths = "roles")
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findByIdWithRoles(@Param("id") UUID id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCase(String username);

    @Query("SELECT COUNT(DISTINCT u) FROM User u JOIN u.roles r WHERE r.name = :roleName")
    long countByRoleName(@Param("roleName") RoleName roleName);

    @Query(
            value = """
                    SELECT u.id FROM User u
                    WHERE (:search IS NULL OR :search = ''
                           OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.username) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:enabled IS NULL OR u.enabled = :enabled)
                    """,
            countQuery = """
                    SELECT COUNT(u) FROM User u
                    WHERE (:search IS NULL OR :search = ''
                           OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.username) LIKE LOWER(CONCAT('%', :search, '%'))
                           OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%')))
                      AND (:enabled IS NULL OR u.enabled = :enabled)
                    """
    )
    Page<UUID> findIdsByFilter(
            @Param("search") String search,
            @Param("enabled") Boolean enabled,
            Pageable pageable
    );

    @EntityGraph(attributePaths = "roles")
    @Query("SELECT u FROM User u WHERE u.id IN :ids")
    List<User> findAllWithRolesByIdIn(@Param("ids") List<UUID> ids);
}
