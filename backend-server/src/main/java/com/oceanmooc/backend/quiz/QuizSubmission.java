package com.oceanmooc.backend.quiz;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "quiz_submission",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_quiz_submission_student_request",
                        columnNames = {"student_id", "request_id"}
                )
        },
        indexes = {
                @Index(name = "idx_quiz_submission_quiz", columnList = "quiz_id, submitted_at, id"),
                @Index(name = "idx_quiz_submission_student", columnList = "student_id, submitted_at, id"),
                @Index(name = "idx_quiz_submission_course", columnList = "course_id, submitted_at, id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuizSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quiz_id", nullable = false)
    private Long quizId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "request_id", nullable = false, length = 128)
    private String requestId;

    @Column(name = "request_digest", nullable = false, length = 64)
    private String requestDigest;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal score;

    @Column(name = "max_score", nullable = false, precision = 10, scale = 2)
    private BigDecimal maxScore;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;
}
