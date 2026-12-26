package com.oceanmooc.backend.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Generated;

@Entity
@Table(
   name = "audit_log"
)
public class AuditLog {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "operator_id",
      nullable = false
   )
   private Long operatorId;
   @Enumerated(EnumType.STRING)
   @Column(
      nullable = false,
      length = 20
   )
   private AuditAction action;
   @Column(
      name = "target_type",
      nullable = false,
      length = 30
   )
   private String targetType;
   @Column(
      name = "target_id",
      nullable = false
   )
   private Long targetId;
   @Column(
      name = "before_status",
      length = 20
   )
   private String beforeStatus;
   @Column(
      name = "after_status",
      length = 20
   )
   private String afterStatus;
   @Enumerated(EnumType.STRING)
   @Column(
      nullable = false,
      length = 20
   )
   private AuditResult result;
   @Column(
      name = "created_at",
      nullable = false,
      updatable = false
   )
   private Instant createdAt;
   @Column(
      length = 500
   )
   private String reason;

   @PrePersist
   void onCreate() {
      if (this.createdAt == null) {
         this.createdAt = Instant.now();
      }

      if (this.result == null) {
         this.result = AuditResult.SUCCESS;
      }

   }

   @Generated
   public static AuditLogBuilder builder() {
      return new AuditLogBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getOperatorId() {
      return this.operatorId;
   }

   @Generated
   public AuditAction getAction() {
      return this.action;
   }

   @Generated
   public String getTargetType() {
      return this.targetType;
   }

   @Generated
   public Long getTargetId() {
      return this.targetId;
   }

   @Generated
   public String getBeforeStatus() {
      return this.beforeStatus;
   }

   @Generated
   public String getAfterStatus() {
      return this.afterStatus;
   }

   @Generated
   public AuditResult getResult() {
      return this.result;
   }

   @Generated
   public Instant getCreatedAt() {
      return this.createdAt;
   }

   @Generated
   public String getReason() {
      return this.reason;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setOperatorId(final Long operatorId) {
      this.operatorId = operatorId;
   }

   @Generated
   public void setAction(final AuditAction action) {
      this.action = action;
   }

   @Generated
   public void setTargetType(final String targetType) {
      this.targetType = targetType;
   }

   @Generated
   public void setTargetId(final Long targetId) {
      this.targetId = targetId;
   }

   @Generated
   public void setBeforeStatus(final String beforeStatus) {
      this.beforeStatus = beforeStatus;
   }

   @Generated
   public void setAfterStatus(final String afterStatus) {
      this.afterStatus = afterStatus;
   }

   @Generated
   public void setResult(final AuditResult result) {
      this.result = result;
   }

   @Generated
   public void setCreatedAt(final Instant createdAt) {
      this.createdAt = createdAt;
   }

   @Generated
   public void setReason(final String reason) {
      this.reason = reason;
   }

   @Generated
   public AuditLog() {
   }

   @Generated
   public AuditLog(final Long id, final Long operatorId, final AuditAction action, final String targetType, final Long targetId, final String beforeStatus, final String afterStatus, final AuditResult result, final Instant createdAt, final String reason) {
      this.id = id;
      this.operatorId = operatorId;
      this.action = action;
      this.targetType = targetType;
      this.targetId = targetId;
      this.beforeStatus = beforeStatus;
      this.afterStatus = afterStatus;
      this.result = result;
      this.createdAt = createdAt;
      this.reason = reason;
   }

   @Generated
   public static class AuditLogBuilder {
      @Generated
      private Long id;
      @Generated
      private Long operatorId;
      @Generated
      private AuditAction action;
      @Generated
      private String targetType;
      @Generated
      private Long targetId;
      @Generated
      private String beforeStatus;
      @Generated
      private String afterStatus;
      @Generated
      private AuditResult result;
      @Generated
      private Instant createdAt;
      @Generated
      private String reason;

      @Generated
      AuditLogBuilder() {
      }

      @Generated
      public AuditLogBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public AuditLogBuilder operatorId(final Long operatorId) {
         this.operatorId = operatorId;
         return this;
      }

      @Generated
      public AuditLogBuilder action(final AuditAction action) {
         this.action = action;
         return this;
      }

      @Generated
      public AuditLogBuilder targetType(final String targetType) {
         this.targetType = targetType;
         return this;
      }

      @Generated
      public AuditLogBuilder targetId(final Long targetId) {
         this.targetId = targetId;
         return this;
      }

      @Generated
      public AuditLogBuilder beforeStatus(final String beforeStatus) {
         this.beforeStatus = beforeStatus;
         return this;
      }

      @Generated
      public AuditLogBuilder afterStatus(final String afterStatus) {
         this.afterStatus = afterStatus;
         return this;
      }

      @Generated
      public AuditLogBuilder result(final AuditResult result) {
         this.result = result;
         return this;
      }

      @Generated
      public AuditLogBuilder createdAt(final Instant createdAt) {
         this.createdAt = createdAt;
         return this;
      }

      @Generated
      public AuditLogBuilder reason(final String reason) {
         this.reason = reason;
         return this;
      }

      @Generated
      public AuditLog build() {
         return new AuditLog(this.id, this.operatorId, this.action, this.targetType, this.targetId, this.beforeStatus, this.afterStatus, this.result, this.createdAt, this.reason);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "AuditLog.AuditLogBuilder(id=" + var10000 + ", operatorId=" + this.operatorId + ", action=" + String.valueOf(this.action) + ", targetType=" + this.targetType + ", targetId=" + this.targetId + ", beforeStatus=" + this.beforeStatus + ", afterStatus=" + this.afterStatus + ", result=" + String.valueOf(this.result) + ", createdAt=" + String.valueOf(this.createdAt) + ", reason=" + this.reason + ")";
      }
   }
}
