package com.oceanmooc.backend.user;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface UserRoleRepository extends JpaRepository<UserRole, Long> {

    @Query("""
            select r.name
            from UserRole ur, RoleEntity r
            where ur.roleId = r.id and ur.userId = :userId
            """)
    List<Role> findRoleNamesByUserId(@Param("userId") Long userId);

    boolean existsByUserIdAndRoleId(Long userId, Long roleId);

    @Query("""
            select ur.userId, r.name
            from UserRole ur, RoleEntity r
            where ur.roleId = r.id and ur.userId in :userIds
            """)
    List<Object[]> findRolePairsByUserIds(@Param("userIds") Collection<Long> userIds);

    @Transactional
    void deleteByUserIdAndRoleId(Long userId, Long roleId);
}
