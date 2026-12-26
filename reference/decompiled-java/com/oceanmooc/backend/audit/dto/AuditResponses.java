package com.oceanmooc.backend.audit.dto;

import com.oceanmooc.backend.audit.AuditAction;
import com.oceanmooc.backend.audit.AuditResult;
import java.time.Instant;

public final class AuditResponses {
   private AuditResponses() {
   }

   public static record AuditLogView(Long id, Long operatorId, String operatorUsername, String operatorDisplayName, AuditAction action, String targetType, Long targetId, String beforeStatus, String afterStatus, AuditResult result, String reason, Instant createdAt) {
   }
}
