-- E1: student timestamped plain-text notes bound to a course video.
CREATE TABLE note (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    chapter_id BIGINT NOT NULL,
    video_id BIGINT NOT NULL,
    timestamp_seconds DOUBLE NOT NULL,
    note_text VARCHAR(5000) NOT NULL,
    version BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_note_timestamp CHECK (timestamp_seconds >= 0),
    CONSTRAINT fk_note_student FOREIGN KEY (student_id) REFERENCES users (id),
    CONSTRAINT fk_note_course FOREIGN KEY (course_id) REFERENCES course (id),
    CONSTRAINT fk_note_chapter FOREIGN KEY (chapter_id) REFERENCES chapter (id),
    CONSTRAINT fk_note_video FOREIGN KEY (video_id) REFERENCES video (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_note_student_course ON note (student_id, course_id, updated_at, id);
CREATE INDEX idx_note_student_video ON note (student_id, video_id);
