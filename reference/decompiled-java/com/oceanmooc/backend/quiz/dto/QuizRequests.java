package com.oceanmooc.backend.quiz.dto;

import com.oceanmooc.backend.quiz.QuestionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class QuizRequests {
   private QuizRequests() {
   }

   public static record QuizSave(Instant openAt, Instant closeAt, List<QuestionInput> questions) {
   }

   public static record QuestionInput(QuestionType type, String stem, String explanation, BigDecimal score, List<OptionInput> options, List<String> correctOptionIds, Boolean correctBoolean) {
   }

   public static record OptionInput(String optionId, String text) {
   }

   public static record SubmissionCreate(String requestId, List<AnswerInput> answers) {
   }

   public static record AnswerInput(Long questionId, String selectedOptionId, Boolean booleanAnswer) {
   }
}
