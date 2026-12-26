-- E-R: idempotent note creation by (student_id, request_id) plus normalized request digest.
ALTER TABLE note ADD COLUMN request_id VARCHAR(128);
ALTER TABLE note ADD COLUMN request_digest VARCHAR(64);

CREATE UNIQUE INDEX uk_note_student_request ON note (student_id, request_id);
