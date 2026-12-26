package com.oceanmooc.backend.student;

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
        name = "video_progress",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_video_progress_student_video",
                        columnNames = {"student_id", "video_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_video_progress_student_course",
                        columnList = "student_id, course_id"
                )
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VideoProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "video_id", nullable = false)
    private Long videoId;

    @Column(name = "last_position_seconds", nullable = false)
    private double lastPositionSeconds;

    @Column(name = "covered_seconds", nullable = false)
    private double coveredSeconds;

    @Column(name = "active_seconds_total", nullable = false)
    private double activeSecondsTotal;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
