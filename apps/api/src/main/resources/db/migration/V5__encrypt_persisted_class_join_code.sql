ALTER TABLE classrooms
    ADD COLUMN join_code_ciphertext VARCHAR(255) NULL,
    ADD COLUMN join_code_nonce VARCHAR(24) NULL,
    ADD COLUMN join_code_key_version SMALLINT NULL,
    ADD CONSTRAINT classrooms_join_code_encryption_check CHECK (
        (join_code_ciphertext IS NULL AND join_code_nonce IS NULL AND join_code_key_version IS NULL)
        OR
        (join_code_ciphertext IS NOT NULL AND join_code_nonce IS NOT NULL AND join_code_key_version IS NOT NULL)
    );
