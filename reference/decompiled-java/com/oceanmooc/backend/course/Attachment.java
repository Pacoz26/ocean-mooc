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
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Generated;

@Entity
@Table(
   name = "attachment",
   uniqueConstraints = {@UniqueConstraint(
   name = "uk_attachment_chapter_sort",
   columnNames = {"chapter_id", "sort_order"}
)}
)
public class Attachment {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "chapter_id",
      nullable = false
   )
   private Long chapterId;
   @Column(
      nullable = false,
      length = 120
   )
   private String name;
   @Column(
      nullable = false,
      length = 512
   )
   private String url;
   @Enumerated(EnumType.STRING)
   @Column(
      name = "resource_status",
      nullable = false,
      length = 20
   )
   private ResourceStatus resourceStatus;
   @Column(
      name = "resource_checked_at"
   )
   private Instant resourceCheckedAt;
   @Column(
      name = "resource_checked_by"
   )
   private Long resourceCheckedBy;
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
      if (this.resourceStatus == null) {
         this.resourceStatus = ResourceStatus.PENDING_CHECK;
      }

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
   public static AttachmentBuilder builder() {
      return new AttachmentBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getChapterId() {
      return this.chapterId;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public String getUrl() {
      return this.url;
   }

   @Generated
   public ResourceStatus getResourceStatus() {
      return this.resourceStatus;
   }

   @Generated
   public Instant getResourceCheckedAt() {
      return this.resourceCheckedAt;
   }

   @Generated
   public Long getResourceCheckedBy() {
      return this.resourceCheckedBy;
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
   public void setChapterId(final Long chapterId) {
      this.chapterId = chapterId;
   }

   @Generated
   public void setName(final String name) {
      this.name = name;
   }

   @Generated
   public void setUrl(final String url) {
      this.url = url;
   }

   @Generated
   public void setResourceStatus(final ResourceStatus resourceStatus) {
      this.resourceStatus = resourceStatus;
   }

   @Generated
   public void setResourceCheckedAt(final Instant resourceCheckedAt) {
      this.resourceCheckedAt = resourceCheckedAt;
   }

   @Generated
   public void setResourceCheckedBy(final Long resourceCheckedBy) {
      this.resourceCheckedBy = resourceCheckedBy;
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
   public Attachment() {
   }

   @Generated
   public Attachment(final Long id, final Long chapterId, final String name, final String url, final ResourceStatus resourceStatus, final Instant resourceCheckedAt, final Long resourceCheckedBy, final Integer sortOrder, final Instant createdAt, final Instant updatedAt) {
      this.id = id;
      this.chapterId = chapterId;
      this.name = name;
      this.url = url;
      this.resourceStatus = resourceStatus;
      this.resourceCheckedAt = resourceCheckedAt;
      this.resourceCheckedBy = resourceCheckedBy;
      this.sortOrder = sortOrder;
      this.createdAt = createdAt;
      this.updatedAt = updatedAt;
   }

   @Generated
   public static class AttachmentBuilder {
      @Generated
      private Long id;
      @Generated
      private Long chapterId;
      @Generated
      private String name;
      @Generated
      private String url;
      @Generated
      private ResourceStatus resourceStatus;
      @Generated
      private Instant resourceCheckedAt;
      @Generated
      private Long resourceCheckedBy;
      @Generated
      private Integer sortOrder;
      @Generated
      private Instant createdAt;
      @Generated
      private Instant updatedAt;

      @Generated
      AttachmentBuilder() {
      }

      @Generated
      public AttachmentBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public AttachmentBuilder chapterId(final Long chapterId) {
         this.chapterId = chapterId;
         return this;
      }

      @Generated
      public AttachmentBuilder name(final String name) {
         this.name = name;
         return this;
      }

      @Generated
      public AttachmentBuilder url(final String url) {
         this.url = url;
         return this;
      }

      @Generated
      public AttachmentBuilder resourceStatus(final ResourceStatus resourceStatus) {
         this.resourceStatus = resourceStatus;
         return this;
      }

      @Generated
      public AttachmentBuilder resourceCheckedAt(final Instant resourceCheckedAt) {
         this.resourceCheckedAt = resourceCheckedAt;
         return this;
      }

      @Generated
      public AttachmentBuilder resourceCheckedBy(final Long resourceCheckedBy) {
         this.resourceCheckedBy = resourceCheckedBy;
         return this;
      }

      @Generated
      public AttachmentBuilder sortOrder(final Integer sortOrder) {
         this.sortOrder = sortOrder;
         return this;
      }

      @Generated
      public AttachmentBuilder createdAt(final Instant createdAt) {
         this.createdAt = createdAt;
         return this;
      }

      @Generated
      public AttachmentBuilder updatedAt(final Instant updatedAt) {
         this.updatedAt = updatedAt;
         return this;
      }

      @Generated
      public Attachment build() {
         return new Attachment(this.id, this.chapterId, this.name, this.url, this.resourceStatus, this.resourceCheckedAt, this.resourceCheckedBy, this.sortOrder, this.createdAt, this.updatedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "Attachment.AttachmentBuilder(id=" + var10000 + ", chapterId=" + this.chapterId + ", name=" + this.name + ", url=" + this.url + ", resourceStatus=" + String.valueOf(this.resourceStatus) + ", resourceCheckedAt=" + String.valueOf(this.resourceCheckedAt) + ", resourceCheckedBy=" + this.resourceCheckedBy + ", sortOrder=" + this.sortOrder + ", createdAt=" + String.valueOf(this.createdAt) + ", updatedAt=" + String.valueOf(this.updatedAt) + ")";
      }
   }
}
