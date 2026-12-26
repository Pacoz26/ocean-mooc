-- C1/C2: append-only course review history and minimal audit log.
CREATE TABLE course_review (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    submitter_id BIGINT NOT NULL,
    reviewer_id BIGINT NULL,
    submitted_version BIGINT NOT NULL,
    submitted_at DATETIME(6) NOT NULL,
    reviewed_at DATETIME(6) NULL,
    review_status ENUM('PENDING', 'APPROVED', 'REJECTED', 'OFFLINE') NOT NULL,
    review_comment VARCHAR(500) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_review_course_version UNIQUE (course_id, submitted_version),
    CONSTRAINT fk_review_course FOREIGN KEY (course_id) REFERENCES course (id) ON DELETE CASCADE,
    CONSTRAINT fk_review_submitter FOREIGN KEY (submitter_id) REFERENCES users (id),
    CONSTRAINT fk_review_reviewer FOREIGN KEY (reviewer_id) REFERENCES users (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_review_course_status ON course_review (course_id, review_status);

CREATE TABLE audit_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    operator_id BIGINT NOT NULL,
    action ENUM('SUBMIT', 'REVISE', 'APPROVE', 'REJECT', 'OFFLINE') NOT NULL,
    target_type VARCHAR(30) NOT NULL,
    target_id BIGINT NOT NULL,
    before_status VARCHAR(20) NULL,
    after_status VARCHAR(20) NULL,
    created_at DATETIME(6) NOT NULL,
    reason VARCHAR(500) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_operator FOREIGN KEY (operator_id) REFERENCES users (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_audit_target ON audit_log (target_type, target_id);
CREATE INDEX idx_audit_created ON audit_log (created_at);
