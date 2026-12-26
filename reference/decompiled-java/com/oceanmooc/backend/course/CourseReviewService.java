package com.oceanmooc.backend.course;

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
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.Generated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourseReviewService {
   private static final int MAX_COMMENT_LENGTH = 500;
   private final CourseRepository courseRepository;
   private final CourseReviewRepository courseReviewRepository;
   private final CategoryRepository categoryRepository;
   private final UserRepository userRepository;
   private final CourseCompletenessService completenessService;
   private final AuditService auditService;
   private final CourseService courseService;

   @Transactional
   public CourseReviewResponses.SubmissionResult submit(String username, Long courseId, CourseReviewRequests.SubmitRequest request) {
      User owner = this.currentUser(username);
      Course course = this.lockOwnedCourse(owner, courseId);
      if (course.getStatus() != CourseStatus.DRAFT) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Only DRAFT courses can be submitted for review");
      } else {
         this.checkVersion(course, request.version());
         this.completenessService.requireComplete(course);
         String before = course.getStatus().name();
         course.setStatus(CourseStatus.PENDING_REVIEW);
         course.touch();
         this.courseRepository.saveAndFlush(course);
         Instant now = Instant.now();
         CourseReview review = CourseReview.builder().courseId(courseId).submitterId(owner.getId()).submittedVersion(course.getVersion()).submittedAt(now).reviewStatus(ReviewStatus.PENDING).build();
         this.courseReviewRepository.saveAndFlush(review);
         this.auditService.record(owner.getId(), AuditAction.SUBMIT, "COURSE", courseId, before, CourseStatus.PENDING_REVIEW.name(), (String)null);
         return new CourseReviewResponses.SubmissionResult(this.courseService.toDetail(course), this.toReview(review));
      }
   }

   @Transactional
   public CourseResponses.Detail revise(String username, Long courseId, CourseReviewRequests.ReviseRequest request) {
      User owner = this.currentUser(username);
      Course course = this.lockOwnedCourse(owner, courseId);
      if (course.getStatus() != CourseStatus.REJECTED && course.getStatus() != CourseStatus.OFFLINE) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Only REJECTED or OFFLINE courses can start a revision");
      } else {
         this.checkVersion(course, request.version());
         String before = course.getStatus().name();
         course.setStatus(CourseStatus.DRAFT);
         course.touch();
         this.courseRepository.saveAndFlush(course);
         this.auditService.record(owner.getId(), AuditAction.REVISE, "COURSE", courseId, before, CourseStatus.DRAFT.name(), (String)null);
         return this.courseService.toDetail(course);
      }
   }

   @Transactional(
      readOnly = true
   )
   public List<CourseReviewResponses.Review> listReviews(String username, Long courseId) {
      User owner = this.currentUser(username);
      this.requireOwnedCourse(owner, courseId);
      return this.courseReviewRepository.findByCourseIdOrderByIdDesc(courseId).stream().map(this::toReview).toList();
   }

   @Transactional(
      readOnly = true
   )
   public PageResponse<CourseReviewResponses.AdminCourseSummary> listAdminCourses(String statusFilter, int page, int size) {
      CourseValidation.validatePage(page, size);
      CourseStatus status = this.parseStatus(statusFilter);
      Pageable pageable = PageRequest.of(page, size, Sort.by(new Sort.Order[]{Order.desc("updatedAt"), Order.desc("id")}));
      Page<Course> result = status == null ? this.courseRepository.findAll(pageable) : this.courseRepository.findByStatus(status, pageable);
      List<Course> courses = result.getContent();
      Map<Long, User> users = new HashMap();
      this.userRepository.findAllById(courses.stream().map(Course::getOwnerId).toList()).forEach((user) -> users.put(user.getId(), user));
      Map<Long, Category> categories = new HashMap();
      this.categoryRepository.findAllById(courses.stream().map(Course::getCategoryId).filter(Objects::nonNull).toList()).forEach((category) -> categories.put(category.getId(), category));
      Map<Long, CourseReview> latestReviews = new HashMap();
      if (!courses.isEmpty()) {
         this.courseReviewRepository.findByCourseIdInOrderByIdDesc(courses.stream().map(Course::getId).toList()).forEach((review) -> latestReviews.putIfAbsent(review.getCourseId(), review));
      }

      List<CourseReviewResponses.AdminCourseSummary> items = courses.stream().map((course) -> {
         User owner = (User)users.get(course.getOwnerId());
         Category category = course.getCategoryId() == null ? null : (Category)categories.get(course.getCategoryId());
         CourseReview latest = (CourseReview)latestReviews.get(course.getId());
         return new CourseReviewResponses.AdminCourseSummary(course.getId(), course.getCourseName(), this.displayName(owner), category == null ? null : category.getName(), course.getStatus().name(), course.getVersion(), latest == null ? null : latest.getSubmittedAt(), latest == null ? null : latest.getId());
      }).toList();
      return PageResponse.<CourseReviewResponses.AdminCourseSummary>of(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
   }

   @Transactional(
      readOnly = true
   )
   public CourseReviewResponses.AdminCourseDetail getAdminCourse(Long courseId) {
      Course course = this.requireCourse(courseId);
      return this.toAdminDetail(course);
   }

   @Transactional(
      readOnly = true
   )
   public List<CourseReviewResponses.Review> listAdminReviews(Long courseId) {
      this.requireCourse(courseId);
      return this.courseReviewRepository.findByCourseIdOrderByIdDesc(courseId).stream().map(this::toReview).toList();
   }

   @Transactional
   public CourseReviewResponses.AdminDecisionResult approve(String username, Long courseId, CourseReviewRequests.DecisionRequest request) {
      User admin = this.currentUser(username);
      Course course = this.lockCourse(courseId);
      this.requirePending(course);
      this.checkVersion(course, request.version());
      CourseReview review = this.requirePendingReview(course, request.reviewId());
      String comment = CourseValidation.optionalText(request.comment(), "comment", 500);
      String before = course.getStatus().name();
      course.setStatus(CourseStatus.PUBLISHED);
      course.touch();
      review.setReviewerId(admin.getId());
      review.setReviewedAt(Instant.now());
      review.setReviewStatus(ReviewStatus.APPROVED);
      review.setReviewComment(comment);
      this.courseReviewRepository.saveAndFlush(review);
      this.courseRepository.saveAndFlush(course);
      this.auditService.record(admin.getId(), AuditAction.APPROVE, "COURSE", courseId, before, CourseStatus.PUBLISHED.name(), comment);
      return new CourseReviewResponses.AdminDecisionResult(this.toAdminDetail(course), this.toReview(review));
   }

   @Transactional
   public CourseReviewResponses.AdminDecisionResult reject(String username, Long courseId, CourseReviewRequests.DecisionRequest request) {
      User admin = this.currentUser(username);
      Course course = this.lockCourse(courseId);
      this.requirePending(course);
      this.checkVersion(course, request.version());
      String comment = CourseValidation.requireText(request.comment(), "comment", 500);
      CourseReview review = this.requirePendingReview(course, request.reviewId());
      String before = course.getStatus().name();
      course.setStatus(CourseStatus.REJECTED);
      course.touch();
      review.setReviewerId(admin.getId());
      review.setReviewedAt(Instant.now());
      review.setReviewStatus(ReviewStatus.REJECTED);
      review.setReviewComment(comment);
      this.courseReviewRepository.saveAndFlush(review);
      this.courseRepository.saveAndFlush(course);
      this.auditService.record(admin.getId(), AuditAction.REJECT, "COURSE", courseId, before, CourseStatus.REJECTED.name(), comment);
      return new CourseReviewResponses.AdminDecisionResult(this.toAdminDetail(course), this.toReview(review));
   }

   @Transactional
   public CourseReviewResponses.AdminDecisionResult offline(String username, Long courseId, CourseReviewRequests.OfflineRequest request) {
      User admin = this.currentUser(username);
      Course course = this.lockCourse(courseId);
      if (course.getStatus() != CourseStatus.PUBLISHED) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Only PUBLISHED courses can be taken offline");
      } else {
         this.checkVersion(course, request.version());
         String comment = CourseValidation.requireText(request.comment(), "comment", 500);
         CourseReview approvedReview = this.requireApprovedReview(course, request.reviewId());
         Instant now = Instant.now();
         String before = course.getStatus().name();
         CourseReview offlineReview = CourseReview.builder().courseId(courseId).submitterId(approvedReview.getSubmitterId()).reviewerId(admin.getId()).submittedVersion(course.getVersion()).submittedAt(now).reviewedAt(now).reviewStatus(ReviewStatus.OFFLINE).reviewComment(comment).build();
         this.courseReviewRepository.saveAndFlush(offlineReview);
         course.setStatus(CourseStatus.OFFLINE);
         course.touch();
         this.courseRepository.saveAndFlush(course);
         this.auditService.record(admin.getId(), AuditAction.OFFLINE, "COURSE", courseId, before, CourseStatus.OFFLINE.name(), comment);
         return new CourseReviewResponses.AdminDecisionResult(this.toAdminDetail(course), this.toReview(offlineReview));
      }
   }

   private User currentUser(String username) {
      return (User)this.userRepository.findByUsername(username).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "User not found"));
   }

   private Course requireOwnedCourse(User owner, Long courseId) {
      return (Course)this.courseRepository.findByIdAndOwnerId(courseId, owner.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
   }

   private Course lockOwnedCourse(User owner, Long courseId) {
      return (Course)this.courseRepository.findByIdAndOwnerIdForUpdate(courseId, owner.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
   }

   private Course requireCourse(Long courseId) {
      return (Course)this.courseRepository.findById(courseId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
   }

   private Course lockCourse(Long courseId) {
      return (Course)this.courseRepository.findByIdForUpdate(courseId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Course not found"));
   }

   private void requirePending(Course course) {
      if (course.getStatus() != CourseStatus.PENDING_REVIEW) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Only PENDING_REVIEW courses can be approved or rejected");
      }
   }

   private CourseReview requirePendingReview(Course course, Long reviewId) {
      CourseReview review = (CourseReview)this.courseReviewRepository.findByIdAndCourseId(reviewId, course.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Review not found"));
      CourseReview latest = (CourseReview)this.courseReviewRepository.findTopByCourseIdOrderByIdDesc(course.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Review not found"));
      if (Objects.equals(latest.getId(), review.getId()) && review.getReviewStatus() == ReviewStatus.PENDING) {
         if (!Objects.equals(review.getSubmittedVersion(), course.getVersion())) {
            throw new BusinessException(ErrorCode.VERSION_CONFLICT, "Review submitted version does not match the current course version");
         } else {
            return review;
         }
      } else {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "Review is not the current pending submission");
      }
   }

   private CourseReview requireApprovedReview(Course course, Long reviewId) {
      CourseReview latest = (CourseReview)this.courseReviewRepository.findTopByCourseIdOrderByIdDesc(course.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Review not found"));
      if (reviewId != null) {
         CourseReview requested = (CourseReview)this.courseReviewRepository.findByIdAndCourseId(reviewId, course.getId()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Review not found"));
         if (!Objects.equals(requested.getId(), latest.getId())) {
            throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "reviewId is not the latest review");
         }
      }

      if (latest.getReviewStatus() != ReviewStatus.APPROVED) {
         throw new BusinessException(ErrorCode.COURSE_STATE_CONFLICT, "The latest review is not an approval");
      } else {
         return latest;
      }
   }

   private void checkVersion(Course course, Long expectedVersion) {
      if (expectedVersion == null || !Objects.equals(course.getVersion(), expectedVersion)) {
         throw new BusinessException(ErrorCode.VERSION_CONFLICT, "Course version conflict");
      }
   }

   private CourseStatus parseStatus(String statusFilter) {
      if (statusFilter != null && !statusFilter.isBlank() && !statusFilter.trim().equalsIgnoreCase("ALL")) {
         try {
            return CourseStatus.valueOf(statusFilter.trim().toUpperCase());
         } catch (IllegalArgumentException var3) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "status: invalid course status");
         }
      } else {
         return null;
      }
   }

   private CourseReviewResponses.AdminCourseDetail toAdminDetail(Course course) {
      CourseResponses.Detail detail = this.courseService.toDetail(course);
      User owner = (User)this.userRepository.findById(course.getOwnerId()).orElse((Object)null);
      Category category = course.getCategoryId() == null ? null : (Category)this.categoryRepository.findById(course.getCategoryId()).orElse((Object)null);
      CompletenessResponse completeness = this.completenessService.validate(course);
      List<CourseReviewResponses.Review> reviews = this.courseReviewRepository.findByCourseIdOrderByIdDesc(course.getId()).stream().map(this::toReview).toList();
      return new CourseReviewResponses.AdminCourseDetail(detail.id(), detail.courseName(), detail.coverUrl(), detail.description(), detail.categoryId(), category == null ? null : category.getName(), course.getOwnerId(), this.displayName(owner), owner == null ? null : owner.getUsername(), detail.status().name(), detail.version(), detail.everPublished(), detail.firstPublishedAt(), detail.createdAt(), detail.updatedAt(), detail.chapters(), completeness, reviews.isEmpty() ? null : (CourseReviewResponses.Review)reviews.get(0), reviews);
   }

   private CourseReviewResponses.Review toReview(CourseReview review) {
      return new CourseReviewResponses.Review(review.getId(), review.getCourseId(), review.getSubmitterId(), review.getReviewerId(), review.getSubmittedVersion(), review.getSubmittedAt(), review.getReviewedAt(), review.getReviewStatus().name(), review.getReviewComment());
   }

   private String displayName(User user) {
      if (user == null) {
         return null;
      } else {
         return user.getDisplayName() != null && !user.getDisplayName().isBlank() ? user.getDisplayName() : user.getUsername();
      }
   }

   @Generated
   public CourseReviewService(final CourseRepository courseRepository, final CourseReviewRepository courseReviewRepository, final CategoryRepository categoryRepository, final UserRepository userRepository, final CourseCompletenessService completenessService, final AuditService auditService, final CourseService courseService) {
      this.courseRepository = courseRepository;
      this.courseReviewRepository = courseReviewRepository;
      this.categoryRepository = categoryRepository;
      this.userRepository = userRepository;
      this.completenessService = completenessService;
      this.auditService = auditService;
      this.courseService = courseService;
   }
}
