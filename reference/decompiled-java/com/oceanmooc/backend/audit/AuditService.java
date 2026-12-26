package com.oceanmooc.backend.audit;

import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import java.time.Instant;
import lombok.Generated;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {
   public static final String TARGET_COURSE = "COURSE";
   public static final String TARGET_USER = "USER";
   private static final int MAX_REASON_LENGTH = 500;
   private final AuditLogRepository auditLogRepository;
   private final UserRepository userRepository;

   @Transactional(
      propagation = Propagation.MANDATORY
   )
   public AuditLog record(Long operatorId, AuditAction action, String targetType, Long targetId, String beforeStatus, String afterStatus, String reason) {
      return this.insert(operatorId, action, targetType, targetId, beforeStatus, afterStatus, AuditResult.SUCCESS, reason);
   }

   @Transactional(
      propagation = Propagation.REQUIRES_NEW
   )
   public AuditLog recordFailure(Long operatorId, AuditAction action, String targetType, Long targetId, String beforeStatus, String afterStatus, String reason) {
      return this.insert(operatorId, action, targetType, targetId, beforeStatus, afterStatus, AuditResult.FAILURE, reason);
   }

   @Transactional(
      propagation = Propagation.REQUIRES_NEW
   )
   public AuditLog recordFailureByUsername(String username, AuditAction action, String targetType, Long targetId, String reason) {
      User operator = (User)this.userRepository.findByUsername(username).orElse((Object)null);
      return operator == null ? null : this.insert(operator.getId(), action, targetType, targetId, (String)null, (String)null, AuditResult.FAILURE, reason);
   }

   private AuditLog insert(Long operatorId, AuditAction action, String targetType, Long targetId, String beforeStatus, String afterStatus, AuditResult result, String reason) {
      AuditLog log = AuditLog.builder().operatorId(operatorId).action(action).targetType(targetType).targetId(targetId).beforeStatus(beforeStatus).afterStatus(afterStatus).result(result).reason(this.truncateReason(reason)).createdAt(Instant.now()).build();
      return (AuditLog)this.auditLogRepository.saveAndFlush(log);
   }

   private String truncateReason(String reason) {
      if (reason == null) {
         return null;
      } else {
         String trimmed = reason.trim();
         if (trimmed.isEmpty()) {
            return null;
         } else {
            return trimmed.length() <= 500 ? trimmed : trimmed.substring(0, 500);
         }
      }
   }

   @Generated
   public AuditService(final AuditLogRepository auditLogRepository, final UserRepository userRepository) {
      this.auditLogRepository = auditLogRepository;
      this.userRepository = userRepository;
   }
}
