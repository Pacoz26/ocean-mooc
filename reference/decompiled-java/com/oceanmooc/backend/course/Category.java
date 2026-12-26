package com.oceanmooc.backend.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
   name = "category"
)
public class Category {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false,
      length = 64
   )
   private String name;
   @Column(
      name = "parent_id"
   )
   private Long parentId;
   @Column(
      name = "sort_order",
      nullable = false
   )
   private Integer sortOrder;
   @Version
   @Column(
      nullable = false
   )
   private Long version;
   @Column(
      nullable = false
   )
   private boolean enabled;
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

      if (this.version == null) {
         this.version = 0L;
      }

      this.updatedAt = now;
   }

   @PreUpdate
   void onUpdate() {
      this.updatedAt = Instant.now();
   }

   @Generated
   private static Long $default$version() {
      return 0L;
   }

   @Generated
   public static CategoryBuilder builder() {
      return new CategoryBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public Long getParentId() {
      return this.parentId;
   }

   @Generated
   public Integer getSortOrder() {
      return this.sortOrder;
   }

   @Generated
   public Long getVersion() {
      return this.version;
   }

   @Generated
   public boolean isEnabled() {
      return this.enabled;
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
   public void setName(final String name) {
      this.name = name;
   }

   @Generated
   public void setParentId(final Long parentId) {
      this.parentId = parentId;
   }

   @Generated
   public void setSortOrder(final Integer sortOrder) {
      this.sortOrder = sortOrder;
   }

   @Generated
   public void setVersion(final Long version) {
      this.version = version;
   }

   @Generated
   public void setEnabled(final boolean enabled) {
      this.enabled = enabled;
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
   public Category() {
      this.version = $default$version();
   }

   @Generated
   public Category(final Long id, final String name, final Long parentId, final Integer sortOrder, final Long version, final boolean enabled, final Instant createdAt, final Instant updatedAt) {
      this.id = id;
      this.name = name;
      this.parentId = parentId;
      this.sortOrder = sortOrder;
      this.version = version;
      this.enabled = enabled;
      this.createdAt = createdAt;
      this.updatedAt = updatedAt;
   }

   @Generated
   public static class CategoryBuilder {
      @Generated
      private Long id;
      @Generated
      private String name;
      @Generated
      private Long parentId;
      @Generated
      private Integer sortOrder;
      @Generated
      private boolean version$set;
      @Generated
      private Long version$value;
      @Generated
      private boolean enabled;
      @Generated
      private Instant createdAt;
      @Generated
      private Instant updatedAt;

      @Generated
      CategoryBuilder() {
      }

      @Generated
      public CategoryBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public CategoryBuilder name(final String name) {
         this.name = name;
         return this;
      }

      @Generated
      public CategoryBuilder parentId(final Long parentId) {
         this.parentId = parentId;
         return this;
      }

      @Generated
      public CategoryBuilder sortOrder(final Integer sortOrder) {
         this.sortOrder = sortOrder;
         return this;
      }

      @Generated
      public CategoryBuilder version(final Long version) {
         this.version$value = version;
         this.version$set = true;
         return this;
      }

      @Generated
      public CategoryBuilder enabled(final boolean enabled) {
         this.enabled = enabled;
         return this;
      }

      @Generated
      public CategoryBuilder createdAt(final Instant createdAt) {
         this.createdAt = createdAt;
         return this;
      }

      @Generated
      public CategoryBuilder updatedAt(final Instant updatedAt) {
         this.updatedAt = updatedAt;
         return this;
      }

      @Generated
      public Category build() {
         Long version$value = this.version$value;
         if (!this.version$set) {
            version$value = Category.$default$version();
         }

         return new Category(this.id, this.name, this.parentId, this.sortOrder, version$value, this.enabled, this.createdAt, this.updatedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "Category.CategoryBuilder(id=" + var10000 + ", name=" + this.name + ", parentId=" + this.parentId + ", sortOrder=" + this.sortOrder + ", version$value=" + this.version$value + ", enabled=" + this.enabled + ", createdAt=" + String.valueOf(this.createdAt) + ", updatedAt=" + String.valueOf(this.updatedAt) + ")";
      }
   }
}
