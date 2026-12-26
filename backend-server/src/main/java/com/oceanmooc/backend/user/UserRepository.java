package com.oceanmooc.backend.user;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    @Query(
            value = """
                    select u from User u
                    where (:pattern is null
                           or lower(u.username) like :pattern escape '!'
                           or lower(u.displayName) like :pattern escape '!'
                           or lower(u.email) like :pattern escape '!')
                      and (:enabled is null or u.enabled = :enabled)
                      and (:role is null
                           or exists (select ur.id from UserRole ur, RoleEntity r
                                      where ur.userId = u.id and ur.roleId = r.id and r.name = :role))
                    order by u.id asc
                    """,
            countQuery = """
                    select count(u) from User u
                    where (:pattern is null
                           or lower(u.username) like :pattern escape '!'
                           or lower(u.displayName) like :pattern escape '!'
                           or lower(u.email) like :pattern escape '!')
                      and (:enabled is null or u.enabled = :enabled)
                      and (:role is null
                           or exists (select ur.id from UserRole ur, RoleEntity r
                                      where ur.userId = u.id and ur.roleId = r.id and r.name = :role))
                    """
    )
    Page<User> searchAdmin(
            @Param("pattern") String pattern,
            @Param("enabled") Boolean enabled,
            @Param("role") Role role,
            Pageable pageable
    );
}
