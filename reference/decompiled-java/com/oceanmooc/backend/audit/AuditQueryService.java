package com.oceanmooc.backend.audit;

import com.oceanmooc.backend.audit.dto.AuditResponses;
import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Order;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditQueryService {
   private static final int MAX_TARGET_TYPE_LENGTH = 30;
   private final AuditLogRepository auditLogRepository;
   private final UserRepository userRepository;

   @Transactional(
      readOnly = true
   )
   public PageResponse<AuditResponses.AuditLogView> search(String operatorId, String action, String result, String targetType, String targetId, String from, String to, int page, int size) {
      if (page >= 0 && size >= 1 && size <= 100) {
         Long operator = this.parseOptionalPositive(operatorId, "operatorId");
         Long target = this.parseOptionalPositive(targetId, "targetId");
         AuditAction parsedAction = this.parseAction(action);
         AuditResult parsedResult = this.parseResult(result);
         String normalizedTargetType = this.normalizeTargetType(targetType);
         Instant fromInstant = this.parseInstant(from, "from");
         Instant toInstant = this.parseInstant(to, "to");
         if (fromInstant != null && toInstant != null && !fromInstant.isBefore(toInstant)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "from must be earlier than to");
         } else {
            Specification<AuditLog> spec = (root, query, cb) -> cb.conjunction();
            if (operator != null) {
               spec = spec.and((root, query, cb) -> cb.equal(root.get("operatorId"), operator));
            }

            if (parsedAction != null) {
               spec = spec.and((root, query, cb) -> cb.equal(root.get("action"), parsedAction));
            }

            if (parsedResult != null) {
               spec = spec.and((root, query, cb) -> cb.equal(root.get("result"), parsedResult));
            }

            if (normalizedTargetType != null) {
               spec = spec.and((root, query, cb) -> cb.equal(root.get("targetType"), normalizedTargetType));
            }

            if (target != null) {
               spec = spec.and((root, query, cb) -> cb.equal(root.get("targetId"), target));
            }

            if (fromInstant != null) {
               spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), fromInstant));
            }

            if (toInstant != null) {
               spec = spec.and((root, query, cb) -> cb.lessThan(root.get("createdAt"), toInstant));
            }

            Pageable pageable = PageRequest.of(page, size, Sort.by(new Sort.Order[]{Order.desc("createdAt"), Order.desc("id")}));
            Page<AuditLog> found = this.auditLogRepository.findAll(spec, pageable);
            Set<Long> operatorIds = (Set)found.getContent().stream().map(AuditLog::getOperatorId).filter(Objects::nonNull).collect(Collectors.toSet());
            Map<Long, User> operators = new HashMap();
            if (!operatorIds.isEmpty()) {
               for(User user : this.userRepository.findAllById(operatorIds)) {
                  operators.put(user.getId(), user);
               }
            }

            List<AuditResponses.AuditLogView> items = found.getContent().stream().map((log) -> {
               User operatorUser = (User)operators.get(log.getOperatorId());
               return new AuditResponses.AuditLogView(log.getId(), log.getOperatorId(), operatorUser == null ? null : operatorUser.getUsername(), operatorUser == null ? null : operatorUser.getDisplayName(), log.getAction(), log.getTargetType(), log.getTargetId(), log.getBeforeStatus(), log.getAfterStatus(), log.getResult(), log.getReason(), log.getCreatedAt());
            }).toList();
            return PageResponse.<AuditResponses.AuditLogView>of(items, found.getNumber(), found.getSize(), found.getTotalElements(), found.getTotalPages());
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "page must be >= 0 and size must be between 1 and 100");
      }
   }

   private Long parseOptionalPositive(String raw, String field) {
      if (raw != null && !raw.isBlank()) {
         try {
            long value = Long.parseLong(raw.trim());
            if (value <= 0L) {
               throw new NumberFormatException("non-positive");
            } else {
               return value;
            }
         } catch (NumberFormatException var5) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be a positive integer");
         }
      } else {
         return null;
      }
   }

   private AuditAction parseAction(String raw) {
      if (raw != null && !raw.isBlank()) {
         try {
            return AuditAction.valueOf(raw.trim().toUpperCase(Locale.ROOT));
         } catch (IllegalArgumentException var3) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "action: invalid audit action");
         }
      } else {
         return null;
      }
   }

   private AuditResult parseResult(String raw) {
      if (raw != null && !raw.isBlank()) {
         try {
            return AuditResult.valueOf(raw.trim().toUpperCase(Locale.ROOT));
         } catch (IllegalArgumentException var3) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "result: must be SUCCESS or FAILURE");
         }
      } else {
         return null;
      }
   }

   private String normalizeTargetType(String raw) {
      if (raw != null && !raw.isBlank()) {
         String trimmed = raw.trim().toUpperCase(Locale.ROOT);
         if (trimmed.length() > 30) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "targetType: must be at most 30 characters");
         } else {
            return trimmed;
         }
      } else {
         return null;
      }
   }

   private Instant parseInstant(String raw, String field) {
      if (raw != null && !raw.isBlank()) {
         try {
            return Instant.parse(raw.trim());
         } catch (DateTimeParseException var4) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be an ISO-8601 UTC instant");
         }
      } else {
         return null;
      }
   }

   @Generated
   public AuditQueryService(final AuditLogRepository auditLogRepository, final UserRepository userRepository) {
      this.auditLogRepository = auditLogRepository;
      this.userRepository = userRepository;
   }
}
