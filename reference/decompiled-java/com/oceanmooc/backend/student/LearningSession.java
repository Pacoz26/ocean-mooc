package com.oceanmooc.backend.student;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Generated;

@Entity
@Table(
   name = "learning_session",
   indexes = {@Index(
   name = "idx_learning_session_student",
   columnList = "student_id, status"
)}
)
public class LearningSession {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "student_id",
      nullable = false
   )
   private Long studentId;
   @Column(
      name = "course_id",
      nullable = false
   )
   private Long courseId;
   @Column(
      name = "video_id",
      nullable = false
   )
   private Long videoId;
   @Enumerated(EnumType.STRING)
   @Column(
      nullable = false,
      length = 20
   )
   private LearningSessionStatus status;
   @Column(
      name = "active_student_id",
      unique = true
   )
   private Long activeStudentId;
   @Column(
      name = "active_seconds_total",
      nullable = false
   )
   private double activeSecondsTotal;
   @Column(
      name = "max_sequence",
      nullable = false
   )
   private int maxSequence;
   @Column(
      name = "created_at",
      nullable = false,
      updatable = false
   )
   private Instant createdAt;
   @Column(
      name = "last_activity_at",
      nullable = false
   )
   private Instant lastActivityAt;
   @Column(
      name = "invalidated_at"
   )
   private Instant invalidatedAt;

   @Generated
   public static LearningSessionBuilder builder() {
      return new LearningSessionBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getStudentId() {
      return this.studentId;
   }

   @Generated
   public Long getCourseId() {
      return this.courseId;
   }

   @Generated
   public Long getVideoId() {
      return this.videoId;
   }

   @Generated
   public LearningSessionStatus getStatus() {
      return this.status;
   }

   @Generated
   public Long getActiveStudentId() {
      return this.activeStudentId;
   }

   @Generated
   public double getActiveSecondsTotal() {
      return this.activeSecondsTotal;
   }

   @Generated
   public int getMaxSequence() {
      return this.maxSequence;
   }

   @Generated
   public Instant getCreatedAt() {
      return this.createdAt;
   }

   @Generated
   public Instant getLastActivityAt() {
      return this.lastActivityAt;
   }

   @Generated
   public Instant getInvalidatedAt() {
      return this.invalidatedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setStudentId(final Long studentId) {
      this.studentId = studentId;
   }

   @Generated
   public void setCourseId(final Long courseId) {
      this.courseId = courseId;
   }

   @Generated
   public void setVideoId(final Long videoId) {
      this.videoId = videoId;
   }

   @Generated
   public void setStatus(final LearningSessionStatus status) {
      this.status = status;
   }

   @Generated
   public void setActiveStudentId(final Long activeStudentId) {
      this.activeStudentId = activeStudentId;
   }

   @Generated
   public void setActiveSecondsTotal(final double activeSecondsTotal) {
      this.activeSecondsTotal = activeSecondsTotal;
   }

   @Generated
   public void setMaxSequence(final int maxSequence) {
      this.maxSequence = maxSequence;
   }

   @Generated
   public void setCreatedAt(final Instant createdAt) {
      this.createdAt = createdAt;
   }

   @Generated
   public void setLastActivityAt(final Instant lastActivityAt) {
      this.lastActivityAt = lastActivityAt;
   }

   @Generated
   public void setInvalidatedAt(final Instant invalidatedAt) {
      this.invalidatedAt = invalidatedAt;
   }

   @Generated
   public LearningSession() {
   }

   @Generated
   public LearningSession(final Long id, final Long studentId, final Long courseId, final Long videoId, final LearningSessionStatus status, final Long activeStudentId, final double activeSecondsTotal, final int maxSequence, final Instant createdAt, final Instant lastActivityAt, final Instant invalidatedAt) {
      this.id = id;
      this.studentId = studentId;
      this.courseId = courseId;
      this.videoId = videoId;
      this.status = status;
      this.activeStudentId = activeStudentId;
      this.activeSecondsTotal = activeSecondsTotal;
      this.maxSequence = maxSequence;
      this.createdAt = createdAt;
      this.lastActivityAt = lastActivityAt;
      this.invalidatedAt = invalidatedAt;
   }

   @Generated
   public static class LearningSessionBuilder {
      @Generated
      private Long id;
      @Generated
      private Long studentId;
      @Generated
      private Long courseId;
      @Generated
      private Long videoId;
      @Generated
      private LearningSessionStatus status;
      @Generated
      private Long activeStudentId;
      @Generated
      private double activeSecondsTotal;
      @Generated
      private int maxSequence;
      @Generated
      private Instant createdAt;
      @Generated
      private Instant lastActivityAt;
      @Generated
      private Instant invalidatedAt;

      @Generated
      LearningSessionBuilder() {
      }

      @Generated
      public LearningSessionBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public LearningSessionBuilder studentId(final Long studentId) {
         this.studentId = studentId;
         return this;
      }

      @Generated
      public LearningSessionBuilder courseId(final Long courseId) {
         this.courseId = courseId;
         return this;
      }

      @Generated
      public LearningSessionBuilder videoId(final Long videoId) {
         this.videoId = videoId;
         return this;
      }

      @Generated
      public LearningSessionBuilder status(final LearningSessionStatus status) {
         this.status = status;
         return this;
      }

      @Generated
      public LearningSessionBuilder activeStudentId(final Long activeStudentId) {
         this.activeStudentId = activeStudentId;
         return this;
      }

      @Generated
      public LearningSessionBuilder activeSecondsTotal(final double activeSecondsTotal) {
         this.activeSecondsTotal = activeSecondsTotal;
         return this;
      }

      @Generated
      public LearningSessionBuilder maxSequence(final int maxSequence) {
         this.maxSequence = maxSequence;
         return this;
      }

      @Generated
      public LearningSessionBuilder createdAt(final Instant createdAt) {
         this.createdAt = createdAt;
         return this;
      }

      @Generated
      public LearningSessionBuilder lastActivityAt(final Instant lastActivityAt) {
         this.lastActivityAt = lastActivityAt;
         return this;
      }

      @Generated
      public LearningSessionBuilder invalidatedAt(final Instant invalidatedAt) {
         this.invalidatedAt = invalidatedAt;
         return this;
      }

      @Generated
      public LearningSession build() {
         return new LearningSession(this.id, this.studentId, this.courseId, this.videoId, this.status, this.activeStudentId, this.activeSecondsTotal, this.maxSequence, this.createdAt, this.lastActivityAt, this.invalidatedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "LearningSession.LearningSessionBuilder(id=" + var10000 + ", studentId=" + this.studentId + ", courseId=" + this.courseId + ", videoId=" + this.videoId + ", status=" + String.valueOf(this.status) + ", activeStudentId=" + this.activeStudentId + ", activeSecondsTotal=" + this.activeSecondsTotal + ", maxSequence=" + this.maxSequence + ", createdAt=" + String.valueOf(this.createdAt) + ", lastActivityAt=" + String.valueOf(this.lastActivityAt) + ", invalidatedAt=" + String.valueOf(this.invalidatedAt) + ")";
      }
   }
}
