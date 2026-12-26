package com.oceanmooc.backend.course;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.oceanmooc.backend.audit.AuditAction;
import com.oceanmooc.backend.audit.AuditService;
import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import com.oceanmooc.backend.course.dto.CompletenessResponse;
import com.oceanmooc.backend.course.dto.CourseResponses;
import com.oceanmooc.backend.course.dto.CourseReviewRequests;
import com.oceanmooc.backend.course.dto.CourseReviewResponses;
import com.oceanmooc.backend.course.dto.PageResponse;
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
public class CourseReviewService {

    private static final int MAX_COMMENT_LENGTH = 500;

    private final CourseRepository courseRepository;
    private final CourseReviewRepository courseReviewRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final CourseCompletenessService completenessService;
    private final AuditService auditService;
    private final CourseService courseService;

    // ---------------------------------------------------------------------
    // Teacher submission / revision / history
    // ---------------------------------------------------------------------

    @Transactional
    public CourseReviewResponses.SubmissionResult submit(
            String username,
            Long courseId,
            CourseReviewRequests.SubmitRequest request
    ) {
        User owner = currentUser(username);
        Course course = lockOwnedCourse(owner, courseId);
        if (course.getStatus() != CourseStatus.DRAFT) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Only DRAFT courses can be submitted for review"
            );
        }
        checkVersion(course, request.version());
        completenessService.requireComplete(course);

        String before = course.getStatus().name();
        course.setStatus(CourseStatus.PENDING_REVIEW);
        course.touch();
        courseRepository.saveAndFlush(course);

        Instant now = Instant.now();
        CourseReview review = CourseReview.builder()
                .courseId(courseId)
                .submitterId(owner.getId())
                .submittedVersion(course.getVersion())
                .submittedAt(now)
                .reviewStatus(ReviewStatus.PENDING)
                .build();
        courseReviewRepository.saveAndFlush(review);
        auditService.record(
                owner.getId(),
                AuditAction.SUBMIT,
                AuditService.TARGET_COURSE,
                courseId,
                before,
                CourseStatus.PENDING_REVIEW.name(),
                null
        );
        return new CourseReviewResponses.SubmissionResult(
                courseService.toDetail(course),
                toReview(review)
        );
    }

    @Transactional
    public CourseResponses.Detail revise(
            String username,
            Long courseId,
            CourseReviewRequests.ReviseRequest request
    ) {
        User owner = currentUser(username);
        Course course = lockOwnedCourse(owner, courseId);
        if (course.getStatus() != CourseStatus.REJECTED
                && course.getStatus() != CourseStatus.OFFLINE) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Only REJECTED or OFFLINE courses can start a revision"
            );
        }
        checkVersion(course, request.version());
        String before = course.getStatus().name();
        course.setStatus(CourseStatus.DRAFT);
        course.touch();
        courseRepository.saveAndFlush(course);
        auditService.record(
                owner.getId(),
                AuditAction.REVISE,
                AuditService.TARGET_COURSE,
                courseId,
                before,
                CourseStatus.DRAFT.name(),
                null
        );
        return courseService.toDetail(course);
    }

    @Transactional(readOnly = true)
    public List<CourseReviewResponses.Review> listReviews(String username, Long courseId) {
        User owner = currentUser(username);
        requireOwnedCourse(owner, courseId);
        return courseReviewRepository.findByCourseIdOrderByIdDesc(courseId).stream()
                .map(this::toReview)
                .toList();
    }

    // ---------------------------------------------------------------------
    // Admin queue / detail / reviews
    // ---------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PageResponse<CourseReviewResponses.AdminCourseSummary> listAdminCourses(
            String statusFilter,
            int page,
            int size
    ) {
        CourseValidation.validatePage(page, size);
        CourseStatus status = parseStatus(statusFilter);
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"))
        );
        Page<Course> result = status == null
                ? courseRepository.findAll(pageable)
                : courseRepository.findByStatus(status, pageable);
        List<Course> courses = result.getContent();
        Map<Long, User> users = new HashMap<>();
        userRepository.findAllById(courses.stream().map(Course::getOwnerId).toList())
                .forEach(user -> users.put(user.getId(), user));
        Map<Long, Category> categories = new HashMap<>();
        categoryRepository.findAllById(courses.stream()
                        .map(Course::getCategoryId)
                        .filter(Objects::nonNull)
                        .toList())
                .forEach(category -> categories.put(category.getId(), category));
        Map<Long, CourseReview> latestReviews = new HashMap<>();
        if (!courses.isEmpty()) {
            courseReviewRepository.findByCourseIdInOrderByIdDesc(
                            courses.stream().map(Course::getId).toList())
                    .forEach(review -> latestReviews.putIfAbsent(review.getCourseId(), review));
        }
        List<CourseReviewResponses.AdminCourseSummary> items = courses.stream()
                .map(course -> {
                    User owner = users.get(course.getOwnerId());
                    Category category = course.getCategoryId() == null
                            ? null
                            : categories.get(course.getCategoryId());
                    CourseReview latest = latestReviews.get(course.getId());
                    return new CourseReviewResponses.AdminCourseSummary(
                            course.getId(),
                            course.getCourseName(),
                            displayName(owner),
                            category == null ? null : category.getName(),
                            course.getStatus().name(),
                            course.getVersion(),
                            latest == null ? null : latest.getSubmittedAt(),
                            latest == null ? null : latest.getId()
                    );
                })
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
    public CourseReviewResponses.AdminCourseDetail getAdminCourse(Long courseId) {
        Course course = requireCourse(courseId);
        return toAdminDetail(course);
    }

    @Transactional(readOnly = true)
    public List<CourseReviewResponses.Review> listAdminReviews(Long courseId) {
        requireCourse(courseId);
        return courseReviewRepository.findByCourseIdOrderByIdDesc(courseId).stream()
                .map(this::toReview)
                .toList();
    }

    // ---------------------------------------------------------------------
    // Admin decisions
    // ---------------------------------------------------------------------

    @Transactional
    public CourseReviewResponses.AdminDecisionResult approve(
            String username,
            Long courseId,
            CourseReviewRequests.DecisionRequest request
    ) {
        User admin = currentUser(username);
        Course course = lockCourse(courseId);
        requirePending(course);
        checkVersion(course, request.version());
        CourseReview review = requirePendingReview(course, request.reviewId());
        String comment = CourseValidation.optionalText(
                request.comment(),
                "comment",
                MAX_COMMENT_LENGTH
        );
        String before = course.getStatus().name();
        course.setStatus(CourseStatus.PUBLISHED);
        course.touch();
        review.setReviewerId(admin.getId());
        review.setReviewedAt(Instant.now());
        review.setReviewStatus(ReviewStatus.APPROVED);
        review.setReviewComment(comment);
        courseReviewRepository.saveAndFlush(review);
        courseRepository.saveAndFlush(course);
        auditService.record(
                admin.getId(),
                AuditAction.APPROVE,
                AuditService.TARGET_COURSE,
                courseId,
                before,
                CourseStatus.PUBLISHED.name(),
                comment
        );
        return new CourseReviewResponses.AdminDecisionResult(
                toAdminDetail(course),
                toReview(review)
        );
    }

    @Transactional
    public CourseReviewResponses.AdminDecisionResult reject(
            String username,
            Long courseId,
            CourseReviewRequests.DecisionRequest request
    ) {
        User admin = currentUser(username);
        Course course = lockCourse(courseId);
        requirePending(course);
        checkVersion(course, request.version());
        String comment = CourseValidation.requireText(
                request.comment(),
                "comment",
                MAX_COMMENT_LENGTH
        );
        CourseReview review = requirePendingReview(course, request.reviewId());
        String before = course.getStatus().name();
        course.setStatus(CourseStatus.REJECTED);
        course.touch();
        review.setReviewerId(admin.getId());
        review.setReviewedAt(Instant.now());
        review.setReviewStatus(ReviewStatus.REJECTED);
        review.setReviewComment(comment);
        courseReviewRepository.saveAndFlush(review);
        courseRepository.saveAndFlush(course);
        auditService.record(
                admin.getId(),
                AuditAction.REJECT,
                AuditService.TARGET_COURSE,
                courseId,
                before,
                CourseStatus.REJECTED.name(),
                comment
        );
        return new CourseReviewResponses.AdminDecisionResult(
                toAdminDetail(course),
                toReview(review)
        );
    }

    @Transactional
    public CourseReviewResponses.AdminDecisionResult offline(
            String username,
            Long courseId,
            CourseReviewRequests.OfflineRequest request
    ) {
        User admin = currentUser(username);
        Course course = lockCourse(courseId);
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Only PUBLISHED courses can be taken offline"
            );
        }
        checkVersion(course, request.version());
        String comment = CourseValidation.requireText(
                request.comment(),
                "comment",
                MAX_COMMENT_LENGTH
        );
        CourseReview approvedReview = requireApprovedReview(course, request.reviewId());
        Instant now = Instant.now();
        String before = course.getStatus().name();
        CourseReview offlineReview = CourseReview.builder()
                .courseId(courseId)
                .submitterId(approvedReview.getSubmitterId())
                .reviewerId(admin.getId())
                .submittedVersion(course.getVersion())
                .submittedAt(now)
                .reviewedAt(now)
                .reviewStatus(ReviewStatus.OFFLINE)
                .reviewComment(comment)
                .build();
        courseReviewRepository.saveAndFlush(offlineReview);
        course.setStatus(CourseStatus.OFFLINE);
        course.touch();
        courseRepository.saveAndFlush(course);
        auditService.record(
                admin.getId(),
                AuditAction.OFFLINE,
                AuditService.TARGET_COURSE,
                courseId,
                before,
                CourseStatus.OFFLINE.name(),
                comment
        );
        return new CourseReviewResponses.AdminDecisionResult(
                toAdminDetail(course),
                toReview(offlineReview)
        );
    }

    // ---------------------------------------------------------------------
    // Internal helpers
    // ---------------------------------------------------------------------

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
    }

    private Course requireOwnedCourse(User owner, Long courseId) {
        return courseRepository.findByIdAndOwnerId(courseId, owner.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
    }

    private Course lockOwnedCourse(User owner, Long courseId) {
        return courseRepository.findByIdAndOwnerIdForUpdate(courseId, owner.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
    }

    private Course requireCourse(Long courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
    }

    private Course lockCourse(Long courseId) {
        return courseRepository.findByIdForUpdate(courseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
    }

    private void requirePending(Course course) {
        if (course.getStatus() != CourseStatus.PENDING_REVIEW) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Only PENDING_REVIEW courses can be approved or rejected"
            );
        }
    }

    private CourseReview requirePendingReview(Course course, Long reviewId) {
        CourseReview review = courseReviewRepository.findByIdAndCourseId(reviewId, course.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Review not found"));
        CourseReview latest = courseReviewRepository.findTopByCourseIdOrderByIdDesc(course.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Review not found"));
        if (!Objects.equals(latest.getId(), review.getId())
                || review.getReviewStatus() != ReviewStatus.PENDING) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "Review is not the current pending submission"
            );
        }
        if (!Objects.equals(review.getSubmittedVersion(), course.getVersion())) {
            throw new BusinessException(
                    ErrorCode.VERSION_CONFLICT,
                    "Review submitted version does not match the current course version"
            );
        }
        return review;
    }

    private CourseReview requireApprovedReview(Course course, Long reviewId) {
        CourseReview latest = courseReviewRepository.findTopByCourseIdOrderByIdDesc(course.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Review not found"));
        if (reviewId != null) {
            CourseReview requested = courseReviewRepository.findByIdAndCourseId(
                            reviewId,
                            course.getId()
                    )
                    .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Review not found"));
            if (!Objects.equals(requested.getId(), latest.getId())) {
                throw new BusinessException(
                        ErrorCode.COURSE_STATE_CONFLICT,
                        "reviewId is not the latest review"
                );
            }
        }
        if (latest.getReviewStatus() != ReviewStatus.APPROVED) {
            throw new BusinessException(
                    ErrorCode.COURSE_STATE_CONFLICT,
                    "The latest review is not an approval"
            );
        }
        return latest;
    }

    private void checkVersion(Course course, Long expectedVersion) {
        if (expectedVersion == null || !Objects.equals(course.getVersion(), expectedVersion)) {
            throw new BusinessException(ErrorCode.VERSION_CONFLICT, "Course version conflict");
        }
    }

    private CourseStatus parseStatus(String statusFilter) {
        if (statusFilter == null || statusFilter.isBlank()
                || statusFilter.trim().equalsIgnoreCase("ALL")) {
            return null;
        }
        try {
            return CourseStatus.valueOf(statusFilter.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "status: invalid course status");
        }
    }

    private CourseReviewResponses.AdminCourseDetail toAdminDetail(Course course) {
        CourseResponses.Detail detail = courseService.toDetail(course);
        User owner = userRepository.findById(course.getOwnerId()).orElse(null);
        Category category = course.getCategoryId() == null
                ? null
                : categoryRepository.findById(course.getCategoryId()).orElse(null);
        CompletenessResponse completeness = completenessService.validate(course);
        List<CourseReviewResponses.Review> reviews =
                courseReviewRepository.findByCourseIdOrderByIdDesc(course.getId()).stream()
                        .map(this::toReview)
                        .toList();
        return new CourseReviewResponses.AdminCourseDetail(
                detail.id(),
                detail.courseName(),
                detail.coverUrl(),
                detail.description(),
                detail.categoryId(),
                category == null ? null : category.getName(),
                course.getOwnerId(),
                displayName(owner),
                owner == null ? null : owner.getUsername(),
                detail.status().name(),
                detail.version(),
                detail.everPublished(),
                detail.firstPublishedAt(),
                detail.createdAt(),
                detail.updatedAt(),
                detail.chapters(),
                completeness,
                reviews.isEmpty() ? null : reviews.get(0),
                reviews
        );
    }

    private CourseReviewResponses.Review toReview(CourseReview review) {
        return new CourseReviewResponses.Review(
                review.getId(),
                review.getCourseId(),
                review.getSubmitterId(),
                review.getReviewerId(),
                review.getSubmittedVersion(),
                review.getSubmittedAt(),
                review.getReviewedAt(),
                review.getReviewStatus().name(),
                review.getReviewComment()
        );
    }

    private String displayName(User user) {
        if (user == null) {
            return null;
        }
        return user.getDisplayName() == null || user.getDisplayName().isBlank()
                ? user.getUsername()
                : user.getDisplayName();
    }
}
