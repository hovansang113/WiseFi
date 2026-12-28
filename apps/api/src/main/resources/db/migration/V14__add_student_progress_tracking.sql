-- Track when a student first opens published/available results and store read-only self-practice attempts.
ALTER TABLE attempt_results
    ADD COLUMN results_viewed_at TIMESTAMP(6) NULL;

CREATE TABLE student_self_practice_attempts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    assignment_id BIGINT NOT NULL,
    topic_label VARCHAR(160) NOT NULL,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    practiced_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (attempt_id) REFERENCES attempts (id),
    FOREIGN KEY (student_id) REFERENCES users (id),
    FOREIGN KEY (assignment_id) REFERENCES assignments (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE INDEX self_practice_assignment_student_idx
    ON student_self_practice_attempts (assignment_id, student_id);
CREATE INDEX self_practice_attempt_topic_idx
    ON student_self_practice_attempts (attempt_id, topic_label, is_correct);
