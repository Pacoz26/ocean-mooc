package com.oceanmooc.backend.quiz;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Generated;

@Entity
@Table(
   name = "quiz_submission",
   uniqueConstraints = {@UniqueConstraint(
   name = "uk_quiz_submission_student_request",
   columnNames = {"student_id", "request_id"}
)},
   indexes = {@Index(
   name = "idx_quiz_submission_quiz",
   columnList = "quiz_id, submitted_at, id"
), @Index(
   name = "idx_quiz_submission_student",
   columnList = "student_id, submitted_at, id"
), @Index(
   name = "idx_quiz_submission_course",
   columnList = "course_id, submitted_at, id"
)}
)
public class QuizSubmission {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "quiz_id",
      nullable = false
   )
   private Long quizId;
   @Column(
      name = "course_id",
      nullable = false
   )
   private Long courseId;
   @Column(
      name = "student_id",
      nullable = false
   )
   private Long studentId;
   @Column(
      name = "request_id",
      nullable = false,
      length = 128
   )
   private String requestId;
   @Column(
      name = "request_digest",
      nullable = false,
      length = 64
   )
   private String requestDigest;
   @Column(
      nullable = false,
      precision = 10,
      scale = 2
   )
   private BigDecimal score;
   @Column(
      name = "max_score",
      nullable = false,
      precision = 10,
      scale = 2
   )
   private BigDecimal maxScore;
   @Column(
      name = "submitted_at",
      nullable = false,
      updatable = false
   )
   private Instant submittedAt;

   @Generated
   public static QuizSubmissionBuilder builder() {
      return new QuizSubmissionBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getQuizId() {
      return this.quizId;
   }

   @Generated
   public Long getCourseId() {
      return this.courseId;
   }

   @Generated
   public Long getStudentId() {
      return this.studentId;
   }

   @Generated
   public String getRequestId() {
      return this.requestId;
   }

   @Generated
   public String getRequestDigest() {
      return this.requestDigest;
   }

   @Generated
   public BigDecimal getScore() {
      return this.score;
   }

   @Generated
   public BigDecimal getMaxScore() {
      return this.maxScore;
   }

   @Generated
   public Instant getSubmittedAt() {
      return this.submittedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setQuizId(final Long quizId) {
      this.quizId = quizId;
   }

   @Generated
   public void setCourseId(final Long courseId) {
      this.courseId = courseId;
   }

   @Generated
   public void setStudentId(final Long studentId) {
      this.studentId = studentId;
   }

   @Generated
   public void setRequestId(final String requestId) {
      this.requestId = requestId;
   }

   @Generated
   public void setRequestDigest(final String requestDigest) {
      this.requestDigest = requestDigest;
   }

   @Generated
   public void setScore(final BigDecimal score) {
      this.score = score;
   }

   @Generated
   public void setMaxScore(final BigDecimal maxScore) {
      this.maxScore = maxScore;
   }

   @Generated
   public void setSubmittedAt(final Instant submittedAt) {
      this.submittedAt = submittedAt;
   }

   @Generated
   public QuizSubmission() {
   }

   @Generated
   public QuizSubmission(final Long id, final Long quizId, final Long courseId, final Long studentId, final String requestId, final String requestDigest, final BigDecimal score, final BigDecimal maxScore, final Instant submittedAt) {
      this.id = id;
      this.quizId = quizId;
      this.courseId = courseId;
      this.studentId = studentId;
      this.requestId = requestId;
      this.requestDigest = requestDigest;
      this.score = score;
      this.maxScore = maxScore;
      this.submittedAt = submittedAt;
   }

   @Generated
   public static class QuizSubmissionBuilder {
      @Generated
      private Long id;
      @Generated
      private Long quizId;
      @Generated
      private Long courseId;
      @Generated
      private Long studentId;
      @Generated
      private String requestId;
      @Generated
      private String requestDigest;
      @Generated
      private BigDecimal score;
      @Generated
      private BigDecimal maxScore;
      @Generated
      private Instant submittedAt;

      @Generated
      QuizSubmissionBuilder() {
      }

      @Generated
      public QuizSubmissionBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public QuizSubmissionBuilder quizId(final Long quizId) {
         this.quizId = quizId;
         return this;
      }

      @Generated
      public QuizSubmissionBuilder courseId(final Long courseId) {
         this.courseId = courseId;
         return this;
      }

      @Generated
      public QuizSubmissionBuilder studentId(final Long studentId) {
         this.studentId = studentId;
         return this;
      }

      @Generated
      public QuizSubmissionBuilder requestId(final String requestId) {
         this.requestId = requestId;
         return this;
      }

      @Generated
      public QuizSubmissionBuilder requestDigest(final String requestDigest) {
         this.requestDigest = requestDigest;
         return this;
      }

      @Generated
      public QuizSubmissionBuilder score(final BigDecimal score) {
         this.score = score;
         return this;
      }

      @Generated
      public QuizSubmissionBuilder maxScore(final BigDecimal maxScore) {
         this.maxScore = maxScore;
         return this;
      }

      @Generated
      public QuizSubmissionBuilder submittedAt(final Instant submittedAt) {
         this.submittedAt = submittedAt;
         return this;
      }

      @Generated
      public QuizSubmission build() {
         return new QuizSubmission(this.id, this.quizId, this.courseId, this.studentId, this.requestId, this.requestDigest, this.score, this.maxScore, this.submittedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "QuizSubmission.QuizSubmissionBuilder(id=" + var10000 + ", quizId=" + this.quizId + ", courseId=" + this.courseId + ", studentId=" + this.studentId + ", requestId=" + this.requestId + ", requestDigest=" + this.requestDigest + ", score=" + String.valueOf(this.score) + ", maxScore=" + String.valueOf(this.maxScore) + ", submittedAt=" + String.valueOf(this.submittedAt) + ")";
      }
   }
}
