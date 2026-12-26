package com.oceanmooc.backend.audit;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.oceanmooc.backend.audit.dto.AuditResponses;
import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditQueryService {

    private static final int MAX_TARGET_TYPE_LENGTH = 30;

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<AuditResponses.AuditLogView> search(
            String operatorId,
            String action,
            String result,
            String targetType,
            String targetId,
            String from,
            String to,
            int page,
            int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "page must be >= 0 and size must be between 1 and 100"
            );
        }
        Long operator = parseOptionalPositive(operatorId, "operatorId");
        Long target = parseOptionalPositive(targetId, "targetId");
        AuditAction parsedAction = parseAction(action);
        AuditResult parsedResult = parseResult(result);
        String normalizedTargetType = normalizeTargetType(targetType);
        Instant fromInstant = parseInstant(from, "from");
        Instant toInstant = parseInstant(to, "to");
        if (fromInstant != null && toInstant != null && !fromInstant.isBefore(toInstant)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "from must be earlier than to"
            );
        }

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

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );
        Page<AuditLog> found = auditLogRepository.findAll(spec, pageable);
        Set<Long> operatorIds = found.getContent().stream()
                .map(AuditLog::getOperatorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, User> operators = new HashMap<>();
        if (!operatorIds.isEmpty()) {
            for (User user : userRepository.findAllById(operatorIds)) {
                operators.put(user.getId(), user);
            }
        }
        List<AuditResponses.AuditLogView> items = found.getContent().stream()
                .map(log -> {
                    User operatorUser = operators.get(log.getOperatorId());
                    return new AuditResponses.AuditLogView(
                            log.getId(),
                            log.getOperatorId(),
                            operatorUser == null ? null : operatorUser.getUsername(),
                            operatorUser == null ? null : operatorUser.getDisplayName(),
                            log.getAction(),
                            log.getTargetType(),
                            log.getTargetId(),
                            log.getBeforeStatus(),
                            log.getAfterStatus(),
                            log.getResult(),
                            log.getReason(),
                            log.getCreatedAt()
                    );
                })
                .toList();
        return PageResponse.of(
                items,
                found.getNumber(),
                found.getSize(),
                found.getTotalElements(),
                found.getTotalPages()
        );
    }

    private Long parseOptionalPositive(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            long value = Long.parseLong(raw.trim());
            if (value <= 0) {
                throw new NumberFormatException("non-positive");
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be a positive integer");
        }
    }

    private AuditAction parseAction(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return AuditAction.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "action: invalid audit action");
        }
    }

    private AuditResult parseResult(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return AuditResult.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "result: must be SUCCESS or FAILURE");
        }
    }

    private String normalizeTargetType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        if (trimmed.length() > MAX_TARGET_TYPE_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "targetType: must be at most 30 characters");
        }
        return trimmed;
    }

    private Instant parseInstant(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(raw.trim());
        } catch (DateTimeParseException exception) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    field + ": must be an ISO-8601 UTC instant"
            );
        }
    }
}
