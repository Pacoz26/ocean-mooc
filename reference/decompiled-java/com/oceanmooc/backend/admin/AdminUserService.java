package com.oceanmooc.backend.admin;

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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserService {
   private static final int MAX_KEYWORD_LENGTH = 100;
   private static final int MAX_REASON_LENGTH = 500;
   private final UserRepository userRepository;
   private final UserRoleRepository userRoleRepository;
   private final RoleRepository roleRepository;
   private final CourseRepository courseRepository;
   private final AuditService auditService;

   @Transactional(
      readOnly = true
   )
   public PageResponse<AdminUserDtos.AdminUserView> list(String username, String keyword, String role, String enabled, int page, int size) {
      this.currentAdmin(username);
      if (page >= 0 && size >= 1 && size <= 100) {
         String pattern = this.keywordPattern(keyword);
         Boolean enabledFilter = this.parseEnabledFilter(enabled);
         Role roleFilter = this.parseRoleFilter(role);
         Pageable pageable = PageRequest.of(page, size);
         Page<User> found = this.userRepository.searchAdmin(pattern, enabledFilter, roleFilter, pageable);
         Map<Long, List<Role>> rolesByUser = this.loadRolesFor(found.getContent());
         List<AdminUserDtos.AdminUserView> items = found.getContent().stream().map((user) -> this.toView(user, (List)rolesByUser.getOrDefault(user.getId(), List.of()))).toList();
         return PageResponse.<AdminUserDtos.AdminUserView>of(items, found.getNumber(), found.getSize(), found.getTotalElements(), found.getTotalPages());
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "page must be >= 0 and size must be between 1 and 100");
      }
   }

   @Transactional
   public AdminUserDtos.AdminUserView setEnabled(String username, Long userId, AdminUserDtos.EnabledUpdate request) {
      User admin = this.currentAdmin(username);
      if (request != null && request.enabled() != null) {
         AuditAction action = request.enabled() ? AuditAction.USER_UNFREEZE : AuditAction.USER_FREEZE;

         try {
            String reason = this.optionalReason(request.reason());
            User target = this.lockTarget(userId);
            this.requireMutableTarget(admin, target);
            if (target.isEnabled() == request.enabled()) {
               return this.toView(target, this.loadRoles(target.getId()));
            } else {
               String before = target.isEnabled() ? "ENABLED" : "DISABLED";
               target.setEnabled(request.enabled());
               this.userRepository.saveAndFlush(target);
               String after = target.isEnabled() ? "ENABLED" : "DISABLED";
               this.auditService.record(admin.getId(), action, "USER", target.getId(), before, after, reason);
               return this.toView(target, this.loadRoles(target.getId()));
            }
         } catch (BusinessException exception) {
            this.recordFailureQuietly(admin.getId(), action, userId, exception.getMessage());
            throw exception;
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "enabled: is required");
      }
   }

   @Transactional
   public AdminUserDtos.AdminUserView grantTeacher(String username, Long userId, AdminUserDtos.RoleChange request) {
      User admin = this.currentAdmin(username);

      try {
         String reason = this.optionalReason(request == null ? null : request.reason());
         User target = this.lockTarget(userId);
         this.requireMutableTarget(admin, target);
         RoleEntity teacherRole = this.requireRole(Role.TEACHER);
         if (this.userRoleRepository.existsByUserIdAndRoleId(target.getId(), teacherRole.getId())) {
            return this.toView(target, this.loadRoles(target.getId()));
         } else {
            String before = this.roleStatus(this.loadRoles(target.getId()));
            this.userRoleRepository.saveAndFlush(UserRole.builder().userId(target.getId()).roleId(teacherRole.getId()).grantedBy(admin.getId()).build());
            List<Role> afterRoles = this.loadRoles(target.getId());
            this.auditService.record(admin.getId(), AuditAction.TEACHER_GRANT, "USER", target.getId(), before, this.roleStatus(afterRoles), reason);
            return this.toView(target, afterRoles);
         }
      } catch (BusinessException exception) {
         this.recordFailureQuietly(admin.getId(), AuditAction.TEACHER_GRANT, userId, exception.getMessage());
         throw exception;
      }
   }

   @Transactional
   public AdminUserDtos.AdminUserView revokeTeacher(String username, Long userId, AdminUserDtos.RoleChange request) {
      User admin = this.currentAdmin(username);

      try {
         String reason = this.optionalReason(request == null ? null : request.reason());
         User target = this.lockTarget(userId);
         this.requireMutableTarget(admin, target);
         RoleEntity teacherRole = this.requireRole(Role.TEACHER);
         if (!this.userRoleRepository.existsByUserIdAndRoleId(target.getId(), teacherRole.getId())) {
            throw new BusinessException(ErrorCode.USER_STATE_CONFLICT, "User does not have the TEACHER role");
         } else if (this.courseRepository.existsByOwnerId(target.getId())) {
            throw new BusinessException(ErrorCode.USER_STATE_CONFLICT, "Cannot revoke TEACHER while the user still owns courses");
         } else {
            String before = this.roleStatus(this.loadRoles(target.getId()));
            this.userRoleRepository.deleteByUserIdAndRoleId(target.getId(), teacherRole.getId());
            this.userRoleRepository.flush();
            List<Role> afterRoles = this.loadRoles(target.getId());
            this.auditService.record(admin.getId(), AuditAction.TEACHER_REVOKE, "USER", target.getId(), before, this.roleStatus(afterRoles), reason);
            return this.toView(target, afterRoles);
         }
      } catch (BusinessException exception) {
         this.recordFailureQuietly(admin.getId(), AuditAction.TEACHER_REVOKE, userId, exception.getMessage());
         throw exception;
      }
   }

   private User currentAdmin(String username) {
      return (User)this.userRepository.findByUsername(username).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
   }

   private User lockTarget(Long userId) {
      if (userId != null && userId > 0L) {
         return (User)this.userRepository.findByIdForUpdate(userId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "User not found"));
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "userId: must be positive");
      }
   }

   private void requireMutableTarget(User admin, User target) {
      if (target.getId().equals(admin.getId())) {
         throw new BusinessException(ErrorCode.USER_STATE_CONFLICT, "Administrators cannot modify their own account");
      } else {
         List<Role> roles = this.loadRoles(target.getId());
         if (target.getRole() == Role.ADMIN || roles.contains(Role.ADMIN)) {
            throw new BusinessException(ErrorCode.USER_STATE_CONFLICT, "ADMIN accounts cannot be modified");
         }
      }
   }

   private RoleEntity requireRole(Role role) {
      return (RoleEntity)this.roleRepository.findByName(role).orElseThrow(() -> new IllegalStateException("Role is not seeded: " + String.valueOf(role)));
   }

   private List<Role> loadRoles(Long userId) {
      Set<Role> roles = new HashSet(this.userRoleRepository.findRoleNamesByUserId(userId));
      this.userRepository.findById(userId).ifPresent((user) -> roles.add(user.getRole()));
      return roles.stream().sorted(Comparator.comparing(Enum::name)).toList();
   }

   private Map<Long, List<Role>> loadRolesFor(List<User> users) {
      Map<Long, Set<Role>> byUser = new HashMap();
      List<Long> ids = new ArrayList(users.size());

      for(User user : users) {
         ids.add(user.getId());
         Set<Role> roles = new LinkedHashSet();
         roles.add(user.getRole());
         byUser.put(user.getId(), roles);
      }

      if (!ids.isEmpty()) {
         for(Object[] pair : this.userRoleRepository.findRolePairsByUserIds(ids)) {
            Long userId = ((Number)pair[0]).longValue();
            Role role = (Role)pair[1];
            ((Set)byUser.computeIfAbsent(userId, (ignored) -> new LinkedHashSet())).add(role);
         }
      }

      Map<Long, List<Role>> result = new HashMap();

      for(Map.Entry<Long, Set<Role>> entry : byUser.entrySet()) {
         result.put((Long)entry.getKey(), ((Set)entry.getValue()).stream().sorted(Comparator.comparing(Enum::name)).toList());
      }

      return result;
   }

   private AdminUserDtos.AdminUserView toView(User user, List<Role> roles) {
      return new AdminUserDtos.AdminUserView(user.getId(), user.getUsername(), user.getEmail(), user.getDisplayName(), user.getRole(), roles, user.isEnabled(), user.getCreatedAt(), user.getUpdatedAt());
   }

   private String roleStatus(List<Role> roles) {
      return (String)roles.stream().map(Enum::name).sorted().reduce((left, right) -> left + "," + right).orElse("");
   }

   private String optionalReason(String raw) {
      if (raw == null) {
         return null;
      } else {
         String trimmed = raw.trim();
         if (trimmed.isEmpty()) {
            return null;
         } else if (trimmed.length() > 500) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "reason: must be at most 500 characters");
         } else {
            return trimmed;
         }
      }
   }

   private String keywordPattern(String raw) {
      if (raw != null && !raw.isBlank()) {
         String trimmed = raw.trim();
         if (trimmed.length() > 100) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "keyword: must be at most 100 characters");
         } else {
            String escaped = trimmed.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
            return "%" + escaped + "%";
         }
      } else {
         return null;
      }
   }

   private Boolean parseEnabledFilter(String raw) {
      if (raw != null && !raw.isBlank()) {
         String value = raw.trim().toLowerCase(Locale.ROOT);
         if ("true".equals(value)) {
            return true;
         } else if ("false".equals(value)) {
            return false;
         } else {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "enabled: must be true or false");
         }
      } else {
         return null;
      }
   }

   private Role parseRoleFilter(String raw) {
      if (raw != null && !raw.isBlank()) {
         try {
            return Role.valueOf(raw.trim().toUpperCase(Locale.ROOT));
         } catch (IllegalArgumentException var3) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "role: must be STUDENT, TEACHER or ADMIN");
         }
      } else {
         return null;
      }
   }

   private void recordFailureQuietly(Long operatorId, AuditAction action, Long targetId, String reason) {
      try {
         this.auditService.recordFailure(operatorId, action, "USER", targetId, (String)null, (String)null, reason);
      } catch (RuntimeException var6) {
      }

   }

   @Generated
   public AdminUserService(final UserRepository userRepository, final UserRoleRepository userRoleRepository, final RoleRepository roleRepository, final CourseRepository courseRepository, final AuditService auditService) {
      this.userRepository = userRepository;
      this.userRoleRepository = userRoleRepository;
      this.roleRepository = roleRepository;
      this.courseRepository = courseRepository;
      this.auditService = auditService;
   }
}
