CREATE TABLE submission_review_workspaces (
    attempt_id BIGINT PRIMARY KEY,
    revision BIGINT NOT NULL,
    pending_count INT NOT NULL DEFAULT 0,
    workspace_data LONGTEXT NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    FOREIGN KEY (attempt_id) REFERENCES attempts(id)
);

CREATE TABLE submission_review_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    revision BIGINT NOT NULL,
    target VARCHAR(255) NOT NULL,
    before_value LONGTEXT NULL,
    after_value LONGTEXT NULL,
    changed_at TIMESTAMP(6) NOT NULL,
    FOREIGN KEY (attempt_id) REFERENCES attempts(id),
    FOREIGN KEY (teacher_id) REFERENCES users(id)
);
CREATE INDEX submission_review_audit_attempt_idx ON submission_review_audit(attempt_id, revision);
