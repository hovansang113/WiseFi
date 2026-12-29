-- Persist student contextual AI assistant conversations and messages per attempt and question.
CREATE TABLE student_ai_conversations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    assignment_id BIGINT NOT NULL,
    attempt_id BIGINT NOT NULL,
    question_id VARCHAR(120) NOT NULL,
    question_type VARCHAR(40) NOT NULL,
    section_label VARCHAR(200),
    topic_label VARCHAR(160),
    question_preview VARCHAR(300) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE (student_id, attempt_id, question_id),
    FOREIGN KEY (student_id) REFERENCES users (id),
    FOREIGN KEY (assignment_id) REFERENCES assignments (id),
    FOREIGN KEY (attempt_id) REFERENCES attempts (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE student_ai_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    conversation_id BIGINT NOT NULL,
    role VARCHAR(16) NOT NULL CHECK (role IN ('user', 'assistant')),
    content TEXT NOT NULL,
    off_topic BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (conversation_id) REFERENCES student_ai_conversations (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE INDEX student_ai_conversations_student_updated_idx
    ON student_ai_conversations (student_id, updated_at DESC);
CREATE INDEX student_ai_messages_conv_created_idx
    ON student_ai_messages (conversation_id, created_at, id);
