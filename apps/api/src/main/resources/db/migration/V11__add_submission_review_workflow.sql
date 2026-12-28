-- Add teacher review workflow fields to attempt_results without touching immutable grading columns.
ALTER TABLE attempt_results
    ADD COLUMN review_status VARCHAR(32) NOT NULL DEFAULT 'ai_processing',
    ADD COLUMN ai_draft_score NUMERIC(12, 3) NULL,
    ADD COLUMN teacher_score NUMERIC(12, 3) NULL,
    ADD COLUMN reviewed_at TIMESTAMP(6) NULL,
    ADD COLUMN released_at TIMESTAMP(6) NULL,
    ADD CONSTRAINT attempt_results_review_status_check
        CHECK (review_status IN ('ai_processing', 'pending_review', 'approved', 'sent')),
    ADD CONSTRAINT attempt_results_ai_draft_score_check
        CHECK (ai_draft_score IS NULL OR ai_draft_score >= 0),
    ADD CONSTRAINT attempt_results_teacher_score_check
        CHECK (teacher_score IS NULL OR teacher_score >= 0);

UPDATE attempt_results
SET review_status = 'sent',
    released_at = COALESCE(released_at, graded_at)
WHERE grading_status = 'ready';

CREATE INDEX attempt_results_review_status_idx ON attempt_results (review_status);
