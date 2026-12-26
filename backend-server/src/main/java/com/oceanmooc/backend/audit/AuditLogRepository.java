package com.oceanmooc.backend.audit;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AuditLogRepository
        extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {

    List<AuditLog> findByTargetTypeAndTargetIdOrderByIdAsc(String targetType, Long targetId);

    long countByTargetTypeAndTargetIdAndActionAndAfterStatus(
            String targetType,
            Long targetId,
            AuditAction action,
            String afterStatus
    );
}
