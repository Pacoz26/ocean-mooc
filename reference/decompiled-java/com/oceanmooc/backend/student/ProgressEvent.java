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
   name = "progress_event",
   uniqueConstraints = {@UniqueConstraint(
   name = "uk_progress_event_session_sequence",
   columnNames = {"session_id", "sequence_no"}
)},
   indexes = {@Index(
   name = "idx_progress_event_session",
   columnList = "session_id, sequence_no"
)}
)
public class ProgressEvent {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "session_id",
      nullable = false
   )
   private Long sessionId;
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
      name = "sequence_no",
      nullable = false
   )
   private int sequence;
   @Column(
      name = "from_seconds",
      nullable = false
   )
   private double fromSeconds;
   @Column(
      name = "to_seconds",
      nullable = false
   )
   private double toSeconds;
   @Column(
      name = "position_seconds",
      nullable = false
   )
   private double positionSeconds;
   @Column(
      name = "active_seconds",
      nullable = false
   )
   private double activeSeconds;
   @Column(
      name = "playback_rate",
      nullable = false
   )
   private double playbackRate;
   @Column(
      name = "payload_digest",
      nullable = false,
      length = 64
   )
   private String payloadDigest;
   @Column(
      name = "received_at",
      nullable = false,
      updatable = false
   )
   private Instant receivedAt;

   @Generated
   public static ProgressEventBuilder builder() {
      return new ProgressEventBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getSessionId() {
      return this.sessionId;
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
   public int getSequence() {
      return this.sequence;
   }

   @Generated
   public double getFromSeconds() {
      return this.fromSeconds;
   }

   @Generated
   public double getToSeconds() {
      return this.toSeconds;
   }

   @Generated
   public double getPositionSeconds() {
      return this.positionSeconds;
   }

   @Generated
   public double getActiveSeconds() {
      return this.activeSeconds;
   }

   @Generated
   public double getPlaybackRate() {
      return this.playbackRate;
   }

   @Generated
   public String getPayloadDigest() {
      return this.payloadDigest;
   }

   @Generated
   public Instant getReceivedAt() {
      return this.receivedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setSessionId(final Long sessionId) {
      this.sessionId = sessionId;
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
   public void setSequence(final int sequence) {
      this.sequence = sequence;
   }

   @Generated
   public void setFromSeconds(final double fromSeconds) {
      this.fromSeconds = fromSeconds;
   }

   @Generated
   public void setToSeconds(final double toSeconds) {
      this.toSeconds = toSeconds;
   }

   @Generated
   public void setPositionSeconds(final double positionSeconds) {
      this.positionSeconds = positionSeconds;
   }

   @Generated
   public void setActiveSeconds(final double activeSeconds) {
      this.activeSeconds = activeSeconds;
   }

   @Generated
   public void setPlaybackRate(final double playbackRate) {
      this.playbackRate = playbackRate;
   }

   @Generated
   public void setPayloadDigest(final String payloadDigest) {
      this.payloadDigest = payloadDigest;
   }

   @Generated
   public void setReceivedAt(final Instant receivedAt) {
      this.receivedAt = receivedAt;
   }

   @Generated
   public ProgressEvent() {
   }

   @Generated
   public ProgressEvent(final Long id, final Long sessionId, final Long studentId, final Long courseId, final Long videoId, final int sequence, final double fromSeconds, final double toSeconds, final double positionSeconds, final double activeSeconds, final double playbackRate, final String payloadDigest, final Instant receivedAt) {
      this.id = id;
      this.sessionId = sessionId;
      this.studentId = studentId;
      this.courseId = courseId;
      this.videoId = videoId;
      this.sequence = sequence;
      this.fromSeconds = fromSeconds;
      this.toSeconds = toSeconds;
      this.positionSeconds = positionSeconds;
      this.activeSeconds = activeSeconds;
      this.playbackRate = playbackRate;
      this.payloadDigest = payloadDigest;
      this.receivedAt = receivedAt;
   }

   @Generated
   public static class ProgressEventBuilder {
      @Generated
      private Long id;
      @Generated
      private Long sessionId;
      @Generated
      private Long studentId;
      @Generated
      private Long courseId;
      @Generated
      private Long videoId;
      @Generated
      private int sequence;
      @Generated
      private double fromSeconds;
      @Generated
      private double toSeconds;
      @Generated
      private double positionSeconds;
      @Generated
      private double activeSeconds;
      @Generated
      private double playbackRate;
      @Generated
      private String payloadDigest;
      @Generated
      private Instant receivedAt;

      @Generated
      ProgressEventBuilder() {
      }

      @Generated
      public ProgressEventBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public ProgressEventBuilder sessionId(final Long sessionId) {
         this.sessionId = sessionId;
         return this;
      }

      @Generated
      public ProgressEventBuilder studentId(final Long studentId) {
         this.studentId = studentId;
         return this;
      }

      @Generated
      public ProgressEventBuilder courseId(final Long courseId) {
         this.courseId = courseId;
         return this;
      }

      @Generated
      public ProgressEventBuilder videoId(final Long videoId) {
         this.videoId = videoId;
         return this;
      }

      @Generated
      public ProgressEventBuilder sequence(final int sequence) {
         this.sequence = sequence;
         return this;
      }

      @Generated
      public ProgressEventBuilder fromSeconds(final double fromSeconds) {
         this.fromSeconds = fromSeconds;
         return this;
      }

      @Generated
      public ProgressEventBuilder toSeconds(final double toSeconds) {
         this.toSeconds = toSeconds;
         return this;
      }

      @Generated
      public ProgressEventBuilder positionSeconds(final double positionSeconds) {
         this.positionSeconds = positionSeconds;
         return this;
      }

      @Generated
      public ProgressEventBuilder activeSeconds(final double activeSeconds) {
         this.activeSeconds = activeSeconds;
         return this;
      }

      @Generated
      public ProgressEventBuilder playbackRate(final double playbackRate) {
         this.playbackRate = playbackRate;
         return this;
      }

      @Generated
      public ProgressEventBuilder payloadDigest(final String payloadDigest) {
         this.payloadDigest = payloadDigest;
         return this;
      }

      @Generated
      public ProgressEventBuilder receivedAt(final Instant receivedAt) {
         this.receivedAt = receivedAt;
         return this;
      }

      @Generated
      public ProgressEvent build() {
         return new ProgressEvent(this.id, this.sessionId, this.studentId, this.courseId, this.videoId, this.sequence, this.fromSeconds, this.toSeconds, this.positionSeconds, this.activeSeconds, this.playbackRate, this.payloadDigest, this.receivedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "ProgressEvent.ProgressEventBuilder(id=" + var10000 + ", sessionId=" + this.sessionId + ", studentId=" + this.studentId + ", courseId=" + this.courseId + ", videoId=" + this.videoId + ", sequence=" + this.sequence + ", fromSeconds=" + this.fromSeconds + ", toSeconds=" + this.toSeconds + ", positionSeconds=" + this.positionSeconds + ", activeSeconds=" + this.activeSeconds + ", playbackRate=" + this.playbackRate + ", payloadDigest=" + this.payloadDigest + ", receivedAt=" + String.valueOf(this.receivedAt) + ")";
      }
   }
}
