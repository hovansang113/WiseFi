-- Persist pause/resume remaining seconds on student exam attempts.
ALTER TABLE attempts
    ADD COLUMN remaining_seconds INTEGER NULL
        CHECK (remaining_seconds IS NULL OR remaining_seconds >= 0);
