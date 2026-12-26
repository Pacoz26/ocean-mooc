-- B1: category, course, chapter, video and attachment models.
CREATE TABLE category (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(64) NOT NULL,
    parent_id BIGINT NULL,
    sort_order INT NOT NULL,
    enabled BIT(1) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_category_parent FOREIGN KEY (parent_id) REFERENCES category (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_category_parent ON category (parent_id);

CREATE TABLE course (
    id BIGINT NOT NULL AUTO_INCREMENT,
    owner_id BIGINT NOT NULL,
    category_id BIGINT NULL,
    course_name VARCHAR(120) NOT NULL,
    cover_url VARCHAR(512) NULL,
    description VARCHAR(2000) NULL,
    status ENUM('DRAFT', 'PENDING_REVIEW', 'REJECTED', 'PUBLISHED', 'OFFLINE') NOT NULL,
    version BIGINT NOT NULL,
    ever_published BIT(1) NOT NULL,
    first_published_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_course_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT fk_course_category FOREIGN KEY (category_id) REFERENCES category (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_course_owner ON course (owner_id);
CREATE INDEX idx_course_category ON course (category_id);

CREATE TABLE chapter (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    sort_order INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_chapter_course_sort UNIQUE (course_id, sort_order),
    CONSTRAINT fk_chapter_course FOREIGN KEY (course_id) REFERENCES course (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE TABLE video (
    id BIGINT NOT NULL AUTO_INCREMENT,
    chapter_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    url VARCHAR(512) NOT NULL,
    duration_seconds INT NOT NULL,
    resource_status ENUM('PENDING_CHECK', 'VALID', 'INVALID') NOT NULL,
    resource_checked_at DATETIME(6) NULL,
    resource_checked_by BIGINT NULL,
    sort_order INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_video_chapter_sort UNIQUE (chapter_id, sort_order),
    CONSTRAINT ck_video_duration CHECK (duration_seconds > 0),
    CONSTRAINT fk_video_chapter FOREIGN KEY (chapter_id) REFERENCES chapter (id),
    CONSTRAINT fk_video_checked_by FOREIGN KEY (resource_checked_by) REFERENCES users (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE TABLE attachment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    chapter_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    url VARCHAR(512) NOT NULL,
    resource_status ENUM('PENDING_CHECK', 'VALID', 'INVALID') NOT NULL,
    resource_checked_at DATETIME(6) NULL,
    resource_checked_by BIGINT NULL,
    sort_order INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_attachment_chapter_sort UNIQUE (chapter_id, sort_order),
    CONSTRAINT fk_attachment_chapter FOREIGN KEY (chapter_id) REFERENCES chapter (id),
    CONSTRAINT fk_attachment_checked_by FOREIGN KEY (resource_checked_by) REFERENCES users (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
