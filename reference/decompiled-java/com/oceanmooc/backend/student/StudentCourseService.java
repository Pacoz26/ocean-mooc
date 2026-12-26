package com.oceanmooc.backend.student;

import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.Attachment;
import com.oceanmooc.backend.course.AttachmentRepository;
import com.oceanmooc.backend.course.Category;
import com.oceanmooc.backend.course.CategoryRepository;
import com.oceanmooc.backend.course.Chapter;
import com.oceanmooc.backend.course.ChapterRepository;
import com.oceanmooc.backend.course.Course;
import com.oceanmooc.backend.course.CourseRepository;
import com.oceanmooc.backend.course.CourseStatus;
import com.oceanmooc.backend.course.Video;
import com.oceanmooc.backend.course.VideoRepository;
import com.oceanmooc.backend.course.dto.PageResponse;
import com.oceanmooc.backend.quiz.Quiz;
import com.oceanmooc.backend.quiz.QuizRepository;
import com.oceanmooc.backend.student.dto.StudentCourseResponses;
import com.oceanmooc.backend.user.User;
import com.oceanmooc.backend.user.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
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
public class StudentCourseService {
   private static final int MAX_KEYWORD_LENGTH = 100;
   private final CourseRepository courseRepository;
   private final CategoryRepository categoryRepository;
   private final ChapterRepository chapterRepository;
   private final VideoRepository videoRepository;
   private final AttachmentRepository attachmentRepository;
   private final EnrollmentRepository enrollmentRepository;
   private final UserRepository userRepository;
   private final QuizRepository quizRepository;

   @Transactional(
      readOnly = true
   )
   public List<StudentCourseResponses.Category> listCategories(String username) {
      this.currentUser(username);
      List<Category> enabled = this.categoryRepository.findByEnabledTrueOrderBySortOrderAscIdAsc();
      Map<Long, Category> byId = new LinkedHashMap();

      for(Category category : enabled) {
         byId.put(category.getId(), category);
      }

      List<StudentCourseResponses.Category> result = new ArrayList();

      for(Category root : enabled) {
         if (root.getParentId() == null) {
            result.add(this.toCategory(root));

            for(Category child : enabled) {
               if (root.getId().equals(child.getParentId())) {
                  result.add(this.toCategory(child));
               }
            }
         }
      }

      return result;
   }

