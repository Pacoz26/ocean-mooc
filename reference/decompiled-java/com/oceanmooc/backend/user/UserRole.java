package com.oceanmooc.backend.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Generated;

@Entity
@Table(
   name = "user_role",
   uniqueConstraints = {@UniqueConstraint(
   name = "uk_user_role_user_role",
   columnNames = {"user_id", "role_id"}
)}
)
public class UserRole {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "user_id",
      nullable = false
   )
   private Long userId;
   @Column(
      name = "role_id",
      nullable = false
   )
   private Long roleId;
   @Column(
      name = "granted_by"
   )
   private Long grantedBy;
   @Column(
      name = "granted_at",
      nullable = false
   )
   private Instant grantedAt;

   @PrePersist
   void onCreate() {
      if (this.grantedAt == null) {
         this.grantedAt = Instant.now();
      }

   }

   @Generated
   public static UserRoleBuilder builder() {
      return new UserRoleBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getUserId() {
      return this.userId;
   }

   @Generated
   public Long getRoleId() {
      return this.roleId;
   }

   @Generated
   public Long getGrantedBy() {
      return this.grantedBy;
   }

   @Generated
   public Instant getGrantedAt() {
      return this.grantedAt;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setUserId(final Long userId) {
      this.userId = userId;
   }

   @Generated
   public void setRoleId(final Long roleId) {
      this.roleId = roleId;
   }

   @Generated
   public void setGrantedBy(final Long grantedBy) {
      this.grantedBy = grantedBy;
   }

   @Generated
   public void setGrantedAt(final Instant grantedAt) {
      this.grantedAt = grantedAt;
   }

   @Generated
   public UserRole() {
   }

   @Generated
   public UserRole(final Long id, final Long userId, final Long roleId, final Long grantedBy, final Instant grantedAt) {
      this.id = id;
      this.userId = userId;
      this.roleId = roleId;
      this.grantedBy = grantedBy;
      this.grantedAt = grantedAt;
   }

   @Generated
   public static class UserRoleBuilder {
      @Generated
      private Long id;
      @Generated
      private Long userId;
      @Generated
      private Long roleId;
      @Generated
      private Long grantedBy;
      @Generated
      private Instant grantedAt;

      @Generated
      UserRoleBuilder() {
      }

      @Generated
      public UserRoleBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public UserRoleBuilder userId(final Long userId) {
         this.userId = userId;
         return this;
      }

      @Generated
      public UserRoleBuilder roleId(final Long roleId) {
         this.roleId = roleId;
         return this;
      }

      @Generated
      public UserRoleBuilder grantedBy(final Long grantedBy) {
         this.grantedBy = grantedBy;
         return this;
      }

      @Generated
      public UserRoleBuilder grantedAt(final Instant grantedAt) {
         this.grantedAt = grantedAt;
         return this;
      }

      @Generated
      public UserRole build() {
         return new UserRole(this.id, this.userId, this.roleId, this.grantedBy, this.grantedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "UserRole.UserRoleBuilder(id=" + var10000 + ", userId=" + this.userId + ", roleId=" + this.roleId + ", grantedBy=" + this.grantedBy + ", grantedAt=" + String.valueOf(this.grantedAt) + ")";
      }
   }
}
