-- X-CSV: audit action for authorized teacher CSV exports.
ALTER TABLE audit_log ALTER COLUMN action SET DATA TYPE ENUM(
  'SUBMIT', 'REVISE', 'APPROVE', 'REJECT', 'OFFLINE',
  'USER_FREEZE', 'USER_UNFREEZE', 'TEACHER_GRANT', 'TEACHER_REVOKE',
  'EXPORT_CSV'
);
