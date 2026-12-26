package com.oceanmooc.backend.course;

import com.oceanmooc.backend.audit.AuditAction;
import com.oceanmooc.backend.audit.AuditService;
import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.course.dto.CourseReviewRequests;
import com.oceanmooc.backend.course.dto.CourseReviewResponses;
import com.oceanmooc.backend.course.dto.PageResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.function.Supplier;
import lombok.Generated;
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
@RequestMapping({"/api/v1/admin/courses"})
public class AdminCourseReviewController {
   private final CourseReviewService courseReviewService;
   private final AuditService auditService;

   @GetMapping
   public ApiResponse<PageResponse<CourseReviewResponses.AdminCourseSummary>> list(@RequestParam(required = false) String status, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
      return ApiResponse.<PageResponse<CourseReviewResponses.AdminCourseSummary>>ok(this.courseReviewService.listAdminCourses(status, page, size));
   }

   @GetMapping({"/{courseId}"})
   public ApiResponse<CourseReviewResponses.AdminCourseDetail> detail(@PathVariable Long courseId) {
      return ApiResponse.<CourseReviewResponses.AdminCourseDetail>ok(this.courseReviewService.getAdminCourse(courseId));
   }

   @GetMapping({"/{courseId}/reviews"})
   public ApiResponse<List<CourseReviewResponses.Review>> reviews(@PathVariable Long courseId) {
      return ApiResponse.<List<CourseReviewResponses.Review>>ok(this.courseReviewService.listAdminReviews(courseId));
   }

   @PostMapping({"/{courseId}/approve"})
   public ApiResponse<CourseReviewResponses.AdminDecisionResult> approve(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestBody CourseReviewRequests.@Valid DecisionRequest request) {
      return this.<CourseReviewResponses.AdminDecisionResult>withFailureAudit(user.getUsername(), AuditAction.APPROVE, courseId, () -> this.courseReviewService.approve(user.getUsername(), courseId, request));
   }

   @PostMapping({"/{courseId}/reject"})
   public ApiResponse<CourseReviewResponses.AdminDecisionResult> reject(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestBody CourseReviewRequests.@Valid DecisionRequest request) {
      return this.<CourseReviewResponses.AdminDecisionResult>withFailureAudit(user.getUsername(), AuditAction.REJECT, courseId, () -> this.courseReviewService.reject(user.getUsername(), courseId, request));
   }

   @PostMapping({"/{courseId}/offline"})
   public ApiResponse<CourseReviewResponses.AdminDecisionResult> offline(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestBody CourseReviewRequests.@Valid OfflineRequest request) {
      return this.<CourseReviewResponses.AdminDecisionResult>withFailureAudit(user.getUsername(), AuditAction.OFFLINE, courseId, () -> this.courseReviewService.offline(user.getUsername(), courseId, request));
   }

   private <T> ApiResponse<T> withFailureAudit(String username, AuditAction action, Long courseId, Supplier<T> operation) {
      try {
         return ApiResponse.<T>ok(operation.get());
      } catch (BusinessException var8) {
         BusinessException exception = var8;

         try {
            this.auditService.recordFailureByUsername(username, action, "COURSE", courseId, exception.getMessage());
         } catch (RuntimeException var7) {
         }

         throw var8;
      }
   }

   @Generated
   public AdminCourseReviewController(final CourseReviewService courseReviewService, final AuditService auditService) {
      this.courseReviewService = courseReviewService;
      this.auditService = auditService;
   }
}
