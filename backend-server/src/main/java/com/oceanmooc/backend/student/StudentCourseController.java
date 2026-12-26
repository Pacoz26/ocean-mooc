package com.oceanmooc.backend.student;

import java.util.List;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.student.dto.StudentCourseResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/student")
@RequiredArgsConstructor
public class StudentCourseController {

    private final StudentCourseService studentCourseService;

    @GetMapping("/categories")
    public ApiResponse<List<StudentCourseResponses.Category>> categories(
            @AuthenticationPrincipal UserDetails user
    ) {
        return ApiResponse.ok(studentCourseService.listCategories(user.getUsername()));
    }

    @GetMapping("/courses")
    public ApiResponse<PageResponse<StudentCourseResponses.Summary>> courses(
            @AuthenticationPrincipal UserDetails user,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(studentCourseService.listCourses(
                user.getUsername(),
                keyword,
                categoryId,
                sort,
                page,
                size
        ));
    }

    @GetMapping("/courses/{courseId}")
    public ApiResponse<StudentCourseResponses.Detail> course(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId
    ) {
        return ApiResponse.ok(studentCourseService.getCourse(user.getUsername(), courseId));
    }

    @PostMapping("/courses/{courseId}/enrollment")
    public ApiResponse<StudentCourseResponses.EnrollmentResult> enroll(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId
    ) {
        return ApiResponse.ok(studentCourseService.enroll(user.getUsername(), courseId));
    }

    @GetMapping("/enrollments")
    public ApiResponse<PageResponse<StudentCourseResponses.MyCourse>> myCourses(
            @AuthenticationPrincipal UserDetails user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(studentCourseService.listMyCourses(
                user.getUsername(),
                page,
                size
        ));
    }

    @GetMapping("/videos/{videoId}")
    public ApiResponse<StudentCourseResponses.VideoAccess> video(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long videoId
    ) {
        return ApiResponse.ok(studentCourseService.getVideo(user.getUsername(), videoId));
    }

    @GetMapping("/courses/{courseId}/attachments")
    public ApiResponse<List<StudentCourseResponses.AttachmentAccess>> attachments(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long courseId
    ) {
        return ApiResponse.ok(studentCourseService.listAttachments(
                user.getUsername(),
                courseId
        ));
    }
}
