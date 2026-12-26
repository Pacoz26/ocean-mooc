package com.oceanmooc.backend.course;

import com.oceanmooc.backend.common.ApiResponse;
import com.oceanmooc.backend.course.dto.CompletenessResponse;
import com.oceanmooc.backend.course.dto.CourseRequests;
import com.oceanmooc.backend.course.dto.CourseResponses;
import com.oceanmooc.backend.course.dto.PageResponse;
import jakarta.validation.Valid;
import lombok.Generated;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/teacher/courses"})
public class CourseController {
   private final CourseService courseService;

   @GetMapping
   public ApiResponse<PageResponse<CourseResponses.Summary>> list(@AuthenticationPrincipal UserDetails user, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
      return ApiResponse.<PageResponse<CourseResponses.Summary>>ok(this.courseService.list(user.getUsername(), page, size));
   }

   @PostMapping
   public ApiResponse<CourseResponses.Detail> create(@AuthenticationPrincipal UserDetails user, @RequestBody CourseRequests.@Valid Create request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.create(user.getUsername(), request));
   }

   @GetMapping({"/{courseId}"})
   public ApiResponse<CourseResponses.Detail> get(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.get(user.getUsername(), courseId));
   }

   @GetMapping({"/{courseId}/preview"})
   public ApiResponse<CourseResponses.Detail> preview(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.preview(user.getUsername(), courseId));
   }

   @GetMapping({"/{courseId}/completeness"})
   public ApiResponse<CompletenessResponse> completeness(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId) {
      return ApiResponse.<CompletenessResponse>ok(this.courseService.completeness(user.getUsername(), courseId));
   }

   @PutMapping({"/{courseId}"})
   public ApiResponse<CourseResponses.Detail> update(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestBody CourseRequests.@Valid Update request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.update(user.getUsername(), courseId, request));
   }

   @DeleteMapping({"/{courseId}"})
   public ApiResponse<Void> delete(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestParam Long courseVersion) {
      this.courseService.delete(user.getUsername(), courseId, courseVersion);
      return ApiResponse.<Void>ok((Object)null);
   }

   @PostMapping({"/{courseId}/chapters"})
   public ApiResponse<CourseResponses.Detail> createChapter(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestBody CourseRequests.@Valid ChapterRequest request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.createChapter(user.getUsername(), courseId, request));
   }

   @PutMapping({"/{courseId}/chapters/order"})
   public ApiResponse<CourseResponses.Detail> reorderChapters(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @RequestBody CourseRequests.@Valid OrderRequest request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.reorderChapters(user.getUsername(), courseId, request));
   }

   @PutMapping({"/{courseId}/chapters/{chapterId}"})
   public ApiResponse<CourseResponses.Detail> updateChapter(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @PathVariable Long chapterId, @RequestBody CourseRequests.@Valid ChapterRequest request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.updateChapter(user.getUsername(), courseId, chapterId, request));
   }

   @DeleteMapping({"/{courseId}/chapters/{chapterId}"})
   public ApiResponse<CourseResponses.Detail> deleteChapter(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @PathVariable Long chapterId, @RequestParam Long courseVersion) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.deleteChapter(user.getUsername(), courseId, chapterId, courseVersion));
   }

   @PostMapping({"/{courseId}/chapters/{chapterId}/videos"})
   public ApiResponse<CourseResponses.Detail> createVideo(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @PathVariable Long chapterId, @RequestBody CourseRequests.@Valid VideoRequest request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.createVideo(user.getUsername(), courseId, chapterId, request));
   }

   @PutMapping({"/{courseId}/chapters/{chapterId}/videos/order"})
   public ApiResponse<CourseResponses.Detail> reorderVideos(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @PathVariable Long chapterId, @RequestBody CourseRequests.@Valid OrderRequest request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.reorderVideos(user.getUsername(), courseId, chapterId, request));
   }

   @PutMapping({"/{courseId}/chapters/{chapterId}/videos/{videoId}"})
   public ApiResponse<CourseResponses.Detail> updateVideo(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @PathVariable Long chapterId, @PathVariable Long videoId, @RequestBody CourseRequests.@Valid VideoRequest request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.updateVideo(user.getUsername(), courseId, chapterId, videoId, request));
   }

   @DeleteMapping({"/{courseId}/chapters/{chapterId}/videos/{videoId}"})
   public ApiResponse<CourseResponses.Detail> deleteVideo(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @PathVariable Long chapterId, @PathVariable Long videoId, @RequestParam Long courseVersion) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.deleteVideo(user.getUsername(), courseId, chapterId, videoId, courseVersion));
   }

   @PostMapping({"/{courseId}/chapters/{chapterId}/attachments"})
   public ApiResponse<CourseResponses.Detail> createAttachment(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @PathVariable Long chapterId, @RequestBody CourseRequests.@Valid AttachmentRequest request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.createAttachment(user.getUsername(), courseId, chapterId, request));
   }

   @PutMapping({"/{courseId}/chapters/{chapterId}/attachments/order"})
   public ApiResponse<CourseResponses.Detail> reorderAttachments(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @PathVariable Long chapterId, @RequestBody CourseRequests.@Valid OrderRequest request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.reorderAttachments(user.getUsername(), courseId, chapterId, request));
   }

   @PutMapping({"/{courseId}/chapters/{chapterId}/attachments/{attachmentId}"})
   public ApiResponse<CourseResponses.Detail> updateAttachment(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @PathVariable Long chapterId, @PathVariable Long attachmentId, @RequestBody CourseRequests.@Valid AttachmentRequest request) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.updateAttachment(user.getUsername(), courseId, chapterId, attachmentId, request));
   }

   @DeleteMapping({"/{courseId}/chapters/{chapterId}/attachments/{attachmentId}"})
   public ApiResponse<CourseResponses.Detail> deleteAttachment(@AuthenticationPrincipal UserDetails user, @PathVariable Long courseId, @PathVariable Long chapterId, @PathVariable Long attachmentId, @RequestParam Long courseVersion) {
      return ApiResponse.<CourseResponses.Detail>ok(this.courseService.deleteAttachment(user.getUsername(), courseId, chapterId, attachmentId, courseVersion));
   }

   @Generated
   public CourseController(final CourseService courseService) {
      this.courseService = courseService;
   }
}
