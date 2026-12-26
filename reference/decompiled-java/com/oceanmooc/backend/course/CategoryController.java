package com.oceanmooc.backend.course;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.course.dto.CategoryCreateRequest;
import com.oceanmooc.backend.course.dto.CategoryOrderRequest;
import com.oceanmooc.backend.course.dto.CategoryResponse;
import com.oceanmooc.backend.course.dto.CategoryUpdateRequest;
import com.oceanmooc.backend.course.dto.PageResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.Generated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/admin/categories"})
public class CategoryController {
   private final CategoryService categoryService;

   @GetMapping
   public ApiResponse<PageResponse<CategoryResponse>> list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
      return ApiResponse.<PageResponse<CategoryResponse>>ok(this.categoryService.list(page, size));
   }

   @PostMapping
   public ApiResponse<CategoryResponse> create(@RequestBody @Valid CategoryCreateRequest request) {
      return ApiResponse.<CategoryResponse>ok(this.categoryService.create(request));
   }

   @PatchMapping({"/{id}"})
   public ApiResponse<CategoryResponse> update(@PathVariable Long id, @RequestBody @Valid CategoryUpdateRequest request) {
      return ApiResponse.<CategoryResponse>ok(this.categoryService.update(id, request));
   }

   @PutMapping({"/order"})
   public ApiResponse<List<CategoryResponse>> reorder(@RequestBody @Valid CategoryOrderRequest request) {
      return ApiResponse.<List<CategoryResponse>>ok(this.categoryService.reorder(request));
   }

   @DeleteMapping({"/{id}"})
   public ApiResponse<Void> delete(@PathVariable Long id) {
      this.categoryService.delete(id);
      return ApiResponse.<Void>ok((Object)null);
   }

   @Generated
   public CategoryController(final CategoryService categoryService) {
      this.categoryService = categoryService;
   }
}
