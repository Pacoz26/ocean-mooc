package com.oceanmooc.backend.audit;

import java.time.Instant;

import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditService {

    public static final String TARGET_COURSE = "COURSE";
    public static final String TARGET_USER = "USER";
    private static final int MAX_REASON_LENGTH = 500;

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    /**
     * Joins the caller's transaction so a successful business change can never
     * commit without its audit row, and a failed audit write rolls it back.
     * Only identifiers, statuses and the reviewer reason are persisted; course
     * content, tokens, passwords and note bodies are never passed here.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public AuditLog record(
            Long operatorId,
            AuditAction action,
            String targetType,
            Long targetId,
            String beforeStatus,
            String afterStatus,
            String reason
    ) {
        return insert(
                operatorId,
                action,
                targetType,
                targetId,
                beforeStatus,
                afterStatus,
                AuditResult.SUCCESS,
                reason
        );
    }

    /**
     * Sensitive-operation failures are written in an independent transaction so an
     * outer business rollback cannot erase the failure trace. Callers must catch
     * audit failures so the original business error is still returned.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AuditLog recordFailure(
            Long operatorId,
            AuditAction action,
            String targetType,
            Long targetId,
            String beforeStatus,
            String afterStatus,
            String reason
    ) {
        return insert(
                operatorId,
                action,
                targetType,
                targetId,
                beforeStatus,
                afterStatus,
                AuditResult.FAILURE,
                reason
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AuditLog recordFailureByUsername(
            String username,
            AuditAction action,
            String targetType,
            Long targetId,
            String reason
    ) {
        User operator = userRepository.findByUsername(username).orElse(null);
        if (operator == null) {
            return null;
        }
        return insert(
                operator.getId(),
                action,
                targetType,
                targetId,
                null,
                null,
                AuditResult.FAILURE,
                reason
        );
    }

    private AuditLog insert(
            Long operatorId,
            AuditAction action,
            String targetType,
            Long targetId,
            String beforeStatus,
            String afterStatus,
            AuditResult result,
            String reason
    ) {
        AuditLog log = AuditLog.builder()
                .operatorId(operatorId)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .beforeStatus(beforeStatus)
                .afterStatus(afterStatus)
                .result(result)
                .reason(truncateReason(reason))
                .createdAt(Instant.now())
                .build();
        return auditLogRepository.saveAndFlush(log);
    }

    private String truncateReason(String reason) {
        if (reason == null) {
            return null;
        }
        String trimmed = reason.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() <= MAX_REASON_LENGTH
                ? trimmed
                : trimmed.substring(0, MAX_REASON_LENGTH);
    }
}
