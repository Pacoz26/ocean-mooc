package com.oceanmooc.backend.course;

import java.util.List;
import java.util.function.Supplier;

import com.oceanmooc.backend.audit.AuditAction;
import com.oceanmooc.backend.audit.AuditService;
import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.course.dto.CourseReviewRequests;
import com.oceanmooc.backend.course.dto.CourseReviewResponses;
import com.oceanmooc.backend.course.dto.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/courses")
@RequiredArgsConstructor
public class AdminCourseReviewController {

    private final CourseReviewService courseReviewService;
    private final AuditService auditService;

    @GetMapping
    public ApiResponse<PageResponse<CourseReviewResponses.AdminCourseSummary>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(courseReviewService.listAdminCourses(status, page, size));
    }

    @GetMapping("/{courseId}")
    public ApiResponse<CourseReviewResponses.AdminCourseDetail> detail(
            @PathVariable Long courseId
    ) {
        return ApiResponse.ok(courseReviewService.getAdminCourse(courseId));
    }

    @GetMapping("/{courseId}/reviews")
    public ApiResponse<List<CourseReviewResponses.Review>> reviews(
            @PathVariable Long courseId
    ) {
        return ApiResponse.ok(courseReviewService.listAdminReviews(courseId));
    }

    @PostMapping("/{courseId}/approve")
    public ApiResponse<CourseReviewResponses.AdminDecisionResult> approve(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @Valid @RequestBody CourseReviewRequests.DecisionRequest request
    ) {
        return withFailureAudit(
                user.getUsername(),
                AuditAction.APPROVE,
                courseId,
                () -> courseReviewService.approve(user.getUsername(), courseId, request)
        );
    }

    @PostMapping("/{courseId}/reject")
    public ApiResponse<CourseReviewResponses.AdminDecisionResult> reject(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @Valid @RequestBody CourseReviewRequests.DecisionRequest request
    ) {
        return withFailureAudit(
                user.getUsername(),
                AuditAction.REJECT,
                courseId,
                () -> courseReviewService.reject(user.getUsername(), courseId, request)
        );
    }

    @PostMapping("/{courseId}/offline")
    public ApiResponse<CourseReviewResponses.AdminDecisionResult> offline(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @Valid @RequestBody CourseReviewRequests.OfflineRequest request
    ) {
        return withFailureAudit(
                user.getUsername(),
                AuditAction.OFFLINE,
                courseId,
                () -> courseReviewService.offline(user.getUsername(), courseId, request)
        );
    }

    private <T> ApiResponse<T> withFailureAudit(
            String username,
            AuditAction action,
            Long courseId,
            Supplier<T> operation
    ) {
        try {
            return ApiResponse.ok(operation.get());
        } catch (BusinessException exception) {
            try {
                auditService.recordFailureByUsername(
                        username,
                        action,
                        AuditService.TARGET_COURSE,
                        courseId,
                        exception.getMessage()
                );
            } catch (RuntimeException ignored) {
                // Never mask the original business error because a failure audit could not be stored.
            }
            throw exception;
        }
    }
}
