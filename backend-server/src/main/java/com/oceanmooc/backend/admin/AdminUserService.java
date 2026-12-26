package com.oceanmooc.backend.admin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.oceanmooc.backend.admin.dto.AdminUserDtos;
import com.oceanmooc.backend.audit.AuditAction;
import com.oceanmooc.backend.audit.AuditService;
import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.CourseRepository;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.user.Role;
import com.oceanmooc.backend.user.RoleEntity;
import com.oceanmooc.backend.user.RoleRepository;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import com.oceanmooc.backend.user.UserRole;
import com.oceanmooc.backend.user.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private static final int MAX_KEYWORD_LENGTH = 100;
    private static final int MAX_REASON_LENGTH = 500;

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final CourseRepository courseRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public PageResponse<AdminUserDtos.AdminUserView> list(
            String username,
            String keyword,
            String role,
            String enabled,
            int page,
            int size
    ) {
        currentAdmin(username);
        if (page < 0 || size < 1 || size > 100) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "page must be >= 0 and size must be between 1 and 100"
            );
        }
        String pattern = keywordPattern(keyword);
        Boolean enabledFilter = parseEnabledFilter(enabled);
        Role roleFilter = parseRoleFilter(role);
        Pageable pageable = PageRequest.of(page, size);
        Page<User> found = userRepository.searchAdmin(pattern, enabledFilter, roleFilter, pageable);
        Map<Long, List<Role>> rolesByUser = loadRolesFor(found.getContent());
        List<AdminUserDtos.AdminUserView> items = found.getContent().stream()
                .map(user -> toView(user, rolesByUser.getOrDefault(user.getId(), List.of())))
                .toList();
        return PageResponse.of(
                items,
                found.getNumber(),
                found.getSize(),
                found.getTotalElements(),
                found.getTotalPages()
        );
    }

    @Transactional
    public AdminUserDtos.AdminUserView setEnabled(
            String username,
            Long userId,
            AdminUserDtos.EnabledUpdate request
    ) {
        User admin = currentAdmin(username);
        if (request == null || request.enabled() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "enabled: is required");
        }
        AuditAction action = request.enabled() ? AuditAction.USER_UNFREEZE : AuditAction.USER_FREEZE;
        try {
            String reason = optionalReason(request.reason());
            User target = lockTarget(userId);
            requireMutableTarget(admin, target);
            if (target.isEnabled() == request.enabled()) {
                return toView(target, loadRoles(target.getId()));
            }
            String before = target.isEnabled() ? "ENABLED" : "DISABLED";
            target.setEnabled(request.enabled());
            userRepository.saveAndFlush(target);
            String after = target.isEnabled() ? "ENABLED" : "DISABLED";
            auditService.record(
                    admin.getId(),
                    action,
                    AuditService.TARGET_USER,
                    target.getId(),
                    before,
                    after,
                    reason
            );
            return toView(target, loadRoles(target.getId()));
        } catch (BusinessException exception) {
            recordFailureQuietly(admin.getId(), action, userId, exception.getMessage());
            throw exception;
        }
    }

    @Transactional
    public AdminUserDtos.AdminUserView grantTeacher(
            String username,
            Long userId,
            AdminUserDtos.RoleChange request
    ) {
        User admin = currentAdmin(username);
        try {
            String reason = optionalReason(request == null ? null : request.reason());
            User target = lockTarget(userId);
            requireMutableTarget(admin, target);
            RoleEntity teacherRole = requireRole(Role.TEACHER);
            if (userRoleRepository.existsByUserIdAndRoleId(target.getId(), teacherRole.getId())) {
                return toView(target, loadRoles(target.getId()));
            }
            String before = roleStatus(loadRoles(target.getId()));
            userRoleRepository.saveAndFlush(UserRole.builder()
                    .userId(target.getId())
                    .roleId(teacherRole.getId())
                    .grantedBy(admin.getId())
                    .build());
            List<Role> afterRoles = loadRoles(target.getId());
            auditService.record(
                    admin.getId(),
                    AuditAction.TEACHER_GRANT,
                    AuditService.TARGET_USER,
                    target.getId(),
                    before,
                    roleStatus(afterRoles),
                    reason
            );
            return toView(target, afterRoles);
        } catch (BusinessException exception) {
            recordFailureQuietly(admin.getId(), AuditAction.TEACHER_GRANT, userId, exception.getMessage());
            throw exception;
        }
    }

    @Transactional
    public AdminUserDtos.AdminUserView revokeTeacher(
            String username,
            Long userId,
            AdminUserDtos.RoleChange request
    ) {
        User admin = currentAdmin(username);
        try {
            String reason = optionalReason(request == null ? null : request.reason());
            User target = lockTarget(userId);
            requireMutableTarget(admin, target);
            RoleEntity teacherRole = requireRole(Role.TEACHER);
            if (!userRoleRepository.existsByUserIdAndRoleId(target.getId(), teacherRole.getId())) {
                throw new BusinessException(
                        ErrorCode.USER_STATE_CONFLICT,
                        "User does not have the TEACHER role"
                );
            }
            if (courseRepository.existsByOwnerId(target.getId())) {
                throw new BusinessException(
                        ErrorCode.USER_STATE_CONFLICT,
                        "Cannot revoke TEACHER while the user still owns courses"
                );
            }
            String before = roleStatus(loadRoles(target.getId()));
            userRoleRepository.deleteByUserIdAndRoleId(target.getId(), teacherRole.getId());
            userRoleRepository.flush();
            List<Role> afterRoles = loadRoles(target.getId());
            auditService.record(
                    admin.getId(),
                    AuditAction.TEACHER_REVOKE,
                    AuditService.TARGET_USER,
                    target.getId(),
                    before,
                    roleStatus(afterRoles),
                    reason
            );
            return toView(target, afterRoles);
        } catch (BusinessException exception) {
            recordFailureQuietly(admin.getId(), AuditAction.TEACHER_REVOKE, userId, exception.getMessage());
            throw exception;
        }
    }

    private User currentAdmin(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
    }

    private User lockTarget(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "userId: must be positive");
        }
        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "User not found"));
    }

    private void requireMutableTarget(User admin, User target) {
        if (target.getId().equals(admin.getId())) {
            throw new BusinessException(
                    ErrorCode.USER_STATE_CONFLICT,
                    "Administrators cannot modify their own account"
            );
        }
        List<Role> roles = loadRoles(target.getId());
        if (target.getRole() == Role.ADMIN || roles.contains(Role.ADMIN)) {
            throw new BusinessException(
                    ErrorCode.USER_STATE_CONFLICT,
                    "ADMIN accounts cannot be modified"
            );
        }
    }

    private RoleEntity requireRole(Role role) {
        return roleRepository.findByName(role)
                .orElseThrow(() -> new IllegalStateException("Role is not seeded: " + role));
    }

    private List<Role> loadRoles(Long userId) {
        Set<Role> roles = new HashSet<>(userRoleRepository.findRoleNamesByUserId(userId));
        userRepository.findById(userId).ifPresent(user -> roles.add(user.getRole()));
        return roles.stream().sorted(Comparator.comparing(Enum::name)).toList();
    }

    private Map<Long, List<Role>> loadRolesFor(List<User> users) {
        Map<Long, Set<Role>> byUser = new HashMap<>();
        List<Long> ids = new ArrayList<>(users.size());
        for (User user : users) {
            ids.add(user.getId());
            Set<Role> roles = new LinkedHashSet<>();
            roles.add(user.getRole());
            byUser.put(user.getId(), roles);
        }
        if (!ids.isEmpty()) {
            for (Object[] pair : userRoleRepository.findRolePairsByUserIds(ids)) {
                Long userId = ((Number) pair[0]).longValue();
                Role role = (Role) pair[1];
                byUser.computeIfAbsent(userId, ignored -> new LinkedHashSet<>()).add(role);
            }
        }
        Map<Long, List<Role>> result = new HashMap<>();
        for (Map.Entry<Long, Set<Role>> entry : byUser.entrySet()) {
            result.put(
                    entry.getKey(),
                    entry.getValue().stream().sorted(Comparator.comparing(Enum::name)).toList()
            );
        }
        return result;
    }

    private AdminUserDtos.AdminUserView toView(User user, List<Role> roles) {
        return new AdminUserDtos.AdminUserView(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole(),
                roles,
                user.isEnabled(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }

    private String roleStatus(List<Role> roles) {
        return roles.stream()
                .map(Enum::name)
                .sorted()
                .reduce((left, right) -> left + "," + right)
                .orElse("");
    }

    private String optionalReason(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > MAX_REASON_LENGTH) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "reason: must be at most 500 characters"
            );
        }
        return trimmed;
    }

    private String keywordPattern(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_KEYWORD_LENGTH) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "keyword: must be at most 100 characters"
            );
        }
        String escaped = trimmed.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }

    private Boolean parseEnabledFilter(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(value)) {
            return true;
        }
        if ("false".equals(value)) {
            return false;
        }
        throw new BusinessException(ErrorCode.VALIDATION_ERROR, "enabled: must be true or false");
    }

    private Role parseRoleFilter(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Role.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "role: must be STUDENT, TEACHER or ADMIN"
            );
        }
    }

    private void recordFailureQuietly(Long operatorId, AuditAction action, Long targetId, String reason) {
        try {
            auditService.recordFailure(
                    operatorId,
                    action,
                    AuditService.TARGET_USER,
                    targetId,
                    null,
                    null,
                    reason
            );
        } catch (RuntimeException ignored) {
            // Never mask the original business error because a failure audit could not be stored.
        }
    }
}
