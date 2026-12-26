package com.oceanmooc.backend.quiz;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.Generated;

@Entity
@Table(
   name = "quiz",
   uniqueConstraints = {@UniqueConstraint(
   name = "uk_quiz_chapter",
   columnNames = {"chapter_id"}
)},
   indexes = {@Index(
   name = "idx_quiz_course",
   columnList = "course_id"
)}
)
public class Quiz {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "course_id",
      nullable = false
   )
   private Long courseId;
   @Column(
      name = "chapter_id",
      nullable = false
   )
   private Long chapterId;
   @Column(
      name = "open_at"
   )
   private Instant openAt;
   @Column(
      name = "close_at"
   )
   private Instant closeAt;
   @Column(
      name = "created_at",
      nullable = false,
      updatable = false
   )
   private Instant createdAt;
   @Column(
      name = "updated_at",
      nullable = false
   )
   private Instant updatedAt;

   @PrePersist
   void onCreate() {
      Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
      if (this.createdAt == null) {
         this.createdAt = now;
      }

      if (this.updatedAt == null) {
         this.updatedAt = now;
      }

   }

   @PreUpdate
   void onUpdate() {
      this.updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
   }

   @Generated
   public static QuizBuilder builder() {
      return new QuizBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getCourseId() {
      return this.courseId;
   }

   @Generated
   public Long getChapterId() {
      return this.chapterId;
   }

   @Generated
   public Instant getOpenAt() {
      return this.openAt;
   }

   @Generated
   public Instant getCloseAt() {
      return this.closeAt;
   }

   @Generated
   public Instant getCreatedAt() {
      return this.createdAt;
   }

   @Generated
   public Instant getUpdatedAt() {
      return this.updatedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setCourseId(final Long courseId) {
      this.courseId = courseId;
   }

   @Generated
   public void setChapterId(final Long chapterId) {
      this.chapterId = chapterId;
   }

   @Generated
   public void setOpenAt(final Instant openAt) {
      this.openAt = openAt;
   }

   @Generated
   public void setCloseAt(final Instant closeAt) {
      this.closeAt = closeAt;
   }

   @Generated
   public void setCreatedAt(final Instant createdAt) {
      this.createdAt = createdAt;
   }

   @Generated
   public void setUpdatedAt(final Instant updatedAt) {
      this.updatedAt = updatedAt;
   }

   @Generated
   public Quiz() {
   }

   @Generated
   public Quiz(final Long id, final Long courseId, final Long chapterId, final Instant openAt, final Instant closeAt, final Instant createdAt, final Instant updatedAt) {
      this.id = id;
      this.courseId = courseId;
      this.chapterId = chapterId;
      this.openAt = openAt;
      this.closeAt = closeAt;
      this.createdAt = createdAt;
      this.updatedAt = updatedAt;
   }

   @Generated
   public static class QuizBuilder {
      @Generated
      private Long id;
      @Generated
      private Long courseId;
      @Generated
      private Long chapterId;
      @Generated
      private Instant openAt;
      @Generated
      private Instant closeAt;
      @Generated
      private Instant createdAt;
      @Generated
      private Instant updatedAt;

      @Generated
      QuizBuilder() {
      }

      @Generated
      public QuizBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public QuizBuilder courseId(final Long courseId) {
         this.courseId = courseId;
         return this;
      }

      @Generated
      public QuizBuilder chapterId(final Long chapterId) {
         this.chapterId = chapterId;
         return this;
      }

      @Generated
      public QuizBuilder openAt(final Instant openAt) {
         this.openAt = openAt;
         return this;
      }

      @Generated
      public QuizBuilder closeAt(final Instant closeAt) {
         this.closeAt = closeAt;
         return this;
      }

      @Generated
      public QuizBuilder createdAt(final Instant createdAt) {
         this.createdAt = createdAt;
         return this;
      }

      @Generated
      public QuizBuilder updatedAt(final Instant updatedAt) {
         this.updatedAt = updatedAt;
         return this;
      }

      @Generated
      public Quiz build() {
         return new Quiz(this.id, this.courseId, this.chapterId, this.openAt, this.closeAt, this.createdAt, this.updatedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "Quiz.QuizBuilder(id=" + var10000 + ", courseId=" + this.courseId + ", chapterId=" + this.chapterId + ", openAt=" + String.valueOf(this.openAt) + ", closeAt=" + String.valueOf(this.closeAt) + ", createdAt=" + String.valueOf(this.createdAt) + ", updatedAt=" + String.valueOf(this.updatedAt) + ")";
      }
   }
}
