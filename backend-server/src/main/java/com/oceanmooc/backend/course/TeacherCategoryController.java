package com.oceanmooc.backend.course;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.course.dto.CategoryResponse;
import com.oceanmooc.backend.course.dto.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * B-J: teachers need the admin-maintained enabled category list when editing
 * a course. Disabled categories stay hidden and cannot be newly selected.
 */
@RestController
@RequestMapping("/api/v1/teacher/categories")
@RequiredArgsConstructor
public class TeacherCategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public ApiResponse<PageResponse<CategoryResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size
    ) {
        return ApiResponse.ok(categoryService.listEnabled(page, size));
    }
}
