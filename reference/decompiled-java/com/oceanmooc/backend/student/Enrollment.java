package com.oceanmooc.backend.student;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.Generated;

@Entity
@Table(
   name = "enrollment",
   uniqueConstraints = {@UniqueConstraint(
   name = "uk_enrollment_student_course",
   columnNames = {"student_id", "course_id"}
)}
)
public class Enrollment {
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
      name = "joined_at",
      nullable = false,
      updatable = false
   )
   private Instant joinedAt;

   @PrePersist
   void onCreate() {
      if (this.joinedAt == null) {
         this.joinedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
      }

   }

   @Generated
   public static EnrollmentBuilder builder() {
      return new EnrollmentBuilder();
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
   public Instant getJoinedAt() {
      return this.joinedAt;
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
   public void setJoinedAt(final Instant joinedAt) {
      this.joinedAt = joinedAt;
   }

   @Generated
   public Enrollment() {
   }

   @Generated
   public Enrollment(final Long id, final Long studentId, final Long courseId, final Instant joinedAt) {
      this.id = id;
      this.studentId = studentId;
      this.courseId = courseId;
      this.joinedAt = joinedAt;
   }

   @Generated
   public static class EnrollmentBuilder {
      @Generated
      private Long id;
      @Generated
      private Long studentId;
      @Generated
      private Long courseId;
      @Generated
      private Instant joinedAt;

      @Generated
      EnrollmentBuilder() {
      }

      @Generated
      public EnrollmentBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public EnrollmentBuilder studentId(final Long studentId) {
         this.studentId = studentId;
         return this;
      }

      @Generated
      public EnrollmentBuilder courseId(final Long courseId) {
         this.courseId = courseId;
         return this;
      }

      @Generated
      public EnrollmentBuilder joinedAt(final Instant joinedAt) {
         this.joinedAt = joinedAt;
         return this;
      }

      @Generated
      public Enrollment build() {
         return new Enrollment(this.id, this.studentId, this.courseId, this.joinedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "Enrollment.EnrollmentBuilder(id=" + var10000 + ", studentId=" + this.studentId + ", courseId=" + this.courseId + ", joinedAt=" + String.valueOf(this.joinedAt) + ")";
      }
   }
}
