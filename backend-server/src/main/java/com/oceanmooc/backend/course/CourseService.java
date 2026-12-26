package com.oceanmooc.backend.course;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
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

    // ---------------------------------------------------------------------
    // Teacher course draft CRUD / preview
    // ---------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PageResponse<CourseResponses.Summary> list(
            String username,
            int page,
            int size
    ) {
        CourseValidation.validatePage(page, size);
        User owner = currentUser(username);
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"))
        );
        Page<Course> result = courseRepository.findByOwnerId(owner.getId(), pageable);
        return PageResponse.of(
                result.getContent().stream().map(this::toSummary).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional
    public CourseResponses.Detail create(
            String username,
            CourseRequests.Create request
    ) {
        User owner = currentUser(username);
        String courseName = CourseValidation.requireText(request.courseName(), "courseName", 120);
        String coverUrl = CourseValidation.optionalHttpUrl(request.coverUrl(), "coverUrl");
        String description = CourseValidation.optionalText(request.description(), "description", 2000);
        validateCategoryReference(request.categoryId());

        Course course = Course.builder()
                .ownerId(owner.getId())
                .categoryId(request.categoryId())
                .courseName(courseName)
                .coverUrl(coverUrl)
                .description(description)
                .status(CourseStatus.DRAFT)
                .version(0L)
                .everPublished(false)
                .build();
        return toDetail(courseRepository.saveAndFlush(course));
    }

    @Transactional(readOnly = true)
    public CourseResponses.Detail get(String username, Long courseId) {
        return toDetail(requireOwnedCourse(username, courseId));
    }

    @Transactional(readOnly = true)
    public CourseResponses.Detail preview(String username, Long courseId) {
        // Owner-only authorized preview: resources are returned only to the owning teacher.
        return toDetail(requireOwnedCourse(username, courseId));
    }

    @Transactional(readOnly = true)
    public CompletenessResponse completeness(String username, Long courseId) {
        return completenessService.validate(requireOwnedCourse(username, courseId));
    }

    @Transactional
    public CourseResponses.Detail update(
            String username,
            Long courseId,
            CourseRequests.Update request
    ) {
        User owner = currentUser(username);
        Course course = requireOwnedCourseForUpdate(owner, courseId);
        requireDraft(course);
        checkVersion(course, request.version());

        String courseName = CourseValidation.requireText(request.courseName(), "courseName", 120);
        String coverUrl = CourseValidation.optionalHttpUrl(request.coverUrl(), "coverUrl");
        String description = CourseValidation.optionalText(request.description(), "description", 2000);
        validateCategoryReference(request.categoryId());

        course.setCourseName(courseName);
        course.setCoverUrl(coverUrl);
        course.setDescription(description);
        course.setCategoryId(request.categoryId());
        course.touch();
        return toDetail(courseRepository.saveAndFlush(course));
    }

    @Transactional
    public void delete(String username, Long courseId, Long courseVersion) {
        User owner = currentUser(username);
        Course course = requireOwnedCourseForUpdate(owner, courseId);
        requireDraft(course);
        if (course.isEverPublished()) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "A course that has been published cannot be deleted"
            );
        }
        if (enrollmentRepository.existsByCourseId(courseId)) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "A course with enrollments cannot be deleted"
            );
        }
        if (noteRepository.existsByCourseId(courseId)) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "A course with notes cannot be deleted"
            );
        }
        checkVersion(course, courseVersion);

        videoRepository.deleteByCourseId(courseId);
        attachmentRepository.deleteByCourseId(courseId);
        chapterRepository.deleteByCourseId(courseId);
        courseReviewRepository.deleteByCourseId(courseId);
        courseRepository.delete(course);
        courseRepository.flush();
    }

    // ---------------------------------------------------------------------
    // Chapters
    // ---------------------------------------------------------------------

    @Transactional
    public CourseResponses.Detail createChapter(
            String username,
            Long courseId,
            CourseRequests.ChapterRequest request
    ) {
        OwnedCourse owned = requireEditableStructure(username, courseId, request.courseVersion());
        String title = CourseValidation.requireText(request.title(), "title", 120);
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
        int nextOrder = chapters.stream().mapToInt(Chapter::getSortOrder).max().orElse(-1) + 1;
        chapterRepository.save(Chapter.builder()
                .courseId(courseId)
                .title(title)
                .sortOrder(nextOrder)
                .build());
        return flushCourseChange(owned.course());
    }

    @Transactional
    public CourseResponses.Detail updateChapter(
            String username,
            Long courseId,
            Long chapterId,
            CourseRequests.ChapterRequest request
    ) {
        User owner = currentUser(username);
        Course course = requireOwnedCourseForUpdate(owner, courseId);
        requireDraft(course);
        checkVersion(course, request.courseVersion());
        Chapter chapter = requireChapter(courseId, chapterId);
        String title = CourseValidation.requireText(request.title(), "title", 120);
        chapter.setTitle(title);
        chapterRepository.save(chapter);
        return flushCourseChange(course);
    }

    @Transactional
    public CourseResponses.Detail deleteChapter(
            String username,
            Long courseId,
            Long chapterId,
            Long courseVersion
    ) {
        OwnedCourse owned = requireEditableStructure(username, courseId, courseVersion);
        Chapter chapter = requireChapter(courseId, chapterId);
        videoRepository.deleteByChapterId(chapterId);
        attachmentRepository.deleteByChapterId(chapterId);
        chapterRepository.delete(chapter);
        return flushCourseChange(owned.course());
    }

    @Transactional
    public CourseResponses.Detail reorderChapters(
            String username,
            Long courseId,
            CourseRequests.OrderRequest request
    ) {
        OwnedCourse owned = requireEditableStructure(username, courseId, request.courseVersion());
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
        List<Long> existingIds = chapters.stream().map(Chapter::getId).toList();
        validateOrderIds(request.ids(), existingIds);
        int tempBase = chapters.stream().mapToInt(Chapter::getSortOrder).max().orElse(-1)
                + chapters.size() + 10;
        Instant now = Instant.now();
        for (int i = 0; i < request.ids().size(); i++) {
            chapterRepository.updateSortOrder(request.ids().get(i), courseId, tempBase + i, now);
        }
        for (int i = 0; i < request.ids().size(); i++) {
            chapterRepository.updateSortOrder(request.ids().get(i), courseId, i, now);
        }
        return flushAfterReorder(owned.course());
    }

    // ---------------------------------------------------------------------
    // Videos
    // ---------------------------------------------------------------------

    @Transactional
    public CourseResponses.Detail createVideo(
            String username,
            Long courseId,
            Long chapterId,
            CourseRequests.VideoRequest request
    ) {
        OwnedChapter owned = requireEditableStructureForChapter(
                username,
                courseId,
                chapterId,
                request.courseVersion()
        );
        String title = CourseValidation.requireText(request.title(), "title", 120);
        String url = CourseValidation.requireHttpUrl(request.url(), "url");
        requirePositiveDuration(request.durationSeconds());
        ResourceStatus status = request.resourceStatus() == null
                ? ResourceStatus.PENDING_CHECK
                : request.resourceStatus();
        List<Video> videos = videoRepository.findByChapterIdOrderBySortOrderAscIdAsc(chapterId);
        int nextOrder = videos.stream().mapToInt(Video::getSortOrder).max().orElse(-1) + 1;
        Instant now = Instant.now();
        Video video = Video.builder()
                .chapterId(chapterId)
                .title(title)
                .url(url)
                .durationSeconds(request.durationSeconds())
                .resourceStatus(status)
                .resourceCheckedAt(request.resourceStatus() == null ? null : now)
                .resourceCheckedBy(request.resourceStatus() == null ? null : owned.user().getId())
                .sortOrder(nextOrder)
                .build();
        videoRepository.save(video);
        return flushCourseChange(owned.course());
    }

    @Transactional
    public CourseResponses.Detail updateVideo(
            String username,
            Long courseId,
            Long chapterId,
            Long videoId,
            CourseRequests.VideoRequest request
    ) {
        User owner = currentUser(username);
        Course course = requireOwnedCourseForUpdate(owner, courseId);
        requireDraft(course);
        checkVersion(course, request.courseVersion());
        requireChapter(courseId, chapterId);
        Video video = videoRepository.findByIdAndChapterId(videoId, chapterId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
        String title = CourseValidation.requireText(request.title(), "title", 120);
        String url = CourseValidation.requireHttpUrl(request.url(), "url");
        requirePositiveDuration(request.durationSeconds());
        if (course.isEverPublished() && !video.getDurationSeconds().equals(request.durationSeconds())) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Video duration is frozen after first publication"
            );
        }
        if (course.isEverPublished() && video.getUrl().length() != url.length()) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Video URL length is frozen after first publication; replace only with a same-length URL"
            );
        }
        video.setTitle(title);
        video.setUrl(url);
        video.setDurationSeconds(request.durationSeconds());
        if (request.resourceStatus() != null) {
            video.setResourceStatus(request.resourceStatus());
            video.setResourceCheckedAt(Instant.now());
            video.setResourceCheckedBy(owner.getId());
        }
        videoRepository.save(video);
        return flushCourseChange(course);
    }

    @Transactional
    public CourseResponses.Detail deleteVideo(
            String username,
            Long courseId,
            Long chapterId,
            Long videoId,
            Long courseVersion
    ) {
        OwnedChapter owned = requireEditableStructureForChapter(
                username,
                courseId,
                chapterId,
                courseVersion
        );
        Video video = videoRepository.findByIdAndChapterId(videoId, chapterId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Video not found"));
        videoRepository.delete(video);
        return flushCourseChange(owned.course());
    }

    @Transactional
    public CourseResponses.Detail reorderVideos(
            String username,
            Long courseId,
            Long chapterId,
            CourseRequests.OrderRequest request
    ) {
        OwnedChapter owned = requireEditableStructureForChapter(
                username,
                courseId,
                chapterId,
                request.courseVersion()
        );
        List<Video> videos = videoRepository.findByChapterIdOrderBySortOrderAscIdAsc(chapterId);
        validateOrderIds(request.ids(), videos.stream().map(Video::getId).toList());
        int tempBase = videos.stream().mapToInt(Video::getSortOrder).max().orElse(-1)
                + videos.size() + 10;
        Instant now = Instant.now();
        for (int i = 0; i < request.ids().size(); i++) {
            videoRepository.updateSortOrder(request.ids().get(i), chapterId, tempBase + i, now);
        }
        for (int i = 0; i < request.ids().size(); i++) {
            videoRepository.updateSortOrder(request.ids().get(i), chapterId, i, now);
        }
        return flushAfterReorder(owned.course());
    }

    // ---------------------------------------------------------------------
    // Attachments
    // ---------------------------------------------------------------------

    @Transactional
    public CourseResponses.Detail createAttachment(
            String username,
            Long courseId,
            Long chapterId,
            CourseRequests.AttachmentRequest request
    ) {
        OwnedChapter owned = requireEditableStructureForChapter(
                username,
                courseId,
                chapterId,
                request.courseVersion()
        );
        String name = CourseValidation.requireText(request.name(), "name", 120);
        String url = CourseValidation.requireHttpUrl(request.url(), "url");
        ResourceStatus status = request.resourceStatus() == null
                ? ResourceStatus.PENDING_CHECK
                : request.resourceStatus();
        List<Attachment> attachments =
                attachmentRepository.findByChapterIdOrderBySortOrderAscIdAsc(chapterId);
        int nextOrder = attachments.stream().mapToInt(Attachment::getSortOrder).max().orElse(-1) + 1;
        Instant now = Instant.now();
        Attachment attachment = Attachment.builder()
                .chapterId(chapterId)
                .name(name)
                .url(url)
                .resourceStatus(status)
                .resourceCheckedAt(request.resourceStatus() == null ? null : now)
                .resourceCheckedBy(request.resourceStatus() == null ? null : owned.user().getId())
                .sortOrder(nextOrder)
                .build();
        attachmentRepository.save(attachment);
        return flushCourseChange(owned.course());
    }

    @Transactional
    public CourseResponses.Detail updateAttachment(
            String username,
            Long courseId,
            Long chapterId,
            Long attachmentId,
            CourseRequests.AttachmentRequest request
    ) {
        User owner = currentUser(username);
        Course course = requireOwnedCourseForUpdate(owner, courseId);
        requireDraft(course);
        checkVersion(course, request.courseVersion());
        requireChapter(courseId, chapterId);
        Attachment attachment = attachmentRepository.findByIdAndChapterId(attachmentId, chapterId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Attachment not found"));
        String name = CourseValidation.requireText(request.name(), "name", 120);
        String url = CourseValidation.requireHttpUrl(request.url(), "url");
        attachment.setName(name);
        attachment.setUrl(url);
        if (request.resourceStatus() != null) {
            attachment.setResourceStatus(request.resourceStatus());
            attachment.setResourceCheckedAt(Instant.now());
            attachment.setResourceCheckedBy(owner.getId());
        }
        attachmentRepository.save(attachment);
        return flushCourseChange(course);
    }

    @Transactional
    public CourseResponses.Detail deleteAttachment(
            String username,
            Long courseId,
            Long chapterId,
            Long attachmentId,
            Long courseVersion
    ) {
        OwnedChapter owned = requireEditableStructureForChapter(
                username,
                courseId,
                chapterId,
                courseVersion
        );
        Attachment attachment = attachmentRepository.findByIdAndChapterId(attachmentId, chapterId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Attachment not found"));
        attachmentRepository.delete(attachment);
        return flushCourseChange(owned.course());
    }

    @Transactional
    public CourseResponses.Detail reorderAttachments(
            String username,
            Long courseId,
            Long chapterId,
            CourseRequests.OrderRequest request
    ) {
        OwnedChapter owned = requireEditableStructureForChapter(
                username,
                courseId,
                chapterId,
                request.courseVersion()
        );
        List<Attachment> attachments =
                attachmentRepository.findByChapterIdOrderBySortOrderAscIdAsc(chapterId);
        validateOrderIds(request.ids(), attachments.stream().map(Attachment::getId).toList());
        int tempBase = attachments.stream().mapToInt(Attachment::getSortOrder).max().orElse(-1)
                + attachments.size() + 10;
        Instant now = Instant.now();
        for (int i = 0; i < request.ids().size(); i++) {
            attachmentRepository.updateSortOrder(
                    request.ids().get(i),
                    chapterId,
                    tempBase + i,
                    now
            );
        }
        for (int i = 0; i < request.ids().size(); i++) {
            attachmentRepository.updateSortOrder(request.ids().get(i), chapterId, i, now);
        }
        return flushAfterReorder(owned.course());
    }

    // ---------------------------------------------------------------------
    // Ownership, state, version and mapping helpers
    // ---------------------------------------------------------------------

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
    }

    private Course requireOwnedCourse(String username, Long courseId) {
        return requireOwnedCourse(currentUser(username), courseId);
    }

    private Course requireOwnedCourse(User owner, Long courseId) {
        return courseRepository.findByIdAndOwnerId(courseId, owner.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
    }

    private Course requireOwnedCourseForUpdate(User owner, Long courseId) {
        return courseRepository.findByIdAndOwnerIdForUpdate(courseId, owner.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
    }

    private Chapter requireChapter(Long courseId, Long chapterId) {
        return chapterRepository.findByIdAndCourseId(chapterId, courseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Chapter not found"));
    }

    private OwnedCourse requireEditableStructure(
            String username,
            Long courseId,
            Long courseVersion
    ) {
        User owner = currentUser(username);
        Course course = requireOwnedCourseForUpdate(owner, courseId);
        requireDraft(course);
        if (course.isStructureFrozen()) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Course structure is frozen after first publication"
            );
        }
        checkVersion(course, courseVersion);
        return new OwnedCourse(owner, course);
    }

    private OwnedChapter requireEditableStructureForChapter(
            String username,
            Long courseId,
            Long chapterId,
            Long courseVersion
    ) {
        OwnedCourse owned = requireEditableStructure(username, courseId, courseVersion);
        Chapter chapter = requireChapter(courseId, chapterId);
        return new OwnedChapter(owned.user(), owned.course(), chapter);
    }

    private void requireDraft(Course course) {
        if (course.getStatus() != CourseStatus.DRAFT) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Only DRAFT courses can be edited"
            );
        }
    }

    private void checkVersion(Course course, Long expectedVersion) {
        if (expectedVersion == null || !Objects.equals(course.getVersion(), expectedVersion)) {
            throw new BusinessException(ErrorCode.VERSION_CONFLICT, "Course version conflict");
        }
    }

    private void validateCategoryReference(Long categoryId) {
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "categoryId: category not found");
        }
    }

    private void requirePositiveDuration(Integer durationSeconds) {
        if (durationSeconds == null || durationSeconds <= 0) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR,
                    "durationSeconds: must be positive"
            );
        }
    }

    private void validateOrderIds(List<Long> requestedIds, List<Long> existingIds) {
        if (requestedIds == null || requestedIds.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "ids: must not be empty");
        }
        Set<Long> requested = new HashSet<>();
        for (Long id : requestedIds) {
            if (id == null || !requested.add(id)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "ids: duplicate or null id");
            }
        }
        Set<Long> existing = new HashSet<>(existingIds);
        if (!requested.equals(existing)) {
            throw new BusinessException(
                    ErrorCode.BAD_REQUEST,
                    "ids: must contain exactly every sibling resource once"
            );
        }
    }

    private CourseResponses.Detail flushCourseChange(Course course) {
        course.touch();
        courseRepository.saveAndFlush(course);
        return toDetail(course);
    }

    private CourseResponses.Detail flushAfterReorder(Course course) {
        entityManager.flush();
        entityManager.clear();
        Course reloaded = courseRepository.findById(course.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
        reloaded.touch();
        courseRepository.saveAndFlush(reloaded);
        return toDetail(reloaded);
    }

    private CourseResponses.Summary toSummary(Course course) {
        return new CourseResponses.Summary(
                course.getId(),
                course.getCourseName(),
                course.getCoverUrl(),
                course.getCategoryId(),
                course.getStatus(),
                course.getVersion(),
                course.isEverPublished(),
                course.getUpdatedAt()
        );
    }

    CourseResponses.Detail toDetail(Course course) {
        return new CourseResponses.Detail(
                course.getId(),
                course.getCourseName(),
                course.getCoverUrl(),
                course.getDescription(),
                course.getCategoryId(),
                course.getStatus(),
                course.getVersion(),
                course.isEverPublished(),
                course.getFirstPublishedAt(),
                course.getCreatedAt(),
                course.getUpdatedAt(),
                loadChapters(course.getId())
        );
    }

    private List<CourseResponses.Chapter> loadChapters(Long courseId) {
        List<Chapter> chapters = chapterRepository.findByCourseIdOrderBySortOrderAscIdAsc(courseId);
        if (chapters.isEmpty()) {
            return List.of();
        }
        List<Long> chapterIds = chapters.stream().map(Chapter::getId).toList();
        Map<Long, List<CourseResponses.Video>> videosByChapter = new LinkedHashMap<>();
        for (Video video : videoRepository
                .findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds)) {
            videosByChapter.computeIfAbsent(video.getChapterId(), ignored -> new ArrayList<>())
                    .add(toVideoResponse(video));
        }
        Map<Long, List<CourseResponses.Attachment>> attachmentsByChapter = new LinkedHashMap<>();
        for (Attachment attachment : attachmentRepository
                .findByChapterIdInOrderByChapterIdAscSortOrderAscIdAsc(chapterIds)) {
            attachmentsByChapter.computeIfAbsent(attachment.getChapterId(), ignored -> new ArrayList<>())
                    .add(toAttachmentResponse(attachment));
        }
        return chapters.stream()
                .map(chapter -> new CourseResponses.Chapter(
                        chapter.getId(),
                        chapter.getTitle(),
                        chapter.getSortOrder(),
                        videosByChapter.getOrDefault(chapter.getId(), List.of()),
                        attachmentsByChapter.getOrDefault(chapter.getId(), List.of())
                ))
                .toList();
    }

    private CourseResponses.Video toVideoResponse(Video video) {
        return new CourseResponses.Video(
                video.getId(),
                video.getChapterId(),
                video.getTitle(),
                video.getUrl(),
                video.getDurationSeconds(),
                video.getResourceStatus(),
                video.getResourceCheckedAt(),
                video.getResourceCheckedBy(),
                video.getSortOrder()
        );
    }

    private CourseResponses.Attachment toAttachmentResponse(Attachment attachment) {
        return new CourseResponses.Attachment(
                attachment.getId(),
                attachment.getChapterId(),
                attachment.getName(),
                attachment.getUrl(),
                attachment.getResourceStatus(),
                attachment.getResourceCheckedAt(),
                attachment.getResourceCheckedBy(),
                attachment.getSortOrder()
        );
    }

    private record OwnedCourse(User user, Course course) {
    }

    private record OwnedChapter(User user, Course course, Chapter chapter) {
    }
}
