package com.oceanmooc.backend.student;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Generated;

@Entity
@Table(
   name = "video_progress",
   uniqueConstraints = {@UniqueConstraint(
   name = "uk_video_progress_student_video",
   columnNames = {"student_id", "video_id"}
)},
   indexes = {@Index(
   name = "idx_video_progress_student_course",
   columnList = "student_id, course_id"
)}
)
public class VideoProgress {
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
   @Column(
      name = "last_position_seconds",
      nullable = false
   )
   private double lastPositionSeconds;
   @Column(
      name = "covered_seconds",
      nullable = false
   )
   private double coveredSeconds;
   @Column(
      name = "active_seconds_total",
      nullable = false
   )
   private double activeSecondsTotal;
   @Column(
      name = "updated_at",
      nullable = false
   )
   private Instant updatedAt;

   @Generated
   public static VideoProgressBuilder builder() {
      return new VideoProgressBuilder();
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
   public double getLastPositionSeconds() {
      return this.lastPositionSeconds;
   }

   @Generated
   public double getCoveredSeconds() {
      return this.coveredSeconds;
   }

   @Generated
   public double getActiveSecondsTotal() {
      return this.activeSecondsTotal;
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
   public void setLastPositionSeconds(final double lastPositionSeconds) {
      this.lastPositionSeconds = lastPositionSeconds;
   }

   @Generated
   public void setCoveredSeconds(final double coveredSeconds) {
      this.coveredSeconds = coveredSeconds;
   }

   @Generated
   public void setActiveSecondsTotal(final double activeSecondsTotal) {
      this.activeSecondsTotal = activeSecondsTotal;
   }

   @Generated
   public void setUpdatedAt(final Instant updatedAt) {
      this.updatedAt = updatedAt;
   }

   @Generated
   public VideoProgress() {
   }

   @Generated
   public VideoProgress(final Long id, final Long studentId, final Long courseId, final Long videoId, final double lastPositionSeconds, final double coveredSeconds, final double activeSecondsTotal, final Instant updatedAt) {
      this.id = id;
      this.studentId = studentId;
      this.courseId = courseId;
      this.videoId = videoId;
      this.lastPositionSeconds = lastPositionSeconds;
      this.coveredSeconds = coveredSeconds;
      this.activeSecondsTotal = activeSecondsTotal;
      this.updatedAt = updatedAt;
   }

   @Generated
   public static class VideoProgressBuilder {
      @Generated
      private Long id;
      @Generated
      private Long studentId;
      @Generated
      private Long courseId;
      @Generated
      private Long videoId;
      @Generated
      private double lastPositionSeconds;
      @Generated
      private double coveredSeconds;
      @Generated
      private double activeSecondsTotal;
      @Generated
      private Instant updatedAt;

      @Generated
      VideoProgressBuilder() {
      }

      @Generated
      public VideoProgressBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public VideoProgressBuilder studentId(final Long studentId) {
         this.studentId = studentId;
         return this;
      }

      @Generated
      public VideoProgressBuilder courseId(final Long courseId) {
         this.courseId = courseId;
         return this;
      }

      @Generated
      public VideoProgressBuilder videoId(final Long videoId) {
         this.videoId = videoId;
         return this;
      }

      @Generated
      public VideoProgressBuilder lastPositionSeconds(final double lastPositionSeconds) {
         this.lastPositionSeconds = lastPositionSeconds;
         return this;
      }

      @Generated
      public VideoProgressBuilder coveredSeconds(final double coveredSeconds) {
         this.coveredSeconds = coveredSeconds;
         return this;
      }

      @Generated
      public VideoProgressBuilder activeSecondsTotal(final double activeSecondsTotal) {
         this.activeSecondsTotal = activeSecondsTotal;
         return this;
      }

      @Generated
      public VideoProgressBuilder updatedAt(final Instant updatedAt) {
         this.updatedAt = updatedAt;
         return this;
      }

      @Generated
      public VideoProgress build() {
         return new VideoProgress(this.id, this.studentId, this.courseId, this.videoId, this.lastPositionSeconds, this.coveredSeconds, this.activeSecondsTotal, this.updatedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "VideoProgress.VideoProgressBuilder(id=" + var10000 + ", studentId=" + this.studentId + ", courseId=" + this.courseId + ", videoId=" + this.videoId + ", lastPositionSeconds=" + this.lastPositionSeconds + ", coveredSeconds=" + this.coveredSeconds + ", activeSecondsTotal=" + this.activeSecondsTotal + ", updatedAt=" + String.valueOf(this.updatedAt) + ")";
      }
   }
}
