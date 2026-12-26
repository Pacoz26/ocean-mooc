package com.oceanmooc.backend.user;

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
import java.time.Instant;
import lombok.Generated;

@Entity
@Table(
   name = "users"
)
public class User {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      nullable = false,
      unique = true,
      length = 64
   )
   private String username;
   @Column(
      nullable = false,
      unique = true,
      length = 128
   )
   private String email;
   @Column(
      name = "display_name",
      nullable = false,
      length = 64
   )
   private String displayName;
   @Column(
      name = "password_hash",
      nullable = false
   )
   private String passwordHash;
   @Enumerated(EnumType.STRING)
   @Column(
      nullable = false,
      length = 20
   )
   private Role role;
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
      if (this.displayName == null || this.displayName.isBlank()) {
         this.displayName = this.username;
      }

      this.createdAt = Instant.now();
      this.updatedAt = this.createdAt;
   }

   @PreUpdate
   void onUpdate() {
      this.updatedAt = Instant.now();
   }

   @Generated
   public static UserBuilder builder() {
      return new UserBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public String getUsername() {
      return this.username;
   }

   @Generated
   public String getEmail() {
      return this.email;
   }

   @Generated
   public String getDisplayName() {
      return this.displayName;
   }

   @Generated
   public String getPasswordHash() {
      return this.passwordHash;
   }

   @Generated
   public Role getRole() {
      return this.role;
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
   public void setUsername(final String username) {
      this.username = username;
   }

   @Generated
   public void setEmail(final String email) {
      this.email = email;
   }

   @Generated
   public void setDisplayName(final String displayName) {
      this.displayName = displayName;
   }

   @Generated
   public void setPasswordHash(final String passwordHash) {
      this.passwordHash = passwordHash;
   }

   @Generated
   public void setRole(final Role role) {
      this.role = role;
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
   public User() {
   }

   @Generated
   public User(final Long id, final String username, final String email, final String displayName, final String passwordHash, final Role role, final boolean enabled, final Instant createdAt, final Instant updatedAt) {
      this.id = id;
      this.username = username;
      this.email = email;
      this.displayName = displayName;
      this.passwordHash = passwordHash;
      this.role = role;
      this.enabled = enabled;
      this.createdAt = createdAt;
      this.updatedAt = updatedAt;
   }

   @Generated
   public static class UserBuilder {
      @Generated
      private Long id;
      @Generated
      private String username;
      @Generated
      private String email;
      @Generated
      private String displayName;
      @Generated
      private String passwordHash;
      @Generated
      private Role role;
      @Generated
      private boolean enabled;
      @Generated
      private Instant createdAt;
      @Generated
      private Instant updatedAt;

      @Generated
      UserBuilder() {
      }

      @Generated
      public UserBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public UserBuilder username(final String username) {
         this.username = username;
         return this;
      }

      @Generated
      public UserBuilder email(final String email) {
         this.email = email;
         return this;
      }

      @Generated
      public UserBuilder displayName(final String displayName) {
         this.displayName = displayName;
         return this;
      }

      @Generated
      public UserBuilder passwordHash(final String passwordHash) {
         this.passwordHash = passwordHash;
         return this;
      }

      @Generated
      public UserBuilder role(final Role role) {
         this.role = role;
         return this;
      }

      @Generated
      public UserBuilder enabled(final boolean enabled) {
         this.enabled = enabled;
         return this;
      }

      @Generated
      public UserBuilder createdAt(final Instant createdAt) {
         this.createdAt = createdAt;
         return this;
      }

      @Generated
      public UserBuilder updatedAt(final Instant updatedAt) {
         this.updatedAt = updatedAt;
         return this;
      }

      @Generated
      public User build() {
         return new User(this.id, this.username, this.email, this.displayName, this.passwordHash, this.role, this.enabled, this.createdAt, this.updatedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "User.UserBuilder(id=" + var10000 + ", username=" + this.username + ", email=" + this.email + ", displayName=" + this.displayName + ", passwordHash=" + this.passwordHash + ", role=" + String.valueOf(this.role) + ", enabled=" + this.enabled + ", createdAt=" + String.valueOf(this.createdAt) + ", updatedAt=" + String.valueOf(this.updatedAt) + ")";
      }
   }
}
