package com.oceanmooc.backend.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Generated;

@Entity
@Table(
   name = "chapter",
   uniqueConstraints = {@UniqueConstraint(
   name = "uk_chapter_course_sort",
   columnNames = {"course_id", "sort_order"}
)}
)
public class Chapter {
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
      nullable = false,
      length = 120
   )
   private String title;
   @Column(
      name = "sort_order",
      nullable = false
   )
   private Integer sortOrder;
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
      if (this.createdAt == null) {
         this.createdAt = now;
      }

      this.updatedAt = now;
   }

   @PreUpdate
   void onUpdate() {
      this.updatedAt = Instant.now();
   }

   @Generated
   public static ChapterBuilder builder() {
      return new ChapterBuilder();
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
   public String getTitle() {
      return this.title;
   }

   @Generated
   public Integer getSortOrder() {
      return this.sortOrder;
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
   public void setTitle(final String title) {
      this.title = title;
   }

   @Generated
   public void setSortOrder(final Integer sortOrder) {
      this.sortOrder = sortOrder;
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
   public Chapter() {
   }

   @Generated
   public Chapter(final Long id, final Long courseId, final String title, final Integer sortOrder, final Instant createdAt, final Instant updatedAt) {
      this.id = id;
      this.courseId = courseId;
      this.title = title;
      this.sortOrder = sortOrder;
      this.createdAt = createdAt;
      this.updatedAt = updatedAt;
   }

   @Generated
   public static class ChapterBuilder {
      @Generated
      private Long id;
      @Generated
      private Long courseId;
      @Generated
      private String title;
      @Generated
      private Integer sortOrder;
      @Generated
      private Instant createdAt;
      @Generated
      private Instant updatedAt;

      @Generated
      ChapterBuilder() {
      }

      @Generated
      public ChapterBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public ChapterBuilder courseId(final Long courseId) {
         this.courseId = courseId;
         return this;
      }

      @Generated
      public ChapterBuilder title(final String title) {
         this.title = title;
         return this;
      }

      @Generated
      public ChapterBuilder sortOrder(final Integer sortOrder) {
         this.sortOrder = sortOrder;
         return this;
      }

      @Generated
      public ChapterBuilder createdAt(final Instant createdAt) {
         this.createdAt = createdAt;
         return this;
      }

      @Generated
      public ChapterBuilder updatedAt(final Instant updatedAt) {
         this.updatedAt = updatedAt;
         return this;
      }

      @Generated
      public Chapter build() {
         return new Chapter(this.id, this.courseId, this.title, this.sortOrder, this.createdAt, this.updatedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "Chapter.ChapterBuilder(id=" + var10000 + ", courseId=" + this.courseId + ", title=" + this.title + ", sortOrder=" + this.sortOrder + ", createdAt=" + String.valueOf(this.createdAt) + ", updatedAt=" + String.valueOf(this.updatedAt) + ")";
      }
   }
}
