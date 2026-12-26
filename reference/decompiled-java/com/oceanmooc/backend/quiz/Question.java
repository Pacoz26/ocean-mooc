package com.oceanmooc.backend.quiz;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Generated;

@Entity
@Table(
   name = "question",
   uniqueConstraints = {@UniqueConstraint(
   name = "uk_question_quiz_order",
   columnNames = {"quiz_id", "sort_order"}
)},
   indexes = {@Index(
   name = "idx_question_quiz",
   columnList = "quiz_id, sort_order"
)}
)
public class Question {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "quiz_id",
      nullable = false
   )
   private Long quizId;
   @Enumerated(EnumType.STRING)
   @Column(
      nullable = false,
      length = 20
   )
   private QuestionType type;
   @Column(
      nullable = false,
      length = 2000
   )
   private String stem;
   @Column(
      length = 4000
   )
   private String explanation;
   @Column(
      nullable = false,
      precision = 6,
      scale = 2
   )
   private BigDecimal score;
   @Column(
      name = "correct_boolean"
   )
   private Boolean correctBoolean;
   @Column(
      name = "sort_order",
      nullable = false
   )
   private int sortOrder;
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

   @Generated
   public static QuestionBuilder builder() {
      return new QuestionBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getQuizId() {
      return this.quizId;
   }

   @Generated
   public QuestionType getType() {
      return this.type;
   }

   @Generated
   public String getStem() {
      return this.stem;
   }

   @Generated
   public String getExplanation() {
      return this.explanation;
   }

   @Generated
   public BigDecimal getScore() {
      return this.score;
   }

   @Generated
   public Boolean getCorrectBoolean() {
      return this.correctBoolean;
   }

   @Generated
   public int getSortOrder() {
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
   public void setQuizId(final Long quizId) {
      this.quizId = quizId;
   }

   @Generated
   public void setType(final QuestionType type) {
      this.type = type;
   }

   @Generated
   public void setStem(final String stem) {
      this.stem = stem;
   }

   @Generated
   public void setExplanation(final String explanation) {
      this.explanation = explanation;
   }

   @Generated
   public void setScore(final BigDecimal score) {
      this.score = score;
   }

   @Generated
   public void setCorrectBoolean(final Boolean correctBoolean) {
      this.correctBoolean = correctBoolean;
   }

   @Generated
   public void setSortOrder(final int sortOrder) {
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
   public Question() {
   }

   @Generated
   public Question(final Long id, final Long quizId, final QuestionType type, final String stem, final String explanation, final BigDecimal score, final Boolean correctBoolean, final int sortOrder, final Instant createdAt, final Instant updatedAt) {
      this.id = id;
      this.quizId = quizId;
      this.type = type;
      this.stem = stem;
      this.explanation = explanation;
      this.score = score;
      this.correctBoolean = correctBoolean;
      this.sortOrder = sortOrder;
      this.createdAt = createdAt;
      this.updatedAt = updatedAt;
   }

   @Generated
   public static class QuestionBuilder {
      @Generated
      private Long id;
      @Generated
      private Long quizId;
      @Generated
      private QuestionType type;
      @Generated
      private String stem;
      @Generated
      private String explanation;
      @Generated
      private BigDecimal score;
      @Generated
      private Boolean correctBoolean;
      @Generated
      private int sortOrder;
      @Generated
      private Instant createdAt;
      @Generated
      private Instant updatedAt;

      @Generated
      QuestionBuilder() {
      }

      @Generated
      public QuestionBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public QuestionBuilder quizId(final Long quizId) {
         this.quizId = quizId;
         return this;
      }

      @Generated
      public QuestionBuilder type(final QuestionType type) {
         this.type = type;
         return this;
      }

      @Generated
      public QuestionBuilder stem(final String stem) {
         this.stem = stem;
         return this;
      }

      @Generated
      public QuestionBuilder explanation(final String explanation) {
         this.explanation = explanation;
         return this;
      }

      @Generated
      public QuestionBuilder score(final BigDecimal score) {
         this.score = score;
         return this;
      }

      @Generated
      public QuestionBuilder correctBoolean(final Boolean correctBoolean) {
         this.correctBoolean = correctBoolean;
         return this;
      }

      @Generated
      public QuestionBuilder sortOrder(final int sortOrder) {
         this.sortOrder = sortOrder;
         return this;
      }

      @Generated
      public QuestionBuilder createdAt(final Instant createdAt) {
         this.createdAt = createdAt;
         return this;
      }

      @Generated
      public QuestionBuilder updatedAt(final Instant updatedAt) {
         this.updatedAt = updatedAt;
         return this;
      }

      @Generated
      public Question build() {
         return new Question(this.id, this.quizId, this.type, this.stem, this.explanation, this.score, this.correctBoolean, this.sortOrder, this.createdAt, this.updatedAt);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "Question.QuestionBuilder(id=" + var10000 + ", quizId=" + this.quizId + ", type=" + String.valueOf(this.type) + ", stem=" + this.stem + ", explanation=" + this.explanation + ", score=" + String.valueOf(this.score) + ", correctBoolean=" + this.correctBoolean + ", sortOrder=" + this.sortOrder + ", createdAt=" + String.valueOf(this.createdAt) + ", updatedAt=" + String.valueOf(this.updatedAt) + ")";
      }
   }
}
