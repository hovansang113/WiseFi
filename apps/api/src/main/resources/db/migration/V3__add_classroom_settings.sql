ALTER TABLE classrooms
    ADD COLUMN subject_level VARCHAR(100) NOT NULL DEFAULT '',
    ADD COLUMN academic_year VARCHAR(20) NOT NULL DEFAULT '',
    ADD COLUMN term VARCHAR(40) NOT NULL DEFAULT '',
    ADD COLUMN submission_rule VARCHAR(32) NOT NULL DEFAULT 'flexible',
    ADD COLUMN default_rubric VARCHAR(32) NOT NULL DEFAULT 'general';
