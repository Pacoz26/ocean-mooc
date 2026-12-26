package com.oceanmooc.backend.student;

import java.time.Instant;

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
        name = "learning_session",
        indexes = {
                @Index(name = "idx_learning_session_student", columnList = "student_id, status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LearningSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "video_id", nullable = false)
    private Long videoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LearningSessionStatus status;

    /**
     * Mirrors studentId while ACTIVE and is NULL otherwise. The database unique
     * constraint on this nullable column guarantees one active session per student.
     */
    @Column(name = "active_student_id", unique = true)
    private Long activeStudentId;

    @Column(name = "active_seconds_total", nullable = false)
    private double activeSecondsTotal;

    @Column(name = "max_sequence", nullable = false)
    private int maxSequence;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_activity_at", nullable = false)
    private Instant lastActivityAt;

    @Column(name = "invalidated_at")
    private Instant invalidatedAt;
}
