-- E-R: idempotent note creation by (student_id, request_id) plus normalized request digest.
ALTER TABLE note ADD COLUMN request_id VARCHAR(128) NULL;
ALTER TABLE note ADD COLUMN request_digest VARCHAR(64) NULL;

ALTER TABLE note ADD CONSTRAINT uk_note_student_request UNIQUE (student_id, request_id);
