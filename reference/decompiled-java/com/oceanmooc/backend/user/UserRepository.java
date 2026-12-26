package com.oceanmooc.backend.user;

import jakarta.persistence.LockModeType;
import java.util.Optional;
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
      value = "select u from User u\nwhere (:pattern is null\n       or lower(u.username) like :pattern escape '!'\n       or lower(u.displayName) like :pattern escape '!'\n       or lower(u.email) like :pattern escape '!')\n  and (:enabled is null or u.enabled = :enabled)\n  and (:role is null\n       or exists (select ur.id from UserRole ur, RoleEntity r\n                  where ur.userId = u.id and ur.roleId = r.id and r.name = :role))\norder by u.id asc\n",
      countQuery = "select count(u) from User u\nwhere (:pattern is null\n       or lower(u.username) like :pattern escape '!'\n       or lower(u.displayName) like :pattern escape '!'\n       or lower(u.email) like :pattern escape '!')\n  and (:enabled is null or u.enabled = :enabled)\n  and (:role is null\n       or exists (select ur.id from UserRole ur, RoleEntity r\n                  where ur.userId = u.id and ur.roleId = r.id and r.name = :role))\n"
   )
   Page<User> searchAdmin(@Param("pattern") String pattern, @Param("enabled") Boolean enabled, @Param("role") Role role, Pageable pageable);
}
