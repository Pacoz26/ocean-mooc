package com.oceanmooc.backend.quiz.dto;

import com.oceanmooc.backend.quiz.QuestionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class QuizResponses {
   private QuizResponses() {
   }

   public static record OptionView(String optionId, String text) {
   }

   public static record TeacherQuestionView(Long questionId, QuestionType type, String stem, String explanation, BigDecimal score, List<OptionView> options, List<String> correctOptionIds, Boolean correctBoolean) {
   }

   public static record TeacherQuizView(Long quizId, Long courseId, Long chapterId, Instant openAt, Instant closeAt, List<TeacherQuestionView> questions) {
   }

   public static record StudentQuestionView(Long questionId, QuestionType type, String stem, BigDecimal score, List<OptionView> options) {
   }

   public static record StudentQuizView(Long quizId, Long courseId, Long chapterId, String chapterTitle, String courseName, Instant openAt, Instant closeAt, Instant serverTime, List<StudentQuestionView> questions) {
   }

   public static record OptionSnapshot(String optionId, String text, boolean correct) {
   }

   public static record AnswerResult(Long questionId, QuestionType type, String stem, String explanation, BigDecimal score, BigDecimal earnedScore, boolean correct, String selectedOptionId, Boolean booleanAnswer, String correctOptionId, Boolean correctBoolean, List<OptionSnapshot> options) {
   }

   public static record SubmissionResult(Long submissionId, Long quizId, Long courseId, Long chapterId, String chapterTitle, Long studentId, String studentUsername, String studentName, String requestId, int attemptNumber, Instant submittedAt, BigDecimal score, BigDecimal maxScore, List<AnswerResult> answers) {
   }

   public static record SubmissionSummary(Long submissionId, Long quizId, Long courseId, Long chapterId, String chapterTitle, Long studentId, String studentUsername, String studentName, String requestId, int attemptNumber, Instant submittedAt, BigDecimal score, BigDecimal maxScore) {
   }
}
