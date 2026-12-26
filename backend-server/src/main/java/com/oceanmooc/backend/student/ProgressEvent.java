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
        name = "progress_event",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_progress_event_session_sequence",
                        columnNames = {"session_id", "sequence_no"}
                )
        },
        indexes = {
                @Index(name = "idx_progress_event_session", columnList = "session_id, sequence_no")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProgressEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "video_id", nullable = false)
    private Long videoId;

    @Column(name = "sequence_no", nullable = false)
    private int sequence;

    @Column(name = "from_seconds", nullable = false)
    private double fromSeconds;

    @Column(name = "to_seconds", nullable = false)
    private double toSeconds;

    @Column(name = "position_seconds", nullable = false)
    private double positionSeconds;

    @Column(name = "active_seconds", nullable = false)
    private double activeSeconds;

    @Column(name = "playback_rate", nullable = false)
    private double playbackRate;

    @Column(name = "payload_digest", nullable = false, length = 64)
    private String payloadDigest;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;
}
