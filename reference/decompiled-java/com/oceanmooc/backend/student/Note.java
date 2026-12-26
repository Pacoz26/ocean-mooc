package com.oceanmooc.backend.student;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.Generated;

@Entity
@Table(
   name = "note",
   indexes = {@Index(
   name = "idx_note_student_course",
   columnList = "student_id, course_id, updated_at, id"
), @Index(
   name = "idx_note_student_video",
   columnList = "student_id, video_id"
)}
)
public class Note {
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
      name = "chapter_id",
      nullable = false
   )
   private Long chapterId;
   @Column(
      name = "video_id",
      nullable = false
   )
   private Long videoId;
   @Column(
      name = "timestamp_seconds",
      nullable = false
   )
   private Double timestampSeconds;
   @Column(
      name = "note_text",
      nullable = false,
      length = 5000
   )
   private String text;
   @Version
   @Column(
      nullable = false
   )
   private Long version;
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
   @Column(
      name = "request_id",
      length = 128
   )
   private String requestId;
   @Column(
      name = "request_digest",
      length = 64
   )
   private String requestDigest;

   @PrePersist
   void onCreate() {
      Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
      if (this.createdAt == null) {
         this.createdAt = now;
      }

      if (this.updatedAt == null) {
         this.updatedAt = now;
      }

      if (this.version == null) {
         this.version = 0L;
      }

   }

   @Generated
   private static Long $default$version() {
      return 0L;
   }

   @Generated
   public static NoteBuilder builder() {
      return new NoteBuilder();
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
   public Long getChapterId() {
      return this.chapterId;
   }

   @Generated
   public Long getVideoId() {
      return this.videoId;
   }

   @Generated
   public Double getTimestampSeconds() {
      return this.timestampSeconds;
   }

   @Generated
   public String getText() {
      return this.text;
   }

   @Generated
   public Long getVersion() {
      return this.version;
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
   public String getRequestId() {
      return this.requestId;
   }

   @Generated
   public String getRequestDigest() {
      return this.requestDigest;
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
   public void setChapterId(final Long chapterId) {
      this.chapterId = chapterId;
   }

   @Generated
   public void setVideoId(final Long videoId) {
      this.videoId = videoId;
   }

   @Generated
   public void setTimestampSeconds(final Double timestampSeconds) {
      this.timestampSeconds = timestampSeconds;
   }

   @Generated
   public void setText(final String text) {
      this.text = text;
   }

   @Generated
   public void setVersion(final Long version) {
      this.version = version;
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
   public void setRequestId(final String requestId) {
      this.requestId = requestId;
   }

   @Generated
   public void setRequestDigest(final String requestDigest) {
      this.requestDigest = requestDigest;
   }

   @Generated
   public Note() {
      this.version = $default$version();
   }

   @Generated
   public Note(final Long id, final Long studentId, final Long courseId, final Long chapterId, final Long videoId, final Double timestampSeconds, final String text, final Long version, final Instant createdAt, final Instant updatedAt, final String requestId, final String requestDigest) {
      this.id = id;
      this.studentId = studentId;
      this.courseId = courseId;
      this.chapterId = chapterId;
      this.videoId = videoId;
      this.timestampSeconds = timestampSeconds;
      this.text = text;
      this.version = version;
      this.createdAt = createdAt;
      this.updatedAt = updatedAt;
      this.requestId = requestId;
      this.requestDigest = requestDigest;
   }

   @Generated
   public static class NoteBuilder {
      @Generated
      private Long id;
      @Generated
      private Long studentId;
      @Generated
      private Long courseId;
      @Generated
      private Long chapterId;
      @Generated
      private Long videoId;
      @Generated
      private Double timestampSeconds;
      @Generated
      private String text;
      @Generated
      private boolean version$set;
      @Generated
      private Long version$value;
      @Generated
      private Instant createdAt;
      @Generated
      private Instant updatedAt;
      @Generated
      private String requestId;
      @Generated
      private String requestDigest;

      @Generated
      NoteBuilder() {
      }

      @Generated
      public NoteBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public NoteBuilder studentId(final Long studentId) {
         this.studentId = studentId;
         return this;
      }

      @Generated
      public NoteBuilder courseId(final Long courseId) {
         this.courseId = courseId;
         return this;
      }

      @Generated
      public NoteBuilder chapterId(final Long chapterId) {
         this.chapterId = chapterId;
         return this;
      }

      @Generated
      public NoteBuilder videoId(final Long videoId) {
         this.videoId = videoId;
         return this;
      }

      @Generated
      public NoteBuilder timestampSeconds(final Double timestampSeconds) {
         this.timestampSeconds = timestampSeconds;
         return this;
      }

      @Generated
      public NoteBuilder text(final String text) {
         this.text = text;
         return this;
      }

      @Generated
      public NoteBuilder version(final Long version) {
         this.version$value = version;
         this.version$set = true;
         return this;
      }

      @Generated
      public NoteBuilder createdAt(final Instant createdAt) {
         this.createdAt = createdAt;
         return this;
      }

      @Generated
      public NoteBuilder updatedAt(final Instant updatedAt) {
         this.updatedAt = updatedAt;
         return this;
      }

      @Generated
      public NoteBuilder requestId(final String requestId) {
         this.requestId = requestId;
         return this;
      }

      @Generated
      public NoteBuilder requestDigest(final String requestDigest) {
         this.requestDigest = requestDigest;
         return this;
      }

      @Generated
      public Note build() {
         Long version$value = this.version$value;
         if (!this.version$set) {
            version$value = Note.$default$version();
         }

         return new Note(this.id, this.studentId, this.courseId, this.chapterId, this.videoId, this.timestampSeconds, this.text, version$value, this.createdAt, this.updatedAt, this.requestId, this.requestDigest);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "Note.NoteBuilder(id=" + var10000 + ", studentId=" + this.studentId + ", courseId=" + this.courseId + ", chapterId=" + this.chapterId + ", videoId=" + this.videoId + ", timestampSeconds=" + this.timestampSeconds + ", text=" + this.text + ", version$value=" + this.version$value + ", createdAt=" + String.valueOf(this.createdAt) + ", updatedAt=" + String.valueOf(this.updatedAt) + ", requestId=" + this.requestId + ", requestDigest=" + this.requestDigest + ")";
      }
   }
}
