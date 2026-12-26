-- A3: display name + role/user_role tables, preserving users.role as the primary role.
ALTER TABLE users ADD COLUMN display_name VARCHAR(64) NULL;
UPDATE users SET display_name = username WHERE display_name IS NULL;
ALTER TABLE users MODIFY COLUMN display_name VARCHAR(64) NOT NULL;

CREATE TABLE role (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name ENUM('ADMIN', 'STUDENT', 'TEACHER') NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_role_name UNIQUE (name)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE TABLE user_role (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    granted_by BIGINT NULL,
    granted_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_role_user_role UNIQUE (user_id, role_id),
    CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES role (id),
    CONSTRAINT fk_user_role_granted_by FOREIGN KEY (granted_by) REFERENCES users (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

INSERT INTO role (name) VALUES ('STUDENT'), ('TEACHER'), ('ADMIN');

INSERT INTO user_role (user_id, role_id, granted_by, granted_at)
SELECT u.id, r.id, NULL, u.created_at
FROM users u
JOIN role r ON r.name = u.role;
