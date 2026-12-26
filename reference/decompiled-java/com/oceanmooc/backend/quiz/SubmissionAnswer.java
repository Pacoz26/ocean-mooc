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
import java.math.BigDecimal;
import lombok.Generated;

@Entity
@Table(
   name = "submission_answer",
   indexes = {@Index(
   name = "idx_submission_answer_submission",
   columnList = "submission_id, sort_order"
)}
)
public class SubmissionAnswer {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "submission_id",
      nullable = false
   )
   private Long submissionId;
   @Column(
      name = "question_id",
      nullable = false
   )
   private Long questionId;
   @Enumerated(EnumType.STRING)
   @Column(
      name = "question_type",
      nullable = false,
      length = 20
   )
   private QuestionType questionType;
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
      name = "max_score",
      nullable = false,
      precision = 6,
      scale = 2
   )
   private BigDecimal maxScore;
   @Column(
      name = "sort_order",
      nullable = false
   )
   private int sortOrder;
   @Column(
      name = "correct_option_id",
      length = 64
   )
   private String correctOptionId;
   @Column(
      name = "correct_boolean"
   )
   private Boolean correctBoolean;
   @Column(
      name = "selected_option_id",
      length = 64
   )
   private String selectedOptionId;
   @Column(
      name = "boolean_answer"
   )
   private Boolean booleanAnswer;
   @Column(
      name = "is_correct",
      nullable = false
   )
   private boolean correct;
   @Column(
      name = "earned_score",
      nullable = false,
      precision = 6,
      scale = 2
   )
   private BigDecimal earnedScore;

   @Generated
   public static SubmissionAnswerBuilder builder() {
      return new SubmissionAnswerBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getSubmissionId() {
      return this.submissionId;
   }

   @Generated
   public Long getQuestionId() {
      return this.questionId;
   }

   @Generated
   public QuestionType getQuestionType() {
      return this.questionType;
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
   public BigDecimal getMaxScore() {
      return this.maxScore;
   }

   @Generated
   public int getSortOrder() {
      return this.sortOrder;
   }

   @Generated
   public String getCorrectOptionId() {
      return this.correctOptionId;
   }

   @Generated
   public Boolean getCorrectBoolean() {
      return this.correctBoolean;
   }

   @Generated
   public String getSelectedOptionId() {
      return this.selectedOptionId;
   }

   @Generated
   public Boolean getBooleanAnswer() {
      return this.booleanAnswer;
   }

   @Generated
   public boolean isCorrect() {
      return this.correct;
   }

   @Generated
   public BigDecimal getEarnedScore() {
      return this.earnedScore;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setSubmissionId(final Long submissionId) {
      this.submissionId = submissionId;
   }

   @Generated
   public void setQuestionId(final Long questionId) {
      this.questionId = questionId;
   }

   @Generated
   public void setQuestionType(final QuestionType questionType) {
      this.questionType = questionType;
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
   public void setMaxScore(final BigDecimal maxScore) {
      this.maxScore = maxScore;
   }

   @Generated
   public void setSortOrder(final int sortOrder) {
      this.sortOrder = sortOrder;
   }

   @Generated
   public void setCorrectOptionId(final String correctOptionId) {
      this.correctOptionId = correctOptionId;
   }

   @Generated
   public void setCorrectBoolean(final Boolean correctBoolean) {
      this.correctBoolean = correctBoolean;
   }

   @Generated
   public void setSelectedOptionId(final String selectedOptionId) {
      this.selectedOptionId = selectedOptionId;
   }

   @Generated
   public void setBooleanAnswer(final Boolean booleanAnswer) {
      this.booleanAnswer = booleanAnswer;
   }

   @Generated
   public void setCorrect(final boolean correct) {
      this.correct = correct;
   }

   @Generated
   public void setEarnedScore(final BigDecimal earnedScore) {
      this.earnedScore = earnedScore;
   }

   @Generated
   public SubmissionAnswer() {
   }

   @Generated
   public SubmissionAnswer(final Long id, final Long submissionId, final Long questionId, final QuestionType questionType, final String stem, final String explanation, final BigDecimal maxScore, final int sortOrder, final String correctOptionId, final Boolean correctBoolean, final String selectedOptionId, final Boolean booleanAnswer, final boolean correct, final BigDecimal earnedScore) {
      this.id = id;
      this.submissionId = submissionId;
      this.questionId = questionId;
      this.questionType = questionType;
      this.stem = stem;
      this.explanation = explanation;
      this.maxScore = maxScore;
      this.sortOrder = sortOrder;
      this.correctOptionId = correctOptionId;
      this.correctBoolean = correctBoolean;
      this.selectedOptionId = selectedOptionId;
      this.booleanAnswer = booleanAnswer;
      this.correct = correct;
      this.earnedScore = earnedScore;
   }

   @Generated
   public static class SubmissionAnswerBuilder {
      @Generated
      private Long id;
      @Generated
      private Long submissionId;
      @Generated
      private Long questionId;
      @Generated
      private QuestionType questionType;
      @Generated
      private String stem;
      @Generated
      private String explanation;
      @Generated
      private BigDecimal maxScore;
      @Generated
      private int sortOrder;
      @Generated
      private String correctOptionId;
      @Generated
      private Boolean correctBoolean;
      @Generated
      private String selectedOptionId;
      @Generated
      private Boolean booleanAnswer;
      @Generated
      private boolean correct;
      @Generated
      private BigDecimal earnedScore;

      @Generated
      SubmissionAnswerBuilder() {
      }

      @Generated
      public SubmissionAnswerBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder submissionId(final Long submissionId) {
         this.submissionId = submissionId;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder questionId(final Long questionId) {
         this.questionId = questionId;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder questionType(final QuestionType questionType) {
         this.questionType = questionType;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder stem(final String stem) {
         this.stem = stem;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder explanation(final String explanation) {
         this.explanation = explanation;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder maxScore(final BigDecimal maxScore) {
         this.maxScore = maxScore;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder sortOrder(final int sortOrder) {
         this.sortOrder = sortOrder;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder correctOptionId(final String correctOptionId) {
         this.correctOptionId = correctOptionId;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder correctBoolean(final Boolean correctBoolean) {
         this.correctBoolean = correctBoolean;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder selectedOptionId(final String selectedOptionId) {
         this.selectedOptionId = selectedOptionId;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder booleanAnswer(final Boolean booleanAnswer) {
         this.booleanAnswer = booleanAnswer;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder correct(final boolean correct) {
         this.correct = correct;
         return this;
      }

      @Generated
      public SubmissionAnswerBuilder earnedScore(final BigDecimal earnedScore) {
         this.earnedScore = earnedScore;
         return this;
      }

      @Generated
      public SubmissionAnswer build() {
         return new SubmissionAnswer(this.id, this.submissionId, this.questionId, this.questionType, this.stem, this.explanation, this.maxScore, this.sortOrder, this.correctOptionId, this.correctBoolean, this.selectedOptionId, this.booleanAnswer, this.correct, this.earnedScore);
      }

      @Generated
      public String toString() {
         Long var10000 = this.id;
         return "SubmissionAnswer.SubmissionAnswerBuilder(id=" + var10000 + ", submissionId=" + this.submissionId + ", questionId=" + this.questionId + ", questionType=" + String.valueOf(this.questionType) + ", stem=" + this.stem + ", explanation=" + this.explanation + ", maxScore=" + String.valueOf(this.maxScore) + ", sortOrder=" + this.sortOrder + ", correctOptionId=" + this.correctOptionId + ", correctBoolean=" + this.correctBoolean + ", selectedOptionId=" + this.selectedOptionId + ", booleanAnswer=" + this.booleanAnswer + ", correct=" + this.correct + ", earnedScore=" + String.valueOf(this.earnedScore) + ")";
      }
   }
}
