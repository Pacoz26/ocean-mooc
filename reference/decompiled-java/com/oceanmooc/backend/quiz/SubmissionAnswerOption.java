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
   name = "submission_answer_option",
   uniqueConstraints = {@UniqueConstraint(
   name = "uk_submission_answer_option",
   columnNames = {"submission_answer_id", "option_id"}
)},
   indexes = {@Index(
   name = "idx_submission_answer_option_answer",
   columnList = "submission_answer_id, sort_order"
)}
)
public class SubmissionAnswerOption {
   @Id
   @GeneratedValue(
      strategy = GenerationType.IDENTITY
   )
   private Long id;
   @Column(
      name = "submission_answer_id",
      nullable = false
   )
   private Long submissionAnswerId;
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
   public static SubmissionAnswerOptionBuilder builder() {
      return new SubmissionAnswerOptionBuilder();
   }

   @Generated
   public Long getId() {
      return this.id;
   }

   @Generated
   public Long getSubmissionAnswerId() {
      return this.submissionAnswerId;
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
   public void setSubmissionAnswerId(final Long submissionAnswerId) {
      this.submissionAnswerId = submissionAnswerId;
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
   public SubmissionAnswerOption() {
   }

   @Generated
   public SubmissionAnswerOption(final Long id, final Long submissionAnswerId, final String optionId, final String text, final boolean correct, final int sortOrder) {
      this.id = id;
      this.submissionAnswerId = submissionAnswerId;
      this.optionId = optionId;
      this.text = text;
      this.correct = correct;
      this.sortOrder = sortOrder;
   }

   @Generated
   public static class SubmissionAnswerOptionBuilder {
      @Generated
      private Long id;
      @Generated
      private Long submissionAnswerId;
      @Generated
      private String optionId;
      @Generated
      private String text;
      @Generated
      private boolean correct;
      @Generated
      private int sortOrder;

      @Generated
      SubmissionAnswerOptionBuilder() {
      }

      @Generated
      public SubmissionAnswerOptionBuilder id(final Long id) {
         this.id = id;
         return this;
      }

      @Generated
      public SubmissionAnswerOptionBuilder submissionAnswerId(final Long submissionAnswerId) {
         this.submissionAnswerId = submissionAnswerId;
         return this;
      }

      @Generated
      public SubmissionAnswerOptionBuilder optionId(final String optionId) {
         this.optionId = optionId;
         return this;
      }

      @Generated
      public SubmissionAnswerOptionBuilder text(final String text) {
         this.text = text;
         return this;
      }

      @Generated
      public SubmissionAnswerOptionBuilder correct(final boolean correct) {
         this.correct = correct;
         return this;
      }

      @Generated
      public SubmissionAnswerOptionBuilder sortOrder(final int sortOrder) {
         this.sortOrder = sortOrder;
         return this;
      }

      @Generated
      public SubmissionAnswerOption build() {
         return new SubmissionAnswerOption(this.id, this.submissionAnswerId, this.optionId, this.text, this.correct, this.sortOrder);
      }

      @Generated
      public String toString() {
         return "SubmissionAnswerOption.SubmissionAnswerOptionBuilder(id=" + this.id + ", submissionAnswerId=" + this.submissionAnswerId + ", optionId=" + this.optionId + ", text=" + this.text + ", correct=" + this.correct + ", sortOrder=" + this.sortOrder + ")";
      }
   }
}
