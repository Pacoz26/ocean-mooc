-- E2/E3: learning sessions, progress events, video progress and merged watched intervals.
CREATE TABLE learning_session (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    video_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    active_student_id BIGINT NULL,
    active_seconds_total DOUBLE NOT NULL,
    max_sequence INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    last_activity_at DATETIME(6) NOT NULL,
    invalidated_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_learning_session_active_student UNIQUE (active_student_id),
    CONSTRAINT ck_learning_session_active_seconds CHECK (active_seconds_total >= 0),
    CONSTRAINT ck_learning_session_max_sequence CHECK (max_sequence >= 0),
    CONSTRAINT fk_learning_session_student FOREIGN KEY (student_id) REFERENCES users (id),
    CONSTRAINT fk_learning_session_course FOREIGN KEY (course_id) REFERENCES course (id),
    CONSTRAINT fk_learning_session_video FOREIGN KEY (video_id) REFERENCES video (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_learning_session_student ON learning_session (student_id, status);

CREATE TABLE progress_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    video_id BIGINT NOT NULL,
    sequence_no INT NOT NULL,
    from_seconds DOUBLE NOT NULL,
    to_seconds DOUBLE NOT NULL,
    position_seconds DOUBLE NOT NULL,
    active_seconds DOUBLE NOT NULL,
    playback_rate DOUBLE NOT NULL,
    payload_digest VARCHAR(64) NOT NULL,
    received_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_progress_event_session_sequence UNIQUE (session_id, sequence_no),
    CONSTRAINT ck_progress_event_sequence CHECK (sequence_no > 0),
    CONSTRAINT ck_progress_event_bounds CHECK (
        from_seconds >= 0
        AND to_seconds >= from_seconds
        AND position_seconds >= 0
        AND active_seconds >= 0
        AND active_seconds <= 30
        AND playback_rate >= 0.5
        AND playback_rate <= 2
    ),
    CONSTRAINT fk_progress_event_session FOREIGN KEY (session_id) REFERENCES learning_session (id),
    CONSTRAINT fk_progress_event_student FOREIGN KEY (student_id) REFERENCES users (id),
    CONSTRAINT fk_progress_event_course FOREIGN KEY (course_id) REFERENCES course (id),
    CONSTRAINT fk_progress_event_video FOREIGN KEY (video_id) REFERENCES video (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_progress_event_session ON progress_event (session_id, sequence_no);

CREATE TABLE video_progress (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    video_id BIGINT NOT NULL,
    last_position_seconds DOUBLE NOT NULL,
    covered_seconds DOUBLE NOT NULL,
    active_seconds_total DOUBLE NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_video_progress_student_video UNIQUE (student_id, video_id),
    CONSTRAINT ck_video_progress_values CHECK (
        last_position_seconds >= 0
        AND covered_seconds >= 0
        AND active_seconds_total >= 0
    ),
    CONSTRAINT fk_video_progress_student FOREIGN KEY (student_id) REFERENCES users (id),
    CONSTRAINT fk_video_progress_course FOREIGN KEY (course_id) REFERENCES course (id),
    CONSTRAINT fk_video_progress_video FOREIGN KEY (video_id) REFERENCES video (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_video_progress_student_course ON video_progress (student_id, course_id);

CREATE TABLE watched_interval (
    id BIGINT NOT NULL AUTO_INCREMENT,
    video_progress_id BIGINT NOT NULL,
    start_seconds DOUBLE NOT NULL,
    end_seconds DOUBLE NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_watched_interval CHECK (start_seconds >= 0 AND end_seconds > start_seconds),
    CONSTRAINT fk_watched_interval_progress FOREIGN KEY (video_progress_id)
        REFERENCES video_progress (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_watched_interval_progress ON watched_interval (video_progress_id, start_seconds);
