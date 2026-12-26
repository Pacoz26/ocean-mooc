package com.oceanmooc.backend.student;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.student.dto.ProgressRequests;
import com.oceanmooc.backend.student.dto.ProgressResponses;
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
@RequestMapping({"/api/v1/student"})
public class StudentLearningController {
   private final StudentLearningService learningService;

   @PostMapping({"/learning-sessions"})
   public ApiResponse<ProgressResponses.SessionView> createSession(@AuthenticationPrincipal UserDetails user, @RequestBody ProgressRequests.SessionCreate request) {
      return ApiResponse.<ProgressResponses.SessionView>ok(this.learningService.createSession(user.getUsername(), request));
   }

   @PostMapping({"/progress-events"})
   public ApiResponse<ProgressResponses.EventReceipt> submitEvent(@AuthenticationPrincipal UserDetails user, @RequestBody ProgressRequests.EventCreate request) {
      return ApiResponse.<ProgressResponses.EventReceipt>ok(this.learningService.submitEvent(user.getUsername(), request));
   }

   @GetMapping({"/learning-sessions/{sessionId}/events/{sequence}"})
   public ApiResponse<ProgressResponses.EventReceipt> getEvent(@AuthenticationPrincipal UserDetails user, @PathVariable Long sessionId, @PathVariable int sequence) {
      return ApiResponse.<ProgressResponses.EventReceipt>ok(this.learningService.getEvent(user.getUsername(), sessionId, sequence));
   }

   @GetMapping({"/courses/{courseId}/progress"})
   public ApiResponse<ProgressResponses.CourseProgressView> getCourseProgress(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId) {
      return ApiResponse.<ProgressResponses.CourseProgressView>ok(this.learningService.getCourseProgress(user.getUsername(), courseId));
   }

   @Generated
   public StudentLearningController(final StudentLearningService learningService) {
      this.learningService = learningService;
   }
}
