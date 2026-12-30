-- This migration may be retried after a failed Flyway record. MySQL DDL commits
-- independently, so check each column before adding it to preserve any data
-- already written to a column by an earlier attempt.
SET @practice_worksheet_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'student_ai_conversations'
      AND column_name = 'practice_worksheet'
);
SET @practice_worksheet_ddl = IF(
    @practice_worksheet_exists = 0,
    'ALTER TABLE student_ai_conversations ADD COLUMN practice_worksheet JSON NULL',
    'SELECT 1'
);
PREPARE practice_worksheet_stmt FROM @practice_worksheet_ddl;
EXECUTE practice_worksheet_stmt;
DEALLOCATE PREPARE practice_worksheet_stmt;

SET @practice_evaluation_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'student_ai_conversations'
      AND column_name = 'practice_evaluation'
);
SET @practice_evaluation_ddl = IF(
    @practice_evaluation_exists = 0,
    'ALTER TABLE student_ai_conversations ADD COLUMN practice_evaluation JSON NULL',
    'SELECT 1'
);
PREPARE practice_evaluation_stmt FROM @practice_evaluation_ddl;
EXECUTE practice_evaluation_stmt;
DEALLOCATE PREPARE practice_evaluation_stmt;
