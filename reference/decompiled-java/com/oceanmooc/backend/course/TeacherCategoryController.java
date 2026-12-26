package com.oceanmooc.backend.course;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.course.dto.CategoryResponse;
import com.oceanmooc.backend.course.dto.PageResponse;
import lombok.Generated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/teacher/categories"})
public class TeacherCategoryController {
   private final CategoryService categoryService;

   @GetMapping
   public ApiResponse<PageResponse<CategoryResponse>> list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size) {
      return ApiResponse.<PageResponse<CategoryResponse>>ok(this.categoryService.listEnabled(page, size));
   }

   @Generated
   public TeacherCategoryController(final CategoryService categoryService) {
      this.categoryService = categoryService;
   }
}
