package com.oceanmooc.backend.quiz;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Generated;

@Entity
@Table(
   name = "question_option",
   uniqueConstraints = {@UniqueConstraint(
   name = "uk_question_option_id",
   columnNames = {"question_id", "option_id"}
)},
   indexes = {@Index(
   name = "idx_question_option_question",
   columnList = "question_id, sort_order"
)}
)
public class QuestionOption {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "question_id",
      nullable = false
   )
   private Long questionId;
   @Column(
      name = "option_id",
      nullable = false,
      length = 64
   )
   private String optionId;
   @Column(
      name = "option_text",
      nullable = false,
      length = 1000
   )
   private String text;
   @Column(
      nullable = false
   )
   private boolean correct;
   @Column(
      name = "sort_order",
      nullable = false
   )
   private int sortOrder;

   @Generated
   public static QuestionOptionBuilder builder() {
      return new QuestionOptionBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getQuestionId() {
      return this.questionId;
   }

   @Generated
   public String getOptionId() {
      return this.optionId;
   }

   @Generated
   public String getText() {
      return this.text;
   }

   @Generated
   public boolean isCorrect() {
      return this.correct;
   }

   @Generated
   public int getSortOrder() {
      return this.sortOrder;
   }

   @Generated
   public void setId(final Long id) {
      this.id = id;
   }

   @Generated
   public void setQuestionId(final Long questionId) {
      this.questionId = questionId;
   }

   @Generated
   public void setOptionId(final String optionId) {
      this.optionId = optionId;
   }

   @Generated
   public void setText(final String text) {
      this.text = text;
   }

   @Generated
   public void setCorrect(final boolean correct) {
      this.correct = correct;
   }

   @Generated
   public void setSortOrder(final int sortOrder) {
      this.sortOrder = sortOrder;
   }

   @Generated
   public QuestionOption() {
   }

   @Generated
   public QuestionOption(final Long id, final Long questionId, final String optionId, final String text, final boolean correct, final int sortOrder) {
      this.id = id;
      this.questionId = questionId;
      this.optionId = optionId;
      this.text = text;
      this.correct = correct;
      this.sortOrder = sortOrder;
   }

   @Generated
   public static class QuestionOptionBuilder {
      @Generated
      private Long id;
      @Generated
      private Long questionId;
      @Generated
      private String optionId;
      @Generated
      private String text;
      @Generated
      private boolean correct;
      @Generated
      private int sortOrder;

      @Generated
      QuestionOptionBuilder() {
      }

      @Generated
      public QuestionOptionBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public QuestionOptionBuilder questionId(final Long questionId) {
         this.questionId = questionId;
         return this;
      }

      @Generated
      public QuestionOptionBuilder optionId(final String optionId) {
         this.optionId = optionId;
         return this;
      }

      @Generated
      public QuestionOptionBuilder text(final String text) {
         this.text = text;
         return this;
      }

      @Generated
      public QuestionOptionBuilder correct(final boolean correct) {
         this.correct = correct;
         return this;
      }

      @Generated
      public QuestionOptionBuilder sortOrder(final int sortOrder) {
         this.sortOrder = sortOrder;
         return this;
      }

      @Generated
      public QuestionOption build() {
         return new QuestionOption(this.id, this.questionId, this.optionId, this.text, this.correct, this.sortOrder);
      }

      @Generated
      public String toString() {
         return "QuestionOption.QuestionOptionBuilder(id=" + this.id + ", questionId=" + this.questionId + ", optionId=" + this.optionId + ", text=" + this.text + ", correct=" + this.correct + ", sortOrder=" + this.sortOrder + ")";
      }
   }
}
