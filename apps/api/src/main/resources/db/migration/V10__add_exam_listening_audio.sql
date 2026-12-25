ALTER TABLE exam_versions
    ADD COLUMN listening_file_name VARCHAR(255) NULL,
    ADD COLUMN listening_content_type VARCHAR(32) NULL,
    ADD COLUMN listening_audio MEDIUMBLOB NULL,
    ADD COLUMN listening_max_plays INTEGER NULL,
    ADD CONSTRAINT exam_versions_listening_check CHECK (
        (listening_file_name IS NULL AND listening_content_type IS NULL
            AND listening_audio IS NULL AND listening_max_plays IS NULL)
        OR (listening_file_name IS NOT NULL AND listening_content_type IS NOT NULL
            AND listening_content_type IN ('audio/mpeg', 'audio/wav')
            AND listening_audio IS NOT NULL AND OCTET_LENGTH(listening_audio) BETWEEN 1 AND 5242880
            AND listening_max_plays IS NOT NULL AND listening_max_plays BETWEEN 1 AND 10)
    );

ALTER TABLE attempts
    ADD COLUMN listening_plays_used INTEGER NOT NULL DEFAULT 0
        CHECK (listening_plays_used BETWEEN 0 AND 10);
