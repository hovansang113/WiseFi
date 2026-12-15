-- WiseFi MVP schema for MySQL 8.4.
CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(254) COLLATE utf8mb4_0900_as_ci NOT NULL UNIQUE CHECK (CAST(email AS BINARY) = CAST(LOWER(TRIM(email)) AS BINARY) AND email <> ''),
    full_name text NOT NULL CHECK (TRIM(full_name) <> ''),
    password_hash text NOT NULL CHECK (password_hash <> ''),
    role VARCHAR(32) NOT NULL CHECK (role IN ('teacher', 'student')),
    status VARCHAR(32) NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'disabled')),
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE auth_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id bigint NOT NULL,
    token_hash VARCHAR(255) NOT NULL UNIQUE,
    expires_at TIMESTAMP(6) NOT NULL,
    revoked_at TIMESTAMP(6),
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (user_id) REFERENCES users (id),
    CHECK (expires_at > created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE classrooms (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    teacher_id bigint NOT NULL,
    name text NOT NULL CHECK (TRIM(name) <> ''),
    join_code_hash VARCHAR(255) NOT NULL UNIQUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (teacher_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE classroom_members (
    classroom_id bigint NOT NULL,
    student_id bigint NOT NULL,
    joined_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (classroom_id) REFERENCES classrooms (id),
    FOREIGN KEY (student_id) REFERENCES users (id),
    PRIMARY KEY (classroom_id, student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE exams (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_teacher_id bigint NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (owner_teacher_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE exam_versions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    exam_id bigint NOT NULL,
    version_no integer NOT NULL CHECK (version_no > 0),
    title text NOT NULL CHECK (TRIM(title) <> ''),
    instructions TEXT NOT NULL DEFAULT (''),
    source_refs JSON NOT NULL DEFAULT (JSON_ARRAY()) CHECK (JSON_TYPE(source_refs) = 'ARRAY'),
    authoring_prompt TEXT NOT NULL DEFAULT (''),
    questions JSON NOT NULL DEFAULT (JSON_ARRAY()) CHECK (JSON_TYPE(questions) = 'ARRAY'),
    answer_key JSON NOT NULL DEFAULT (JSON_OBJECT()) CHECK (JSON_TYPE(answer_key) = 'OBJECT'),
    approved_by BIGINT,
    approved_at TIMESTAMP(6),
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    draft_exam_id BIGINT GENERATED ALWAYS AS (IF(approved_at IS NULL, exam_id, NULL)) STORED,
    UNIQUE (exam_id, version_no),
    UNIQUE (draft_exam_id),
    FOREIGN KEY (exam_id) REFERENCES exams (id),
    FOREIGN KEY (approved_by) REFERENCES users (id),
    CHECK ((approved_at IS NULL) = (approved_by IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE assignments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    classroom_id bigint NOT NULL,
    exam_version_id bigint NOT NULL,
    assigned_by bigint NOT NULL,
    mode VARCHAR(32) NOT NULL CHECK (mode IN ('exam', 'practice')),
    duration_seconds integer CHECK (duration_seconds > 0),
    monitor_tab boolean NOT NULL DEFAULT false,
    recording_required boolean NOT NULL DEFAULT false,
    assigned_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE (id, classroom_id),
    FOREIGN KEY (classroom_id) REFERENCES classrooms (id),
    FOREIGN KEY (exam_version_id) REFERENCES exam_versions (id),
    FOREIGN KEY (assigned_by) REFERENCES users (id),
    CHECK (
        (mode = 'exam' AND duration_seconds IS NOT NULL)
        OR (mode = 'practice' AND NOT monitor_tab AND NOT recording_required)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE attempts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    assignment_id bigint NOT NULL,
    classroom_id bigint NOT NULL,
    student_id bigint NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'awaiting_permission'
        CHECK (status IN ('awaiting_permission', 'in_progress', 'submitted', 'timed_out')),
    answers JSON NOT NULL DEFAULT (JSON_OBJECT()) CHECK (JSON_TYPE(answers) = 'OBJECT'),
    save_revision integer NOT NULL DEFAULT 0 CHECK (save_revision >= 0),
    started_at TIMESTAMP(6),
    deadline_at TIMESTAMP(6),
    submitted_at TIMESTAMP(6),
    UNIQUE (assignment_id, student_id),
    FOREIGN KEY (assignment_id, classroom_id) REFERENCES assignments (id, classroom_id),
    FOREIGN KEY (classroom_id, student_id) REFERENCES classroom_members (classroom_id, student_id),
    CHECK ((started_at IS NULL) = (status = 'awaiting_permission')),
    CHECK ((submitted_at IS NOT NULL) = (status IN ('submitted', 'timed_out'))),
    CHECK (deadline_at IS NULL OR (started_at IS NOT NULL AND deadline_at > started_at)),
    CHECK (submitted_at IS NULL OR submitted_at >= started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE attempt_results (
    attempt_id bigint PRIMARY KEY,
    grading_status VARCHAR(32) NOT NULL DEFAULT 'queued'
        CHECK (grading_status IN ('queued', 'processing', 'ready', 'failed')),
    score numeric(12,3) CHECK (score >= 0),
    correct_count integer CHECK (correct_count >= 0),
    incorrect_count integer CHECK (incorrect_count >= 0),
    blank_count integer CHECK (blank_count >= 0),
    item_results JSON CHECK (JSON_TYPE(item_results) = 'OBJECT'),
    graded_at TIMESTAMP(6),
    analysis_status VARCHAR(32) NOT NULL DEFAULT 'waiting'
        CHECK (analysis_status IN ('waiting', 'queued', 'processing', 'ready', 'failed', 'insufficient_evidence')),
    topic_analysis JSON CHECK (JSON_TYPE(topic_analysis) = 'ARRAY'),
    analyzed_at TIMESTAMP(6),
    CHECK (
        (grading_status = 'ready' AND score IS NOT NULL AND correct_count IS NOT NULL
            AND incorrect_count IS NOT NULL AND blank_count IS NOT NULL
            AND item_results IS NOT NULL AND graded_at IS NOT NULL)
        OR (grading_status <> 'ready' AND score IS NULL AND correct_count IS NULL
            AND incorrect_count IS NULL AND blank_count IS NULL
            AND item_results IS NULL AND graded_at IS NULL)
    ),
    FOREIGN KEY (attempt_id) REFERENCES attempts (id),
    CHECK (analysis_status = 'waiting' OR grading_status = 'ready'),
    CHECK ((analysis_status = 'ready') = (topic_analysis IS NOT NULL)),
    CHECK ((analysis_status IN ('ready', 'insufficient_evidence')) = (analyzed_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE proctor_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id bigint NOT NULL,
    event_type VARCHAR(32) NOT NULL CHECK (event_type IN (
        'tab_hidden', 'tab_visible', 'share_granted', 'share_stopped', 'share_interrupted'
    )),
    observed_at TIMESTAMP(6),
    received_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (attempt_id) REFERENCES attempts (id),
    UNIQUE (id, attempt_id, event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE TABLE screen_recordings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id bigint NOT NULL,
    consent_event_id bigint NOT NULL,
    consent_event_type VARCHAR(32) GENERATED ALWAYS AS ('share_granted') STORED,
    segment_no integer NOT NULL CHECK (segment_no > 0),
    object_key VARCHAR(512) UNIQUE,
    status VARCHAR(32) NOT NULL CHECK (status IN ('recording', 'ready', 'failed', 'purged')),
    started_at TIMESTAMP(6) NOT NULL,
    ended_at TIMESTAMP(6),
    purge_after TIMESTAMP(6),
    active_attempt_id BIGINT GENERATED ALWAYS AS (IF(status = 'recording', attempt_id, NULL)) STORED,
    UNIQUE (attempt_id, segment_no),
    UNIQUE (active_attempt_id),
    FOREIGN KEY (attempt_id) REFERENCES attempts (id),
    FOREIGN KEY (consent_event_id, attempt_id, consent_event_type)
        REFERENCES proctor_events (id, attempt_id, event_type),
    CHECK (ended_at IS NULL OR ended_at >= started_at),
    CHECK (status NOT IN ('ready', 'purged') OR ended_at IS NOT NULL),
    CHECK (status <> 'ready' OR object_key IS NOT NULL),
    CHECK (status <> 'purged' OR object_key IS NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE INDEX auth_sessions_user_idx ON auth_sessions (user_id);
CREATE INDEX classrooms_teacher_idx ON classrooms (teacher_id);
CREATE INDEX classroom_members_student_idx ON classroom_members (student_id);
CREATE INDEX exams_owner_idx ON exams (owner_teacher_id);
CREATE INDEX assignments_class_idx ON assignments (classroom_id, assigned_at);
CREATE INDEX assignments_version_idx ON assignments (exam_version_id);
CREATE INDEX attempts_student_idx ON attempts (student_id);
CREATE INDEX attempts_due_idx ON attempts (status, deadline_at);
CREATE INDEX proctor_events_attempt_idx ON proctor_events (attempt_id, received_at, id);
CREATE INDEX screen_recordings_purge_idx ON screen_recordings (status, purge_after);
