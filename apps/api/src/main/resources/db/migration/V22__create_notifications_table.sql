CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipient_id BIGINT NOT NULL,
    role VARCHAR(32) NOT NULL CHECK (role IN ('student', 'teacher')),
    type VARCHAR(48) NOT NULL CHECK (type IN (
        'ASSIGNMENT_CREATED', 'RESULTS_READY', 'DEADLINE_REMINDER', 'AI_GRADING_READY'
    )),
    title VARCHAR(255) NOT NULL CHECK (TRIM(title) <> ''),
    message TEXT NOT NULL CHECK (TRIM(message) <> ''),
    metadata JSON NOT NULL DEFAULT (JSON_OBJECT()) CHECK (JSON_TYPE(metadata) = 'OBJECT'),
    target_url VARCHAR(512) NOT NULL CHECK (TRIM(target_url) <> ''),
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    dedupe_key VARCHAR(190) NULL UNIQUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (recipient_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE INDEX notifications_recipient_feed_idx
    ON notifications (recipient_id, role, is_read, created_at, id);
