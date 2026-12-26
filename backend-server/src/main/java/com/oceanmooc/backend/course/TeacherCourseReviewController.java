package com.oceanmooc.backend.course;

import java.util.List;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.course.dto.CourseResponses;
import com.oceanmooc.backend.course.dto.CourseReviewRequests;
import com.oceanmooc.backend.course.dto.CourseReviewResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teacher/courses/{courseId}")
@RequiredArgsConstructor
public class TeacherCourseReviewController {

    private final CourseReviewService courseReviewService;

    @PostMapping("/submit")
    public ApiResponse<CourseReviewResponses.SubmissionResult> submit(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @Valid @RequestBody CourseReviewRequests.SubmitRequest request
    ) {
        return ApiResponse.ok(courseReviewService.submit(user.getUsername(), courseId, request));
    }

    @PostMapping("/revise")
    public ApiResponse<CourseResponses.Detail> revise(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId,
            @Valid @RequestBody CourseReviewRequests.ReviseRequest request
    ) {
        return ApiResponse.ok(courseReviewService.revise(user.getUsername(), courseId, request));
    }

    @GetMapping("/reviews")
    public ApiResponse<List<CourseReviewResponses.Review>> reviews(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId
    ) {
        return ApiResponse.ok(courseReviewService.listReviews(user.getUsername(), courseId));
    }
}
