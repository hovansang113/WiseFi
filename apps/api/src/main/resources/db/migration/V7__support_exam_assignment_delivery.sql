ALTER TABLE assignments
    ADD COLUMN due_at TIMESTAMP(6) NULL,
    ADD COLUMN rubric_code VARCHAR(32) NOT NULL DEFAULT 'general',
    ADD CONSTRAINT assignments_rubric_code_check
        CHECK (rubric_code IN ('general', 'knowledge', 'skills'));
