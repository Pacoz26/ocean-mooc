package com.oceanmooc.backend.quiz;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.quiz.dto.QuizRequests;
import com.oceanmooc.backend.quiz.dto.QuizResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teacher")
@RequiredArgsConstructor
public class TeacherQuizController {

    private final TeacherQuizService quizService;

    @GetMapping("/courses/{courseId}/chapters/{chapterId}/quiz")
    public ApiResponse<QuizResponses.TeacherQuizView> getQuiz(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @PathVariable Long chapterId
    ) {
        return ApiResponse.ok(quizService.getQuiz(user.getUsername(), courseId, chapterId));
    }

    @PutMapping("/courses/{courseId}/chapters/{chapterId}/quiz")
    public ApiResponse<QuizResponses.TeacherQuizView> saveQuiz(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @PathVariable Long chapterId,
            @RequestBody QuizRequests.QuizSave request
    ) {
        return ApiResponse.ok(quizService.saveQuiz(user.getUsername(), courseId, chapterId, request));
    }

    @GetMapping("/courses/{courseId}/submissions")
    public ApiResponse<PageResponse<QuizResponses.SubmissionSummary>> listSubmissions(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @RequestParam(required = false) Long chapterId,
            @RequestParam(required = false) Long quizId,
            @RequestParam(required = false) Long studentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(quizService.listSubmissions(
                user.getUsername(),
                courseId,
                chapterId,
                quizId,
                studentId,
                page,
                size
        ));
    }

    @GetMapping("/courses/{courseId}/submissions/{submissionId}")
    public ApiResponse<QuizResponses.SubmissionResult> getSubmissionDetail(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @PathVariable Long submissionId
    ) {
        return ApiResponse.ok(quizService.getSubmissionDetail(
                user.getUsername(),
                courseId,
                submissionId
        ));
    }
}
