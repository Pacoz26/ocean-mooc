package com.oceanmooc.backend.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.Generated;

@Entity
@Table(
   name = "course"
)
public class Course {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "owner_id",
      nullable = false
   )
   private Long ownerId;
   @Column(
      name = "category_id"
   )
   private Long categoryId;
   @Column(
      name = "course_name",
      nullable = false,
      length = 120
   )
   private String courseName;
   @Column(
      name = "cover_url",
      length = 512
   )
   private String coverUrl;
   @Column(
      length = 2000
   )
   private String description;
   @Enumerated(EnumType.STRING)
   @Column(
      nullable = false,
      length = 20
   )
   private CourseStatus status;
   @Version
   @Column(
      nullable = false
   )
   private Long version;
   @Column(
      name = "ever_published",
      nullable = false
   )
   private boolean everPublished;
   @Column(
      name = "first_published_at"
   )
   private Instant firstPublishedAt;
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
      Instant now = Instant.now();
      if (this.status == null) {
         this.status = CourseStatus.DRAFT;
      }

      if (this.version == null) {
         this.version = 0L;
      }

      if (this.createdAt == null) {
         this.createdAt = now;
      }

      this.updatedAt = now;
      this.markPublishedIfNeeded();
   }

   @PreUpdate
   void onUpdate() {
      this.updatedAt = Instant.now();
      this.markPublishedIfNeeded();
   }

   void markPublishedIfNeeded() {
      if (this.status == CourseStatus.PUBLISHED && !this.everPublished) {
         this.everPublished = true;
         if (this.firstPublishedAt == null) {
            this.firstPublishedAt = this.updatedAt;
         }
      }

   }

   public void touch() {
      this.updatedAt = Instant.now();
   }

   public boolean isStructureFrozen() {
      return this.everPublished || this.status == CourseStatus.PUBLISHED;
   }

   @Generated
   public static CourseBuilder builder() {
      return new CourseBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getOwnerId() {
      return this.ownerId;
   }

   @Generated
   public Long getCategoryId() {
      return this.categoryId;
   }

   @Generated
   public String getCourseName() {
      return this.courseName;
   }

   @Generated
   public String getCoverUrl() {
      return this.coverUrl;
   }

   @Generated
   public String getDescription() {
      return this.description;
   }

   @Generated
   public CourseStatus getStatus() {
      return this.status;
   }

   @Generated
   public Long getVersion() {
      return this.version;
   }

   @Generated
   public boolean isEverPublished() {
      return this.everPublished;
   }

   @Generated
   public Instant getFirstPublishedAt() {
      return this.firstPublishedAt;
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
   public void setOwnerId(final Long ownerId) {
      this.ownerId = ownerId;
   }

   @Generated
   public void setCategoryId(final Long categoryId) {
      this.categoryId = categoryId;
   }

   @Generated
   public void setCourseName(final String courseName) {
      this.courseName = courseName;
   }

   @Generated
   public void setCoverUrl(final String coverUrl) {
      this.coverUrl = coverUrl;
   }

   @Generated
   public void setDescription(final String description) {
      this.description = description;
   }

   @Generated
   public void setStatus(final CourseStatus status) {
      this.status = status;
   }

   @Generated
   public void setVersion(final Long version) {
      this.version = version;
   }

   @Generated
   public void setEverPublished(final boolean everPublished) {
      this.everPublished = everPublished;
   }

   @Generated
   public void setFirstPublishedAt(final Instant firstPublishedAt) {
      this.firstPublishedAt = firstPublishedAt;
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
   public Course() {
   }

   @Generated
   public Course(final Long id, final Long ownerId, final Long categoryId, final String courseName, final String coverUrl, final String description, final CourseStatus status, final Long version, final boolean everPublished, final Instant firstPublishedAt, final Instant createdAt, final Instant updatedAt) {
      this.id = id;
      this.ownerId = ownerId;
      this.categoryId = categoryId;
      this.courseName = courseName;
      this.coverUrl = coverUrl;
      this.description = description;
      this.status = status;
      this.version = version;
      this.everPublished = everPublished;
      this.firstPublishedAt = firstPublishedAt;
      this.createdAt = createdAt;
      this.updatedAt = updatedAt;
   }

   @Generated
   public static class CourseBuilder {
      @Generated
      private Long id;
      @Generated
      private Long ownerId;
      @Generated
      private Long categoryId;
      @Generated
      private String courseName;
      @Generated
      private String coverUrl;
      @Generated
      private String description;
      @Generated
      private CourseStatus status;
      @Generated
      private Long version;
      @Generated
      private boolean everPublished;
      @Generated
      private Instant firstPublishedAt;
      @Generated
      private Instant createdAt;
      @Generated
      private Instant updatedAt;

      @Generated
      CourseBuilder() {
      }

      @Generated
      public CourseBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public CourseBuilder ownerId(final Long ownerId) {
         this.ownerId = ownerId;
         return this;
      }

      @Generated
      public CourseBuilder categoryId(final Long categoryId) {
         this.categoryId = categoryId;
         return this;
      }

      @Generated
      public CourseBuilder courseName(final String courseName) {
         this.courseName = courseName;
         return this;
      }

      @Generated
      public CourseBuilder coverUrl(final String coverUrl) {
         this.coverUrl = coverUrl;
         return this;
      }

      @Generated
      public CourseBuilder description(final String description) {
         this.description = description;
         return this;
      }

      @Generated
      public CourseBuilder status(final CourseStatus status) {
         this.status = status;
         return this;
      }

      @Generated
      public CourseBuilder version(final Long version) {
         this.version = version;
         return this;
      }

      @Generated
      public CourseBuilder everPublished(final boolean everPublished) {
         this.everPublished = everPublished;
         return this;
      }

      @Generated
      public CourseBuilder firstPublishedAt(final Instant firstPublishedAt) {
         this.firstPublishedAt = firstPublishedAt;
         return this;
      }

      @Generated
      public CourseBuilder createdAt(final Instant createdAt) {
         this.createdAt = createdAt;
         return this;
      }

      @Generated
      public CourseBuilder updatedAt(final Instant updatedAt) {
         this.updatedAt = updatedAt;
         return this;
      }

      @Generated
      public Course build() {
         return new Course(this.id, this.ownerId, this.categoryId, this.courseName, this.coverUrl, this.description, this.status, this.version, this.everPublished, this.firstPublishedAt, this.createdAt, this.updatedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "Course.CourseBuilder(id=" + var10000 + ", ownerId=" + this.ownerId + ", categoryId=" + this.categoryId + ", courseName=" + this.courseName + ", coverUrl=" + this.coverUrl + ", description=" + this.description + ", status=" + String.valueOf(this.status) + ", version=" + this.version + ", everPublished=" + this.everPublished + ", firstPublishedAt=" + String.valueOf(this.firstPublishedAt) + ", createdAt=" + String.valueOf(this.createdAt) + ", updatedAt=" + String.valueOf(this.updatedAt) + ")";
      }
   }
}
