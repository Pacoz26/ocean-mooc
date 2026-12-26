package com.oceanmooc.backend.quiz;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "submission_answer",
        indexes = {
                @Index(name = "idx_submission_answer_submission", columnList = "submission_id, sort_order")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmissionAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "submission_id", nullable = false)
    private Long submissionId;

    @Column(name = "question_id", nullable = false)
    private Long questionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false, length = 20)
    private QuestionType questionType;

    @Column(nullable = false, length = 2000)
    private String stem;

    @Column(length = 4000)
    private String explanation;

    @Column(name = "max_score", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxScore;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "correct_option_id", length = 64)
    private String correctOptionId;

    @Column(name = "correct_boolean")
    private Boolean correctBoolean;

    @Column(name = "selected_option_id", length = 64)
    private String selectedOptionId;

    @Column(name = "boolean_answer")
    private Boolean booleanAnswer;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    @Column(name = "earned_score", nullable = false, precision = 6, scale = 2)
    private BigDecimal earnedScore;
}
