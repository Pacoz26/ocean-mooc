package com.oceanmooc.backend.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Generated;

@Entity
@Table(
   name = "role"
)
public class RoleEntity {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Enumerated(EnumType.STRING)
   @Column(
      nullable = false,
      unique = true,
      length = 20
   )
   private Role name;

   @Generated
   public static RoleEntityBuilder builder() {
      return new RoleEntityBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Role getName() {
      return this.name;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setName(final Role name) {
      this.name = name;
   }

   @Generated
   public RoleEntity() {
   }

   @Generated
   public RoleEntity(final Long id, final Role name) {
      this.id = id;
      this.name = name;
   }

   @Generated
   public static class RoleEntityBuilder {
      @Generated
      private Long id;
      @Generated
      private Role name;

      @Generated
      RoleEntityBuilder() {
      }

      @Generated
      public RoleEntityBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public RoleEntityBuilder name(final Role name) {
         this.name = name;
         return this;
      }

      @Generated
      public RoleEntity build() {
         return new RoleEntity(this.id, this.name);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "RoleEntity.RoleEntityBuilder(id=" + var10000 + ", name=" + String.valueOf(this.name) + ")";
      }
   }
}
