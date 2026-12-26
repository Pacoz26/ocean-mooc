-- F1/F2: chapter quizzes, SINGLE/TRUE_FALSE questions and immutable submission snapshots.
CREATE TABLE quiz (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    chapter_id BIGINT NOT NULL,
    open_at DATETIME(6) NULL,
    close_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_quiz_chapter UNIQUE (chapter_id),
    CONSTRAINT ck_quiz_time CHECK (open_at IS NULL OR close_at IS NULL OR open_at < close_at),
    CONSTRAINT fk_quiz_course FOREIGN KEY (course_id) REFERENCES course (id) ON DELETE CASCADE,
    CONSTRAINT fk_quiz_chapter FOREIGN KEY (chapter_id) REFERENCES chapter (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_quiz_course ON quiz (course_id);

CREATE TABLE question (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quiz_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL,
    stem VARCHAR(2000) NOT NULL,
    explanation VARCHAR(4000) NULL,
    score DECIMAL(6, 2) NOT NULL,
    correct_boolean BOOLEAN NULL,
    sort_order INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_question_quiz_order UNIQUE (quiz_id, sort_order),
    CONSTRAINT ck_question_type CHECK (type IN ('SINGLE', 'TRUE_FALSE')),
    CONSTRAINT ck_question_score CHECK (score > 0),
    CONSTRAINT fk_question_quiz FOREIGN KEY (quiz_id) REFERENCES quiz (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_question_quiz ON question (quiz_id, sort_order);

CREATE TABLE question_option (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_id BIGINT NOT NULL,
    option_id VARCHAR(64) NOT NULL,
    option_text VARCHAR(1000) NOT NULL,
    correct BOOLEAN NOT NULL,
    sort_order INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_question_option_id UNIQUE (question_id, option_id),
    CONSTRAINT ck_question_option_text CHECK (CHAR_LENGTH(TRIM(option_text)) > 0),
    CONSTRAINT fk_question_option_question FOREIGN KEY (question_id) REFERENCES question (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_question_option_question ON question_option (question_id, sort_order);

CREATE TABLE quiz_submission (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quiz_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    request_id VARCHAR(128) NOT NULL,
    request_digest VARCHAR(64) NOT NULL,
    score DECIMAL(10, 2) NOT NULL,
    max_score DECIMAL(10, 2) NOT NULL,
    submitted_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_quiz_submission_student_request UNIQUE (student_id, request_id),
    CONSTRAINT ck_quiz_submission_score CHECK (
        score >= 0 AND max_score >= 0 AND score <= max_score
    ),
    CONSTRAINT fk_quiz_submission_quiz FOREIGN KEY (quiz_id) REFERENCES quiz (id),
    CONSTRAINT fk_quiz_submission_course FOREIGN KEY (course_id) REFERENCES course (id),
    CONSTRAINT fk_quiz_submission_student FOREIGN KEY (student_id) REFERENCES users (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_quiz_submission_quiz ON quiz_submission (quiz_id, submitted_at, id);
CREATE INDEX idx_quiz_submission_student ON quiz_submission (student_id, submitted_at, id);
CREATE INDEX idx_quiz_submission_course ON quiz_submission (course_id, submitted_at, id);

CREATE TABLE submission_answer (
    id BIGINT NOT NULL AUTO_INCREMENT,
    submission_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    question_type VARCHAR(20) NOT NULL,
    stem VARCHAR(2000) NOT NULL,
    explanation VARCHAR(4000) NULL,
    max_score DECIMAL(6, 2) NOT NULL,
    sort_order INT NOT NULL,
    correct_option_id VARCHAR(64) NULL,
    correct_boolean BOOLEAN NULL,
    selected_option_id VARCHAR(64) NULL,
    boolean_answer BOOLEAN NULL,
    is_correct BOOLEAN NOT NULL,
    earned_score DECIMAL(6, 2) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_submission_answer_type CHECK (question_type IN ('SINGLE', 'TRUE_FALSE')),
    CONSTRAINT ck_submission_answer_score CHECK (
        max_score > 0 AND earned_score >= 0 AND earned_score <= max_score
    ),
    CONSTRAINT fk_submission_answer_submission FOREIGN KEY (submission_id)
        REFERENCES quiz_submission (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_submission_answer_submission ON submission_answer (submission_id, sort_order);

CREATE TABLE submission_answer_option (
    id BIGINT NOT NULL AUTO_INCREMENT,
    submission_answer_id BIGINT NOT NULL,
    option_id VARCHAR(64) NOT NULL,
    option_text VARCHAR(1000) NOT NULL,
    correct BOOLEAN NOT NULL,
    sort_order INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_submission_answer_option UNIQUE (submission_answer_id, option_id),
    CONSTRAINT fk_submission_answer_option_answer FOREIGN KEY (submission_answer_id)
        REFERENCES submission_answer (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_submission_answer_option_answer ON submission_answer_option (submission_answer_id, sort_order);
