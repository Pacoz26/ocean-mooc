-- G1/G3: extend audit actions for user administration and record success/failure separately.
ALTER TABLE audit_log MODIFY COLUMN action ENUM(
    'SUBMIT', 'REVISE', 'APPROVE', 'REJECT', 'OFFLINE',
    'USER_FREEZE', 'USER_UNFREEZE', 'TEACHER_GRANT', 'TEACHER_REVOKE'
) NOT NULL;

ALTER TABLE audit_log ADD COLUMN result ENUM('SUCCESS', 'FAILURE') NOT NULL DEFAULT 'SUCCESS' AFTER after_status;

CREATE INDEX idx_audit_operator_created ON audit_log (operator_id, created_at);
CREATE INDEX idx_audit_action_created ON audit_log (action, created_at);
CREATE INDEX idx_audit_result_created ON audit_log (result, created_at);
