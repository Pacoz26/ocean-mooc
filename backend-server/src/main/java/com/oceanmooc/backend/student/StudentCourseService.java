package com.oceanmooc.backend.student;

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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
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

    @Transactional(readOnly = true)
    public List<StudentCourseResponses.Category> listCategories(String username) {
        currentUser(username);
        List<Category> enabled = categoryRepository.findByEnabledTrueOrderBySortOrderAscIdAsc();
        Map<Long, Category> byId = new LinkedHashMap<>();
        for (Category category : enabled) {
            byId.put(category.getId(), category);
        }
        List<StudentCourseResponses.Category> result = new ArrayList<>();
        for (Category root : enabled) {
            if (root.getParentId() != null) {
                continue;
            }
            result.add(toCategory(root));
            for (Category child : enabled) {
                if (root.getId().equals(child.getParentId())) {
                    result.add(toCategory(child));
                }
            }
        }
        // A child whose parent is disabled is intentionally absent from the student tree.
        return result;
    }

    @Transactional(readOnly = true)
    public PageResponse<StudentCourseResponses.Summary> listCourses(
            String username,
            String keyword,
            Long categoryId,
            String sort,
            int page,
            int size
    ) {
        User student = currentUser(username);
        validatePage(page, size);
        if (categoryId != null && categoryId <= 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "categoryId: must be positive");
        }
        String pattern = keywordPattern(keyword);
        String normalizedSort = normalizeSort(sort);
        Pageable pageable = PageRequest.of(page, size);
        Page<Course> result = "latest".equals(normalizedSort)
                ? courseRepository.searchPublishedByLatest(
                        CourseStatus.PUBLISHED,
                        categoryId,
                        pattern,
                        pageable
                )
                : courseRepository.searchPublishedByPopularity(
                        CourseStatus.PUBLISHED,
                        categoryId,
                        pattern,
                        pageable
                );

        List<Course> courses = result.getContent();
        Map<Long, User> teachers = loadTeachers(courses);
        Map<Long, Category> categories = loadCategories(courses);
        Map<Long, Long> counts = loadEnrollmentCounts(courses);
        Set<Long> enrolled = loadEnrolledCourseIds(student.getId(), courses);
        List<StudentCourseResponses.Summary> items = courses.stream()
                .map(course -> toSummary(
                        course,
                        teachers.get(course.getOwnerId()),
                        categories.get(course.getCategoryId()),
                        enrolled.contains(course.getId()),
                        counts.getOrDefault(course.getId(), 0L)
                ))
                .toList();
        return PageResponse.of(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public StudentCourseResponses.Detail getCourse(String username, Long courseId) {
        User student = currentUser(username);
        Course course = requirePublishedCourse(courseId);
        return toDetail(course, student);
    }

    @Transactional
    public StudentCourseResponses.EnrollmentResult enroll(String username, Long courseId) {
        User student = currentUser(username);
        // Lock the course row so enrollment observes the committed publishing state
        // and serializes with an administrator taking the course offline.
        Course course = courseRepository.findByIdForUpdate(courseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Course not available");
        }
        Optional<Enrollment> existing =
                enrollmentRepository.findByStudentIdAndCourseId(student.getId(), courseId);
        if (existing.isPresent()) {
            return toEnrollmentResult(existing.get());
        }
        Enrollment saved = enrollmentRepository.saveAndFlush(Enrollment.builder()
                .studentId(student.getId())
                .courseId(courseId)
                .joinedAt(Instant.now().truncatedTo(ChronoUnit.MICROS))
                .build());
        return toEnrollmentResult(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<StudentCourseResponses.MyCourse> listMyCourses(
            String username,
            int page,
            int size
    ) {
        User student = currentUser(username);
        validatePage(page, size);
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.desc("joinedAt"), Sort.Order.desc("id"))
        );
        Page<Enrollment> result = enrollmentRepository.findByStudentId(student.getId(), pageable);
        List<Long> courseIds = result.getContent().stream().map(Enrollment::getCourseId).toList();
        Map<Long, Course> courses = new HashMap<>();
        if (!courseIds.isEmpty()) {
            for (Course course : courseRepository.findAllById(courseIds)) {
                courses.put(course.getId(), course);
            }
        }
        Map<Long, User> teachers = loadTeachers(courses.values());
        Map<Long, Category> categories = loadCategories(courses.values());
        List<StudentCourseResponses.MyCourse> items = new ArrayList<>();
        for (Enrollment enrollment : result.getContent()) {
            Course course = courses.get(enrollment.getCourseId());
            if (course == null) {
                continue;
            }
            User teacher = teachers.get(course.getOwnerId());
            Category category = categories.get(course.getCategoryId());
            items.add(new StudentCourseResponses.MyCourse(
                    course.getId(),
                    course.getCourseName(),
                    teacher == null ? null : teacher.getDisplayName(),
                    course.getCategoryId(),
                    category == null ? null : category.getName(),
                    course.getCoverUrl(),
                    course.getStatus(),
                    course.getStatus() == CourseStatus.PUBLISHED,
                    enrollment.getJoinedAt()
            ));
        }
        return PageResponse.of(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public StudentCourseResponses.VideoAccess getVideo(String username, Long videoId) {
        User student = currentUser(username);
        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
        Chapter chapter = chapterRepository.findById(video.getChapterId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
        Course course = courseRepository.findById(chapter.getCourseId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Video not available");
        }
        requireEnrollment(student.getId(), course.getId());
        return new StudentCourseResponses.VideoAccess(
                video.getId(),
                chapter.getId(),
                course.getId(),
                chapter.getTitle(),
                course.getCourseName(),
                video.getTitle(),
                video.getUrl(),
                video.getDurationSeconds(),
                video.getResourceStatus()
        );
    }

    @Transactional(readOnly = true)
    public List<StudentCourseResponses.AttachmentAccess> listAttachments(
            String username,
            Long courseId
    ) {
        User student = currentUser(username);
        Course course = requirePublishedCourse(courseId);
        requireEnrollment(student.getId(), course.getId());
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
        if (chapters.isEmpty()) {
            return List.of();
        }
        Map<Long, String> chapterTitles = new LinkedHashMap<>();
        chapters.forEach(chapter -> chapterTitles.put(chapter.getId(), chapter.getTitle()));
        Map<Long, List<Attachment>> byChapter = new HashMap<>();
        for (Attachment attachment : attachmentRepository
                .findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterTitles.keySet())) {
            byChapter.computeIfAbsent(attachment.getChapterId(), ignored -> new ArrayList<>())
                    .add(attachment);
        }
        List<StudentCourseResponses.AttachmentAccess> result = new ArrayList<>();
        for (Chapter chapter : chapters) {
            for (Attachment attachment : byChapter.getOrDefault(chapter.getId(), List.of())) {
                result.add(new StudentCourseResponses.AttachmentAccess(
                        attachment.getId(),
                        chapter.getId(),
                        chapter.getTitle(),
                        attachment.getName(),
                        attachment.getUrl(),
                        attachment.getResourceStatus(),
                        attachment.getSortOrder()
                ));
            }
        }
        return result;
    }

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
    }

    private Course requirePublishedCourse(Long courseId) {
        return courseRepository.findByIdAndStatus(courseId, CourseStatus.PUBLISHED)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not available"));
    }

    private void requireEnrollment(Long studentId, Long courseId) {
        if (!enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new BusinessException(
                    ErrorCode.ENROLLMENT_REQUIRED,
                    "Enrollment required to access course resources"
            );
        }
    }

    private StudentCourseResponses.Detail toDetail(Course course, User student) {
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(
                course.getId()
        );
        List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
        Map<Long, List<StudentCourseResponses.VideoOutline>> byChapter = new LinkedHashMap<>();
        Map<Long, Long> quizByChapter = new HashMap<>();
        for (Quiz quiz : quizRepository.findByCourseId(course.getId())) {
            quizByChapter.put(quiz.getChapterId(), quiz.getId());
        }
        int videoCount = 0;
        int totalDuration = 0;
        if (!chapterIds.isEmpty()) {
            List<Video> videos = videoRepository
                    .findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds);
            videoCount = videos.size();
            for (Video video : videos) {
                totalDuration += video.getDurationSeconds();
                byChapter.computeIfAbsent(video.getChapterId(), ignored -> new ArrayList<>())
                        .add(new StudentCourseResponses.VideoOutline(
                                video.getId(),
                                video.getTitle(),
                                video.getDurationSeconds(),
                                video.getSortOrder()
                        ));
            }
        }
        List<StudentCourseResponses.Chapter> outline = chapters.stream()
                .map(chapter -> new StudentCourseResponses.Chapter(
                        chapter.getId(),
                        chapter.getTitle(),
                        chapter.getSortOrder(),
                        byChapter.getOrDefault(chapter.getId(), List.of()),
                        quizByChapter.get(chapter.getId())
                ))
                .toList();
        User teacher = userRepository.findById(course.getOwnerId()).orElse(null);
        Category category = course.getCategoryId() == null
                ? null
                : categoryRepository.findById(course.getCategoryId()).orElse(null);
        return new StudentCourseResponses.Detail(
                course.getId(),
                course.getCourseName(),
                teacher == null ? null : teacher.getDisplayName(),
                teacher == null ? null : teacher.getUsername(),
                course.getCategoryId(),
                category == null ? null : category.getName(),
                course.getCoverUrl(),
                course.getDescription(),
                enrollmentRepository.existsByStudentIdAndCourseId(student.getId(), course.getId()),
                enrollmentRepository.countByCourseId(course.getId()),
                course.getFirstPublishedAt(),
                chapters.size(),
                videoCount,
                totalDuration,
                outline
        );
    }

    private StudentCourseResponses.Summary toSummary(
            Course course,
            User teacher,
            Category category,
            boolean enrolled,
            long enrolledCount
    ) {
        return new StudentCourseResponses.Summary(
                course.getId(),
                course.getCourseName(),
                teacher == null ? null : teacher.getDisplayName(),
                teacher == null ? null : teacher.getUsername(),
                course.getCategoryId(),
                category == null ? null : category.getName(),
                course.getCoverUrl(),
                enrolled,
                enrolledCount,
                course.getFirstPublishedAt()
        );
    }

    private StudentCourseResponses.Category toCategory(Category category) {
        return new StudentCourseResponses.Category(
                category.getId(),
                category.getName(),
                category.getParentId(),
                category.getSortOrder()
        );
    }

    private StudentCourseResponses.EnrollmentResult toEnrollmentResult(Enrollment enrollment) {
        return new StudentCourseResponses.EnrollmentResult(
                enrollment.getId(),
                enrollment.getStudentId(),
                enrollment.getCourseId(),
                enrollment.getJoinedAt()
        );
    }

    private Map<Long, User> loadTeachers(Collection<Course> courses) {
        Set<Long> ownerIds = new HashSet<>();
        for (Course course : courses) {
            ownerIds.add(course.getOwnerId());
        }
        if (ownerIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, User> result = new HashMap<>();
        for (User user : userRepository.findAllById(ownerIds)) {
            result.put(user.getId(), user);
        }
        return result;
    }

    private Map<Long, Category> loadCategories(Collection<Course> courses) {
        Set<Long> categoryIds = new HashSet<>();
        for (Course course : courses) {
            if (course.getCategoryId() != null) {
                categoryIds.add(course.getCategoryId());
            }
        }
        if (categoryIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Category> result = new HashMap<>();
        for (Category category : categoryRepository.findAllById(categoryIds)) {
            result.put(category.getId(), category);
        }
        return result;
    }

    private Map<Long, Long> loadEnrollmentCounts(Collection<Course> courses) {
        if (courses.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = courses.stream().map(Course::getId).toList();
        Map<Long, Long> result = new HashMap<>();
        for (Object[] row : enrollmentRepository.countByCourseIds(ids)) {
            result.put((Long) row[0], ((Number) row[1]).longValue());
        }
        return result;
    }

    private Set<Long> loadEnrolledCourseIds(Long studentId, Collection<Course> courses) {
        if (courses.isEmpty()) {
            return Set.of();
        }
        List<Long> ids = courses.stream().map(Course::getId).toList();
        return new HashSet<>(enrollmentRepository.findEnrolledCourseIds(studentId, ids));
    }

    private void validatePage(int page, int size) {
        if (page < 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "page: must be >= 0");
        }
        if (size < 1 || size > 100) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "size: must be between 1 and 100"
            );
        }
    }

    private String normalizeSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return "popular";
        }
        String normalized = sort.trim().toLowerCase(Locale.ROOT);
        if (!normalized.equals("popular") && !normalized.equals("latest")) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "sort: must be popular or latest"
            );
        }
        return normalized;
    }

    private String keywordPattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.length() > MAX_KEYWORD_LENGTH) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "keyword: must be at most " + MAX_KEYWORD_LENGTH + " characters"
            );
        }
        String escaped = trimmed.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escaped + "%";
    }
}
