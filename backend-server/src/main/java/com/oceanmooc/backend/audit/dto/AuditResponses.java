package com.oceanmooc.backend.audit.dto;

import java.time.Instant;

import com.oceanmooc.backend.audit.AuditAction;
import com.oceanmooc.backend.audit.AuditResult;

public final class AuditResponses {

    private AuditResponses() {
    }

    public record AuditLogView(
            Long id,
            Long operatorId,
            String operatorUsername,
            String operatorDisplayName,
            AuditAction action,
            String targetType,
            Long targetId,
            String beforeStatus,
            String afterStatus,
            AuditResult result,
            String reason,
            Instant createdAt
    ) {
    }
}