   @Transactional(
      readOnly = true
   )
   public PageResponse<StudentCourseResponses.Summary> listCourses(String username, String keyword, Long categoryId, String sort, int page, int size) {
      User student = this.currentUser(username);
      this.validatePage(page, size);
      if (categoryId != null && categoryId <= 0L) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "categoryId: must be positive");
      } else {
         String pattern = this.keywordPattern(keyword);
         String normalizedSort = this.normalizeSort(sort);
         Pageable pageable = PageRequest.of(page, size);
         Page<Course> result = "latest".equals(normalizedSort) ? this.courseRepository.searchPublishedByLatest(CourseStatus.PUBLISHED, categoryId, pattern, pageable) : this.courseRepository.searchPublishedByPopularity(CourseStatus.PUBLISHED, categoryId, pattern, pageable);
         List<Course> courses = result.getContent();
         Map<Long, User> teachers = this.loadTeachers(courses);
         Map<Long, Category> categories = this.loadCategories(courses);
         Map<Long, Long> counts = this.loadEnrollmentCounts(courses);
         Set<Long> enrolled = this.loadEnrolledCourseIds(student.getId(), courses);
         List<StudentCourseResponses.Summary> items = courses.stream().map((course) -> this.toSummary(course, (User)teachers.get(course.getOwnerId()), (Category)categories.get(course.getCategoryId()), enrolled.contains(course.getId()), (Long)counts.getOrDefault(course.getId(), 0L))).toList();
         return PageResponse.<StudentCourseResponses.Summary>of(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
      }
   }

   @Transactional(
      readOnly = true
   )
   public StudentCourseResponses.Detail getCourse(String username, Long courseId) {
      User student = this.currentUser(username);
      Course course = this.requirePublishedCourse(courseId);
      return this.toDetail(course, student);
   }

   @Transactional
   public StudentCourseResponses.EnrollmentResult enroll(String username, Long courseId) {
      User student = this.currentUser(username);
      Course course = (Course)this.courseRepository.findByIdForUpdate(courseId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
      if (course.getStatus() != CourseStatus.PUBLISHED) {
         throw new BusinessException(ErrorCode.NOT_FOUND, "Course not available");
      } else {
         Optional<Enrollment> existing = this.enrollmentRepository.findByStudentIdAndCourseId(student.getId(), courseId);
         if (existing.isPresent()) {
            return this.toEnrollmentResult((Enrollment)existing.get());
         } else {
            Enrollment saved = (Enrollment)this.enrollmentRepository.saveAndFlush(Enrollment.builder().studentId(student.getId()).courseId(courseId).joinedAt(Instant.now().truncatedTo(ChronoUnit.MICROS)).build());
            return this.toEnrollmentResult(saved);
         }
      }
   }

   @Transactional(
      readOnly = true
   )
   public PageResponse<StudentCourseResponses.MyCourse> listMyCourses(String username, int page, int size) {
      User student = this.currentUser(username);
      this.validatePage(page, size);
      Pageable pageable = PageRequest.of(page, size, Sort.by(new Sort.Order[]{Order.desc("joinedAt"), Order.desc("id")}));
      Page<Enrollment> result = this.enrollmentRepository.findByStudentId(student.getId(), pageable);
      List<Long> courseIds = result.getContent().stream().map(Enrollment::getCourseId).toList();
      Map<Long, Course> courses = new HashMap();
      if (!courseIds.isEmpty()) {
         for(Course course : this.courseRepository.findAllById(courseIds)) {
            courses.put(course.getId(), course);
         }
      }

      Map<Long, User> teachers = this.loadTeachers(courses.values());
      Map<Long, Category> categories = this.loadCategories(courses.values());
      List<StudentCourseResponses.MyCourse> items = new ArrayList();

      for(Enrollment enrollment : result.getContent()) {
         Course course = (Course)courses.get(enrollment.getCourseId());
         if (course != null) {
            User teacher = (User)teachers.get(course.getOwnerId());
            Category category = (Category)categories.get(course.getCategoryId());
            items.add(new StudentCourseResponses.MyCourse(course.getId(), course.getCourseName(), teacher == null ? null : teacher.getDisplayName(), course.getCategoryId(), category == null ? null : category.getName(), course.getCoverUrl(), course.getStatus(), course.getStatus() == CourseStatus.PUBLISHED, enrollment.getJoinedAt()));
         }
      }

      return PageResponse.<StudentCourseResponses.MyCourse>of(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
   }

   @Transactional(
      readOnly = true
   )
   public StudentCourseResponses.VideoAccess getVideo(String username, Long videoId) {
      User student = this.currentUser(username);
      Video video = (Video)this.videoRepository.findById(videoId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
      Chapter chapter = (Chapter)this.chapterRepository.findById(video.getChapterId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
      Course course = (Course)this.courseRepository.findById(chapter.getCourseId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
      if (course.getStatus() != CourseStatus.PUBLISHED) {
         throw new BusinessException(ErrorCode.NOT_FOUND, "Video not available");
      } else {
         this.requireEnrollment(student.getId(), course.getId());
         return new StudentCourseResponses.VideoAccess(video.getId(), chapter.getId(), course.getId(), chapter.getTitle(), course.getCourseName(), video.getTitle(), video.getUrl(), video.getDurationSeconds(), video.getResourceStatus());
      }
   }

   @Transactional(
      readOnly = true
   )
   public List<StudentCourseResponses.AttachmentAccess> listAttachments(String username, Long courseId) {
      User student = this.currentUser(username);
      Course course = this.requirePublishedCourse(courseId);
      this.requireEnrollment(student.getId(), course.getId());
      List<Chapter> chapters = this.chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
      if (chapters.isEmpty()) {
         return List.of();
      } else {
         Map<Long, String> chapterTitles = new LinkedHashMap();
         chapters.forEach((chapterx) -> chapterTitles.put(chapterx.getId(), chapterx.getTitle()));
         Map<Long, List<Attachment>> byChapter = new HashMap();

         for(Attachment attachment : this.attachmentRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterTitles.keySet())) {
            ((List)byChapter.computeIfAbsent(attachment.getChapterId(), (ignored) -> new ArrayList())).add(attachment);
         }

         List<StudentCourseResponses.AttachmentAccess> result = new ArrayList();

         for(Chapter chapter : chapters) {
            for(Attachment attachment : (List)byChapter.getOrDefault(chapter.getId(), List.of())) {
               result.add(new StudentCourseResponses.AttachmentAccess(attachment.getId(), chapter.getId(), chapter.getTitle(), attachment.getName(), attachment.getUrl(), attachment.getResourceStatus(), attachment.getSortOrder()));
            }
         }

         return result;
      }
   }

   private User currentUser(String username) {
      return (User)this.userRepository.findByUsername(username).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
   }

   private Course requirePublishedCourse(Long courseId) {
      return (Course)this.courseRepository.findByIdAndStatus(courseId, CourseStatus.PUBLISHED).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not available"));
   }

   private void requireEnrollment(Long studentId, Long courseId) {
      if (!this.enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
         throw new BusinessException(ErrorCode.ENROLLMENT_REQUIRED, "Enrollment required to access course resources");
      }
   }

   private StudentCourseResponses.Detail toDetail(Course course, User student) {
      List<Chapter> chapters = this.chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(course.getId());
      List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
      Map<Long, List<StudentCourseResponses.VideoOutline>> byChapter = new LinkedHashMap();
      Map<Long, Long> quizByChapter = new HashMap();

      for(Quiz quiz : this.quizRepository.findByCourseId(course.getId())) {
         quizByChapter.put(quiz.getChapterId(), quiz.getId());
      }

      int videoCount = 0;
      int totalDuration = 0;
      if (!chapterIds.isEmpty()) {
         List<Video> videos = this.videoRepository.findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds);
         videoCount = videos.size();

         for(Video video : videos) {
            totalDuration += video.getDurationSeconds();
            ((List)byChapter.computeIfAbsent(video.getChapterId(), (ignored) -> new ArrayList())).add(new StudentCourseResponses.VideoOutline(video.getId(), video.getTitle(), video.getDurationSeconds(), video.getSortOrder()));
         }
      }

      List<StudentCourseResponses.Chapter> outline = chapters.stream().map((chapter) -> new StudentCourseResponses.Chapter(chapter.getId(), chapter.getTitle(), chapter.getSortOrder(), (List)byChapter.getOrDefault(chapter.getId(), List.of()), (Long)quizByChapter.get(chapter.getId()))).toList();
      User teacher = (User)this.userRepository.findById(course.getOwnerId()).orElse((Object)null);
      Category category = course.getCategoryId() == null ? null : (Category)this.categoryRepository.findById(course.getCategoryId()).orElse((Object)null);
      return new StudentCourseResponses.Detail(course.getId(), course.getCourseName(), teacher == null ? null : teacher.getDisplayName(), teacher == null ? null : teacher.getUsername(), course.getCategoryId(), category == null ? null : category.getName(), course.getCoverUrl(), course.getDescription(), this.enrollmentRepository.existsByStudentIdAndCourseId(student.getId(), course.getId()), this.enrollmentRepository.countByCourseId(course.getId()), course.getFirstPublishedAt(), chapters.size(), videoCount, totalDuration, outline);
   }

   private StudentCourseResponses.Summary toSummary(Course course, User teacher, Category category, boolean enrolled, long enrolledCount) {
      return new StudentCourseResponses.Summary(course.getId(), course.getCourseName(), teacher == null ? null : teacher.getDisplayName(), teacher == null ? null : teacher.getUsername(), course.getCategoryId(), category == null ? null : category.getName(), course.getCoverUrl(), enrolled, enrolledCount, course.getFirstPublishedAt());
   }

   private StudentCourseResponses.Category toCategory(Category category) {
      return new StudentCourseResponses.Category(category.getId(), category.getName(), category.getParentId(), category.getSortOrder());
   }

   private StudentCourseResponses.EnrollmentResult toEnrollmentResult(Enrollment enrollment) {
      return new StudentCourseResponses.EnrollmentResult(enrollment.getId(), enrollment.getStudentId(), enrollment.getCourseId(), enrollment.getJoinedAt());
   }

   private Map<Long, User> loadTeachers(Collection<Course> courses) {
      Set<Long> ownerIds = new HashSet();

      for(Course course : courses) {
         ownerIds.add(course.getOwnerId());
      }

      if (ownerIds.isEmpty()) {
         return Map.of();
      } else {
         Map<Long, User> result = new HashMap();

         for(User user : this.userRepository.findAllById(ownerIds)) {
            result.put(user.getId(), user);
         }

         return result;
      }
   }

   private Map<Long, Category> loadCategories(Collection<Course> courses) {
      Set<Long> categoryIds = new HashSet();

      for(Course course : courses) {
         if (course.getCategoryId() != null) {
            categoryIds.add(course.getCategoryId());
         }
      }

      if (categoryIds.isEmpty()) {
         return Map.of();
      } else {
         Map<Long, Category> result = new HashMap();

         for(Category category : this.categoryRepository.findAllById(categoryIds)) {
            result.put(category.getId(), category);
         }

         return result;
      }
   }

   private Map<Long, Long> loadEnrollmentCounts(Collection<Course> courses) {
      if (courses.isEmpty()) {
         return Map.of();
      } else {
         List<Long> ids = courses.stream().map(Course::getId).toList();
         Map<Long, Long> result = new HashMap();

         for(Object[] row : this.enrollmentRepository.countByCourseIds(ids)) {
            result.put((Long)row[0], ((Number)row[1]).longValue());
         }

         return result;
      }
   }

   private Set<Long> loadEnrolledCourseIds(Long studentId, Collection<Course> courses) {
      if (courses.isEmpty()) {
         return Set.of();
      } else {
         List<Long> ids = courses.stream().map(Course::getId).toList();
         return new HashSet(this.enrollmentRepository.findEnrolledCourseIds(studentId, ids));
      }
   }

   private void validatePage(int page, int size) {
      if (page < 0) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "page: must be >= 0");
      } else if (size < 1 || size > 100) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "size: must be between 1 and 100");
      }
   }

   private String normalizeSort(String sort) {
      if (sort != null && !sort.isBlank()) {
         String normalized = sort.trim().toLowerCase(Locale.ROOT);
         if (!normalized.equals("popular") && !normalized.equals("latest")) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sort: must be popular or latest");
         } else {
            return normalized;
         }
      } else {
         return "popular";
      }
   }

   private String keywordPattern(String keyword) {
      if (keyword != null && !keyword.isBlank()) {
         String trimmed = keyword.trim();
         if (trimmed.length() > 100) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "keyword: must be at most 100 characters");
         } else {
            String escaped = trimmed.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
            return "%" + escaped + "%";
         }
      } else {
         return null;
      }
   }

   @Generated
   public StudentCourseService(final CourseRepository courseRepository, final CategoryRepository categoryRepository, final ChapterRepository chapterRepository, final VideoRepository videoRepository, final AttachmentRepository attachmentRepository, final EnrollmentRepository enrollmentRepository, final UserRepository userRepository, final QuizRepository quizRepository) {
      this.courseRepository = courseRepository;
      this.categoryRepository = categoryRepository;
      this.chapterRepository = chapterRepository;
      this.videoRepository = videoRepository;
      this.attachmentRepository = attachmentRepository;
      this.enrollmentRepository = enrollmentRepository;
      this.userRepository = userRepository;
      this.quizRepository = quizRepository;
   }
}
