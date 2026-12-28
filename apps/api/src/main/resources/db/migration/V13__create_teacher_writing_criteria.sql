CREATE TABLE teacher_writing_criteria (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    teacher_id BIGINT NOT NULL,
    description VARCHAR(240) NOT NULL,
    CONSTRAINT teacher_writing_criteria_teacher_fk FOREIGN KEY (teacher_id) REFERENCES users (id),
    CONSTRAINT teacher_writing_criteria_description_unique UNIQUE (teacher_id, description),
    CONSTRAINT teacher_writing_criteria_description_nonblank CHECK (TRIM(description) <> '')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
