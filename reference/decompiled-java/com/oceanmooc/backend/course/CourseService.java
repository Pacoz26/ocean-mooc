package com.oceanmooc.backend.course;

import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.dto.CompletenessResponse;
import com.oceanmooc.backend.course.dto.CourseRequests;
import com.oceanmooc.backend.course.dto.CourseResponses;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.student.EnrollmentRepository;
import com.oceanmooc.backend.student.NoteRepository;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourseService {
   private final CourseRepository courseRepository;
   private final CategoryRepository categoryRepository;
   private final ChapterRepository chapterRepository;
   private final VideoRepository videoRepository;
   private final AttachmentRepository attachmentRepository;
   private final CourseReviewRepository courseReviewRepository;
   private final UserRepository userRepository;
   private final CourseCompletenessService completenessService;
   private final EnrollmentRepository enrollmentRepository;
   private final NoteRepository noteRepository;
   private final EntityManager entityManager;

   @Transactional(
      readOnly = true
   )
   public PageResponse<CourseResponses.Summary> list(String username, int page, int size) {
      CourseValidation.validatePage(page, size);
      User owner = this.currentUser(username);
      Pageable pageable = PageRequest.of(page, size, Sort.by(new Sort.Order[]{Order.desc("updatedAt"), Order.desc("id")}));
      Page<Course> result = this.courseRepository.findByOwnerId(owner.getId(), pageable);
      return PageResponse.<CourseResponses.Summary>of(result.getContent().stream().map(this::toSummary).toList(), result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
   }

   @Transactional
   public CourseResponses.Detail create(String username, CourseRequests.Create request) {
      User owner = this.currentUser(username);
      String courseName = CourseValidation.requireText(request.courseName(), "courseName", 120);
      String coverUrl = CourseValidation.optionalHttpUrl(request.coverUrl(), "coverUrl");
      String description = CourseValidation.optionalText(request.description(), "description", 2000);
      this.validateCategoryReference(request.categoryId());
      Course course = Course.builder().ownerId(owner.getId()).categoryId(request.categoryId()).courseName(courseName).coverUrl(coverUrl).description(description).status(CourseStatus.DRAFT).version(0L).everPublished(false).build();
      return this.toDetail((Course)this.courseRepository.saveAndFlush(course));
   }

   @Transactional(
      readOnly = true
   )
   public CourseResponses.Detail get(String username, Long courseId) {
      return this.toDetail(this.requireOwnedCourse(username, courseId));
   }

   @Transactional(
      readOnly = true
   )
   public CourseResponses.Detail preview(String username, Long courseId) {
      return this.toDetail(this.requireOwnedCourse(username, courseId));
   }

   @Transactional(
      readOnly = true
   )
   public CompletenessResponse completeness(String username, Long courseId) {
      return this.completenessService.validate(this.requireOwnedCourse(username, courseId));
   }

   @Transactional
   public CourseResponses.Detail update(String username, Long courseId, CourseRequests.Update request) {
      User owner = this.currentUser(username);
      Course course = this.requireOwnedCourseForUpdate(owner, courseId);
      this.requireDraft(course);
      this.checkVersion(course, request.version());
      String courseName = CourseValidation.requireText(request.courseName(), "courseName", 120);
      String coverUrl = CourseValidation.optionalHttpUrl(request.coverUrl(), "coverUrl");
      String description = CourseValidation.optionalText(request.description(), "description", 2000);
      this.validateCategoryReference(request.categoryId());
      course.setCourseName(courseName);
      course.setCoverUrl(coverUrl);
      course.setDescription(description);
      course.setCategoryId(request.categoryId());
      course.touch();
      return this.toDetail((Course)this.courseRepository.saveAndFlush(course));
   }

   @Transactional
   public void delete(String username, Long courseId, Long courseVersion) {
      User owner = this.currentUser(username);
      Course course = this.requireOwnedCourseForUpdate(owner, courseId);
      this.requireDraft(course);
      if (course.isEverPublished()) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "A course that has been published cannot be deleted");
      } else if (this.enrollmentRepository.existsByCourseId(courseId)) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "A course with enrollments cannot be deleted");
      } else if (this.noteRepository.existsByCourseId(courseId)) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "A course with notes cannot be deleted");
      } else {
         this.checkVersion(course, courseVersion);
         this.videoRepository.deleteByCourseId(courseId);
         this.attachmentRepository.deleteByCourseId(courseId);
         this.chapterRepository.deleteByCourseId(courseId);
         this.courseReviewRepository.deleteByCourseId(courseId);
         this.courseRepository.delete(course);
         this.courseRepository.flush();
      }
   }

   @Transactional
   public CourseResponses.Detail createChapter(String username, Long courseId, CourseRequests.ChapterRequest request) {
      OwnedCourse owned = this.requireEditableStructure(username, courseId, request.courseVersion());
      String title = CourseValidation.requireText(request.title(), "title", 120);
      List<Chapter> chapters = this.chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
      int nextOrder = chapters.stream().mapToInt(Chapter::getSortOrder).max().orElse(-1) + 1;
      this.chapterRepository.save(Chapter.builder().courseId(courseId).title(title).sortOrder(nextOrder).build());
      return this.flushCourseChange(owned.course());
   }

   @Transactional
   public CourseResponses.Detail updateChapter(String username, Long courseId, Long chapterId, CourseRequests.ChapterRequest request) {
      User owner = this.currentUser(username);
      Course course = this.requireOwnedCourseForUpdate(owner, courseId);
      this.requireDraft(course);
      this.checkVersion(course, request.courseVersion());
      Chapter chapter = this.requireChapter(courseId, chapterId);
      String title = CourseValidation.requireText(request.title(), "title", 120);
      chapter.setTitle(title);
      this.chapterRepository.save(chapter);
      return this.flushCourseChange(course);
   }

   @Transactional
   public CourseResponses.Detail deleteChapter(String username, Long courseId, Long chapterId, Long courseVersion) {
      OwnedCourse owned = this.requireEditableStructure(username, courseId, courseVersion);
      Chapter chapter = this.requireChapter(courseId, chapterId);
      this.videoRepository.deleteByChapterId(chapterId);
      this.attachmentRepository.deleteByChapterId(chapterId);
      this.chapterRepository.delete(chapter);
      return this.flushCourseChange(owned.course());
   }

   @Transactional
   public CourseResponses.Detail reorderChapters(String username, Long courseId, CourseRequests.OrderRequest request) {
      OwnedCourse owned = this.requireEditableStructure(username, courseId, request.courseVersion());
      List<Chapter> chapters = this.chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
      List<Long> existingIds = chapters.stream().map(Chapter::getId).toList();
      this.validateOrderIds(request.ids(), existingIds);
      int tempBase = chapters.stream().mapToInt(Chapter::getSortOrder).max().orElse(-1) + chapters.size() + 10;
      Instant now = Instant.now();

      for(int i = 0; i < request.ids().size(); ++i) {
         this.chapterRepository.updateSortOrder((Long)request.ids().get(i), courseId, tempBase + i, now);
      }

      for(int i = 0; i < request.ids().size(); ++i) {
         this.chapterRepository.updateSortOrder((Long)request.ids().get(i), courseId, i, now);
      }

      return this.flushAfterReorder(owned.course());
   }

   @Transactional
   public CourseResponses.Detail createVideo(String username, Long courseId, Long chapterId, CourseRequests.VideoRequest request) {
      OwnedChapter owned = this.requireEditableStructureForChapter(username, courseId, chapterId, request.courseVersion());
      String title = CourseValidation.requireText(request.title(), "title", 120);
      String url = CourseValidation.requireHttpUrl(request.url(), "url");
      this.requirePositiveDuration(request.durationSeconds());
      ResourceStatus status = request.resourceStatus() == null ? ResourceStatus.PENDING_CHECK : request.resourceStatus();
      List<Video> videos = this.videoRepository.findByChapterIdOrderBySortOrderAscIdAsc(chapterId);
      int nextOrder = videos.stream().mapToInt(Video::getSortOrder).max().orElse(-1) + 1;
      Instant now = Instant.now();
      Video video = Video.builder().chapterId(chapterId).title(title).url(url).durationSeconds(request.durationSeconds()).resourceStatus(status).resourceCheckedAt(request.resourceStatus() == null ? null : now).resourceCheckedBy(request.resourceStatus() == null ? null : owned.user().getId()).sortOrder(nextOrder).build();
      this.videoRepository.save(video);
      return this.flushCourseChange(owned.course());
   }

   @Transactional
   public CourseResponses.Detail updateVideo(String username, Long courseId, Long chapterId, Long videoId, CourseRequests.VideoRequest request) {
      User owner = this.currentUser(username);
      Course course = this.requireOwnedCourseForUpdate(owner, courseId);
      this.requireDraft(course);
      this.checkVersion(course, request.courseVersion());
      this.requireChapter(courseId, chapterId);
      Video video = (Video)this.videoRepository.findByIdAndChapterId(videoId, chapterId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
      String title = CourseValidation.requireText(request.title(), "title", 120);
      String url = CourseValidation.requireHttpUrl(request.url(), "url");
      this.requirePositiveDuration(request.durationSeconds());
      if (course.isEverPublished() && !video.getDurationSeconds().equals(request.durationSeconds())) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Video duration is frozen after first publication");
      } else if (course.isEverPublished() && video.getUrl().length() != url.length()) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Video URL length is frozen after first publication; replace only with a same-length URL");
      } else {
         video.setTitle(title);
         video.setUrl(url);
         video.setDurationSeconds(request.durationSeconds());
         if (request.resourceStatus() != null) {
            video.setResourceStatus(request.resourceStatus());
            video.setResourceCheckedAt(Instant.now());
            video.setResourceCheckedBy(owner.getId());
         }

         this.videoRepository.save(video);
         return this.flushCourseChange(course);
      }
   }

   @Transactional
   public CourseResponses.Detail deleteVideo(String username, Long courseId, Long chapterId, Long videoId, Long courseVersion) {
      OwnedChapter owned = this.requireEditableStructureForChapter(username, courseId, chapterId, courseVersion);
      Video video = (Video)this.videoRepository.findByIdAndChapterId(videoId, chapterId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
      this.videoRepository.delete(video);
      return this.flushCourseChange(owned.course());
   }

   @Transactional
   public CourseResponses.Detail reorderVideos(String username, Long courseId, Long chapterId, CourseRequests.OrderRequest request) {
      OwnedChapter owned = this.requireEditableStructureForChapter(username, courseId, chapterId, request.courseVersion());
      List<Video> videos = this.videoRepository.findByChapterIdOrderBySortOrderAscIdAsc(chapterId);
      this.validateOrderIds(request.ids(), videos.stream().map(Video::getId).toList());
      int tempBase = videos.stream().mapToInt(Video::getSortOrder).max().orElse(-1) + videos.size() + 10;
      Instant now = Instant.now();

      for(int i = 0; i < request.ids().size(); ++i) {
         this.videoRepository.updateSortOrder((Long)request.ids().get(i), chapterId, tempBase + i, now);
      }

      for(int i = 0; i < request.ids().size(); ++i) {
         this.videoRepository.updateSortOrder((Long)request.ids().get(i), chapterId, i, now);
      }

      return this.flushAfterReorder(owned.course());
   }

   @Transactional
   public CourseResponses.Detail createAttachment(String username, Long courseId, Long chapterId, CourseRequests.AttachmentRequest request) {
      OwnedChapter owned = this.requireEditableStructureForChapter(username, courseId, chapterId, request.courseVersion());
      String name = CourseValidation.requireText(request.name(), "name", 120);
      String url = CourseValidation.requireHttpUrl(request.url(), "url");
      ResourceStatus status = request.resourceStatus() == null ? ResourceStatus.PENDING_CHECK : request.resourceStatus();
      List<Attachment> attachments = this.attachmentRepository.findByChapterIdOrderBySortOrderAscIdAsc(chapterId);
      int nextOrder = attachments.stream().mapToInt(Attachment::getSortOrder).max().orElse(-1) + 1;
      Instant now = Instant.now();
      Attachment attachment = Attachment.builder().chapterId(chapterId).name(name).url(url).resourceStatus(status).resourceCheckedAt(request.resourceStatus() == null ? null : now).resourceCheckedBy(request.resourceStatus() == null ? null : owned.user().getId()).sortOrder(nextOrder).build();
      this.attachmentRepository.save(attachment);
      return this.flushCourseChange(owned.course());
   }

   @Transactional
   public CourseResponses.Detail updateAttachment(String username, Long courseId, Long chapterId, Long attachmentId, CourseRequests.AttachmentRequest request) {
      User owner = this.currentUser(username);
      Course course = this.requireOwnedCourseForUpdate(owner, courseId);
      this.requireDraft(course);
      this.checkVersion(course, request.courseVersion());
      this.requireChapter(courseId, chapterId);
      Attachment attachment = (Attachment)this.attachmentRepository.findByIdAndChapterId(attachmentId, chapterId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Attachment not found"));
      String name = CourseValidation.requireText(request.name(), "name", 120);
      String url = CourseValidation.requireHttpUrl(request.url(), "url");
      attachment.setName(name);
      attachment.setUrl(url);
      if (request.resourceStatus() != null) {
         attachment.setResourceStatus(request.resourceStatus());
         attachment.setResourceCheckedAt(Instant.now());
         attachment.setResourceCheckedBy(owner.getId());
      }

      this.attachmentRepository.save(attachment);
      return this.flushCourseChange(course);
   }

   @Transactional
   public CourseResponses.Detail deleteAttachment(String username, Long courseId, Long chapterId, Long attachmentId, Long courseVersion) {
      OwnedChapter owned = this.requireEditableStructureForChapter(username, courseId, chapterId, courseVersion);
      Attachment attachment = (Attachment)this.attachmentRepository.findByIdAndChapterId(attachmentId, chapterId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Attachment not found"));
      this.attachmentRepository.delete(attachment);
      return this.flushCourseChange(owned.course());
   }

   @Transactional
   public CourseResponses.Detail reorderAttachments(String username, Long courseId, Long chapterId, CourseRequests.OrderRequest request) {
      OwnedChapter owned = this.requireEditableStructureForChapter(username, courseId, chapterId, request.courseVersion());
      List<Attachment> attachments = this.attachmentRepository.findByChapterIdOrderBySortOrderAscIdAsc(chapterId);
      this.validateOrderIds(request.ids(), attachments.stream().map(Attachment::getId).toList());
      int tempBase = attachments.stream().mapToInt(Attachment::getSortOrder).max().orElse(-1) + attachments.size() + 10;
      Instant now = Instant.now();

      for(int i = 0; i < request.ids().size(); ++i) {
         this.attachmentRepository.updateSortOrder((Long)request.ids().get(i), chapterId, tempBase + i, now);
      }

      for(int i = 0; i < request.ids().size(); ++i) {
         this.attachmentRepository.updateSortOrder((Long)request.ids().get(i), chapterId, i, now);
      }

      return this.flushAfterReorder(owned.course());
   }

   private User currentUser(String username) {
      return (User)this.userRepository.findByUsername(username).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
   }

   private Course requireOwnedCourse(String username, Long courseId) {
      return this.requireOwnedCourse(this.currentUser(username), courseId);
   }

   private Course requireOwnedCourse(User owner, Long courseId) {
      return (Course)this.courseRepository.findByIdAndOwnerId(courseId, owner.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
   }

   private Course requireOwnedCourseForUpdate(User owner, Long courseId) {
      return (Course)this.courseRepository.findByIdAndOwnerIdForUpdate(courseId, owner.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
   }

   private Chapter requireChapter(Long courseId, Long chapterId) {
      return (Chapter)this.chapterRepository.findByIdAndCourseId(chapterId, courseId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Chapter not found"));
   }

   private OwnedCourse requireEditableStructure(String username, Long courseId, Long courseVersion) {
      User owner = this.currentUser(username);
      Course course = this.requireOwnedCourseForUpdate(owner, courseId);
      this.requireDraft(course);
      if (course.isStructureFrozen()) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Course structure is frozen after first publication");
      } else {
         this.checkVersion(course, courseVersion);
         return new OwnedCourse(owner, course);
      }
   }

   private OwnedChapter requireEditableStructureForChapter(String username, Long courseId, Long chapterId, Long courseVersion) {
      OwnedCourse owned = this.requireEditableStructure(username, courseId, courseVersion);
      Chapter chapter = this.requireChapter(courseId, chapterId);
      return new OwnedChapter(owned.user(), owned.course(), chapter);
   }

   private void requireDraft(Course course) {
      if (course.getStatus() != CourseStatus.DRAFT) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Only DRAFT courses can be edited");
      }
   }

   private void checkVersion(Course course, Long expectedVersion) {
      if (expectedVersion == null || !Objects.equals(course.getVersion(), expectedVersion)) {
         throw new BusinessException(ErrorCode.VERSION_CONFLICT, "Course version conflict");
      }
   }

   private void validateCategoryReference(Long categoryId) {
      if (categoryId != null && !this.categoryRepository.existsById(categoryId)) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "categoryId: category not found");
      }
   }

   private void requirePositiveDuration(Integer durationSeconds) {
      if (durationSeconds == null || durationSeconds <= 0) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "durationSeconds: must be positive");
      }
   }

   private void validateOrderIds(List<Long> requestedIds, List<Long> existingIds) {
      if (requestedIds != null && !requestedIds.isEmpty()) {
         Set<Long> requested = new HashSet();

         for(Long id : requestedIds) {
            if (id == null || !requested.add(id)) {
               throw new BusinessException(ErrorCode.BAD_REQUEST, "ids: duplicate or null id");
            }
         }

         Set<Long> existing = new HashSet(existingIds);
         if (!requested.equals(existing)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "ids: must contain exactly every sibling resource once");
         }
      } else {
         throw new BusinessException(ErrorCode.BAD_REQUEST, "ids: must not be empty");
      }
   }

   private CourseResponses.Detail flushCourseChange(Course course) {
      course.touch();
      this.courseRepository.saveAndFlush(course);
      return this.toDetail(course);
   }

   private CourseResponses.Detail flushAfterReorder(Course course) {
      this.entityManager.flush();
      this.entityManager.clear();
      Course reloaded = (Course)this.courseRepository.findById(course.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
      reloaded.touch();
      this.courseRepository.saveAndFlush(reloaded);
      return this.toDetail(reloaded);
   }

   private CourseResponses.Summary toSummary(Course course) {
      return new CourseResponses.Summary(course.getId(), course.getCourseName(), course.getCoverUrl(), course.getCategoryId(), course.getStatus(), course.getVersion(), course.isEverPublished(), course.getUpdatedAt());
   }

   CourseResponses.Detail toDetail(Course course) {
      return new CourseResponses.Detail(course.getId(), course.getCourseName(), course.getCoverUrl(), course.getDescription(), course.getCategoryId(), course.getStatus(), course.getVersion(), course.isEverPublished(), course.getFirstPublishedAt(), course.getCreatedAt(), course.getUpdatedAt(), this.loadChapters(course.getId()));
   }

   private List<CourseResponses.Chapter> loadChapters(Long courseId) {
      List<Chapter> chapters = this.chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
      if (chapters.isEmpty()) {
         return List.of();
      } else {
         List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
         Map<Long, List<CourseResponses.Video>> videosByChapter = new LinkedHashMap();

         for(Video video : this.videoRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds)) {
            ((List)videosByChapter.computeIfAbsent(video.getChapterId(), (ignored) -> new ArrayList())).add(this.toVideoResponse(video));
         }

         Map<Long, List<CourseResponses.Attachment>> attachmentsByChapter = new LinkedHashMap();

         for(Attachment attachment : this.attachmentRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds)) {
            ((List)attachmentsByChapter.computeIfAbsent(attachment.getChapterId(), (ignored) -> new ArrayList())).add(this.toAttachmentResponse(attachment));
         }

         return chapters.stream().map((chapter) -> new CourseResponses.Chapter(chapter.getId(), chapter.getTitle(), chapter.getSortOrder(), (List)videosByChapter.getOrDefault(chapter.getId(), List.of()), (List)attachmentsByChapter.getOrDefault(chapter.getId(), List.of()))).toList();
      }
   }

   private CourseResponses.Video toVideoResponse(Video video) {
      return new CourseResponses.Video(video.getId(), video.getChapterId(), video.getTitle(), video.getUrl(), video.getDurationSeconds(), video.getResourceStatus(), video.getResourceCheckedAt(), video.getResourceCheckedBy(), video.getSortOrder());
   }

   private CourseResponses.Attachment toAttachmentResponse(Attachment attachment) {
      return new CourseResponses.Attachment(attachment.getId(), attachment.getChapterId(), attachment.getName(), attachment.getUrl(), attachment.getResourceStatus(), attachment.getResourceCheckedAt(), attachment.getResourceCheckedBy(), attachment.getSortOrder());
   }

   @Generated
   public CourseService(final CourseRepository courseRepository, final CategoryRepository categoryRepository, final ChapterRepository chapterRepository, final VideoRepository videoRepository, final AttachmentRepository attachmentRepository, final CourseReviewRepository courseReviewRepository, final UserRepository userRepository, final CourseCompletenessService completenessService, final EnrollmentRepository enrollmentRepository, final NoteRepository noteRepository, final EntityManager entityManager) {
      this.courseRepository = courseRepository;
      this.categoryRepository = categoryRepository;
      this.chapterRepository = chapterRepository;
      this.videoRepository = videoRepository;
      this.attachmentRepository = attachmentRepository;
      this.courseReviewRepository = courseReviewRepository;
      this.userRepository = userRepository;
      this.completenessService = completenessService;
      this.enrollmentRepository = enrollmentRepository;
      this.noteRepository = noteRepository;
      this.entityManager = entityManager;
   }

   private static record OwnedCourse(User user, Course course) {
   }

   private static record OwnedChapter(User user, Course course, Chapter chapter) {
   }
}
