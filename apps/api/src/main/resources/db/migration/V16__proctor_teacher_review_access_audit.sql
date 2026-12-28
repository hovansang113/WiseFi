CREATE TABLE proctor_evidence_access_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    teacher_id BIGINT NOT NULL,
    assignment_id BIGINT NOT NULL,
    attempt_id BIGINT NULL,
    event_id BIGINT NULL,
    evidence_id BIGINT NULL,
    outcome VARCHAR(32) NOT NULL CHECK (outcome IN ('issued', 'denied', 'cloudinary_unavailable', 'failed')),
    accessed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (teacher_id) REFERENCES users (id),
    FOREIGN KEY (assignment_id) REFERENCES assignments (id),
    FOREIGN KEY (attempt_id) REFERENCES attempts (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE INDEX proctor_evidence_access_audit_teacher_idx
    ON proctor_evidence_access_audit (teacher_id, accessed_at, id);
