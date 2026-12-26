package com.oceanmooc.backend.quiz.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.oceanmooc.backend.quiz.QuestionType;

public final class QuizRequests {

    private QuizRequests() {
    }

    public record QuizSave(
            Instant openAt,
            Instant closeAt,
            List<QuestionInput> questions
    ) {
    }

    public record QuestionInput(
            QuestionType type,
            String stem,
            String explanation,
            BigDecimal score,
            List<OptionInput> options,
            List<String> correctOptionIds,
            Boolean correctBoolean
    ) {
    }

    public record OptionInput(
            String optionId,
            String text
    ) {
    }

    public record SubmissionCreate(
            String requestId,
            List<AnswerInput> answers
    ) {
    }

    public record AnswerInput(
            Long questionId,
            String selectedOptionId,
            Boolean booleanAnswer
    ) {
    }
}
