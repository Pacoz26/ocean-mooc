package com.oceanmooc.backend.course;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.course.dto.CourseResponses;
import com.oceanmooc.backend.course.dto.CourseReviewRequests;
import com.oceanmooc.backend.course.dto.CourseReviewResponses;
import jakarta.validation.Valid;
import java.util.List;
import lombok.Generated;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/teacher/courses/{courseId}"})
public class TeacherCourseReviewController {
   private final CourseReviewService courseReviewService;

   @PostMapping({"/submit"})
   public ApiResponse<CourseReviewResponses.SubmissionResult> submit(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestBody CourseReviewRequests.@Valid SubmitRequest request) {
      return ApiResponse.<CourseReviewResponses.SubmissionResult>ok(this.courseReviewService.submit(user.getUsername(), courseId, request));
   }

   @PostMapping({"/revise"})
   public ApiResponse<CourseResponses.Detail> revise(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestBody CourseReviewRequests.@Valid ReviseRequest request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseReviewService.revise(user.getUsername(), courseId, request));
   }

   @GetMapping({"/reviews"})
   public ApiResponse<List<CourseReviewResponses.Review>> reviews(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId) {
      return ApiResponse.<List<CourseReviewResponses.Review>>ok(this.courseReviewService.listReviews(user.getUsername(), courseId));
   }

   @Generated
   public TeacherCourseReviewController(final CourseReviewService courseReviewService) {
      this.courseReviewService = courseReviewService;
   }
}
