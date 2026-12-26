package com.oceanmooc.backend.quiz.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.oceanmooc.backend.quiz.QuestionType;

public final class QuizResponses {

    private QuizResponses() {
    }

    public record OptionView(
            String optionId,
            String text
    ) {
    }

    public record TeacherQuestionView(
            Long questionId,
            QuestionType type,
            String stem,
            String explanation,
            BigDecimal score,
            List<OptionView> options,
            List<String> correctOptionIds,
            Boolean correctBoolean
    ) {
    }

    public record TeacherQuizView(
            Long quizId,
            Long courseId,
            Long chapterId,
            Instant openAt,
            Instant closeAt,
            List<TeacherQuestionView> questions
    ) {
    }

    public record StudentQuestionView(
            Long questionId,
            QuestionType type,
            String stem,
            BigDecimal score,
            List<OptionView> options
    ) {
    }

    public record StudentQuizView(
            Long quizId,
            Long courseId,
            Long chapterId,
            String chapterTitle,
            String courseName,
            Instant openAt,
            Instant closeAt,
            Instant serverTime,
            List<StudentQuestionView> questions
    ) {
    }

    public record OptionSnapshot(
            String optionId,
            String text,
            boolean correct
    ) {
    }

    public record AnswerResult(
            Long questionId,
            QuestionType type,
            String stem,
            String explanation,
            BigDecimal score,
            BigDecimal earnedScore,
            boolean correct,
            String selectedOptionId,
            Boolean booleanAnswer,
            String correctOptionId,
            Boolean correctBoolean,
            List<OptionSnapshot> options
    ) {
    }

    public record SubmissionResult(
            Long submissionId,
            Long quizId,
            Long courseId,
            Long chapterId,
            String chapterTitle,
            Long studentId,
            String studentUsername,
            String studentName,
            String requestId,
            int attemptNumber,
            Instant submittedAt,
            BigDecimal score,
            BigDecimal maxScore,
            List<AnswerResult> answers
    ) {
    }

    public record SubmissionSummary(
            Long submissionId,
            Long quizId,
            Long courseId,
            Long chapterId,
            String chapterTitle,
            Long studentId,
            String studentUsername,
            String studentName,
            String requestId,
            int attemptNumber,
            Instant submittedAt,
            BigDecimal score,
            BigDecimal maxScore
    ) {
    }
}
