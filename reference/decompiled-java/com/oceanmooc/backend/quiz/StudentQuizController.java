package com.oceanmooc.backend.quiz;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.quiz.dto.QuizRequests;
import com.oceanmooc.backend.quiz.dto.QuizResponses;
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
@RequestMapping({"/api/v1/student"})
public class StudentQuizController {
   private final StudentQuizService quizService;

   @GetMapping({"/quizzes/{quizId}"})
   public ApiResponse<QuizResponses.StudentQuizView> getQuiz(@AuthenticationPrincipal UserDetails user, @PathVariable Long quizId) {
      return ApiResponse.<QuizResponses.StudentQuizView>ok(this.quizService.getQuiz(user.getUsername(), quizId));
   }

   @PostMapping({"/quizzes/{quizId}/submissions"})
   public ApiResponse<QuizResponses.SubmissionResult> submit(@AuthenticationPrincipal UserDetails user, @PathVariable Long quizId, @RequestBody QuizRequests.SubmissionCreate request) {
      return ApiResponse.<QuizResponses.SubmissionResult>ok(this.quizService.submit(user.getUsername(), quizId, request));
   }

   @GetMapping({"/submissions"})
   public ApiResponse<PageResponse<QuizResponses.SubmissionSummary>> listOwnSubmissions(@AuthenticationPrincipal UserDetails user, @RequestParam(required = false) Long courseId, @RequestParam(required = false) Long quizId, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
      return ApiResponse.<PageResponse<QuizResponses.SubmissionSummary>>ok(this.quizService.listOwnSubmissions(user.getUsername(), courseId, quizId, page, size));
   }

   @GetMapping({"/submissions/by-request/{requestId}"})
   public ApiResponse<QuizResponses.SubmissionResult> getByRequest(@AuthenticationPrincipal UserDetails user, @PathVariable String requestId) {
      return ApiResponse.<QuizResponses.SubmissionResult>ok(this.quizService.getByRequest(user.getUsername(), requestId));
   }

   @GetMapping({"/submissions/{submissionId}"})
   public ApiResponse<QuizResponses.SubmissionResult> getOwnSubmission(@AuthenticationPrincipal UserDetails user, @PathVariable Long submissionId) {
      return ApiResponse.<QuizResponses.SubmissionResult>ok(this.quizService.getOwnSubmission(user.getUsername(), submissionId));
   }

   @Generated
   public StudentQuizController(final StudentQuizService quizService) {
      this.quizService = quizService;
   }
}
