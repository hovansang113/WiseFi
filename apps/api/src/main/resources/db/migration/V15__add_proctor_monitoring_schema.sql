SET @monitor_camera_column_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'assignments'
      AND column_name = 'monitor_camera'
);
SET @add_monitor_camera_column = IF(
    @monitor_camera_column_exists = 0,
    'ALTER TABLE assignments ADD COLUMN monitor_camera BOOLEAN NOT NULL DEFAULT FALSE',
    'SELECT 1'
);
PREPARE add_monitor_camera_column_stmt FROM @add_monitor_camera_column;
EXECUTE add_monitor_camera_column_stmt;
DEALLOCATE PREPARE add_monitor_camera_column_stmt;

SET @monitor_fullscreen_column_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'assignments'
      AND column_name = 'monitor_fullscreen'
);
SET @add_monitor_fullscreen_column = IF(
    @monitor_fullscreen_column_exists = 0,
    'ALTER TABLE assignments ADD COLUMN monitor_fullscreen BOOLEAN NOT NULL DEFAULT FALSE',
    'SELECT 1'
);
PREPARE add_monitor_fullscreen_column_stmt FROM @add_monitor_fullscreen_column;
EXECUTE add_monitor_fullscreen_column_stmt;
DEALLOCATE PREPARE add_monitor_fullscreen_column_stmt;

DROP TRIGGER IF EXISTS assignments_validate_update;
UPDATE assignments
SET monitor_camera = recording_required
WHERE monitor_camera <> recording_required;
DELIMITER $$
CREATE TRIGGER assignments_validate_update BEFORE UPDATE ON assignments
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'An issued assignment is immutable';
END$$
DELIMITER ;

ALTER TABLE assignments
    ADD CONSTRAINT assignments_monitoring_practice_check
        CHECK (mode = 'exam' OR (NOT monitor_camera AND NOT monitor_fullscreen));

ALTER TABLE proctor_events
    ADD COLUMN client_event_id VARCHAR(64) NULL,
    ADD COLUMN duration_ms INTEGER NULL CHECK (duration_ms IS NULL OR duration_ms BETWEEN 0 AND 86400000),
    ADD COLUMN signal_data JSON NULL CHECK (signal_data IS NULL OR JSON_TYPE(signal_data) = 'OBJECT'),
    ADD CONSTRAINT proctor_events_attempt_client_event_unique UNIQUE (attempt_id, client_event_id);

SET @proctor_event_check_name = (
    SELECT tc.constraint_name
    FROM information_schema.table_constraints tc
    JOIN information_schema.check_constraints cc
        ON cc.constraint_schema = tc.constraint_schema
        AND cc.constraint_name = tc.constraint_name
    WHERE tc.constraint_schema = DATABASE()
      AND tc.table_name = 'proctor_events'
      AND tc.constraint_type = 'CHECK'
      AND cc.check_clause LIKE '%tab_hidden%'
    LIMIT 1
);
SET @proctor_event_drop_check = CONCAT(
    'ALTER TABLE proctor_events DROP CHECK `', @proctor_event_check_name, '`'
);
PREPARE proctor_event_drop_check_stmt FROM @proctor_event_drop_check;
EXECUTE proctor_event_drop_check_stmt;
DEALLOCATE PREPARE proctor_event_drop_check_stmt;

ALTER TABLE proctor_events
    ADD CONSTRAINT proctor_events_event_type_check CHECK (event_type IN (
        'tab_hidden', 'tab_visible',
        'share_granted', 'share_stopped', 'share_interrupted',
        'camera_started', 'camera_stopped', 'camera_interrupted', 'camera_recovered',
        'fullscreen_exited', 'fullscreen_entered',
        'face_not_detected', 'face_detected',
        'head_turned_away', 'head_returned', 'gaze_away', 'gaze_returned',
        'multiple_faces', 'face_count_normal'
    ));

CREATE INDEX proctor_events_attempt_client_event_idx
    ON proctor_events (attempt_id, client_event_id);

CREATE TABLE proctor_evidence (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id BIGINT NOT NULL,
    attempt_id BIGINT NOT NULL,
    event_type VARCHAR(32) GENERATED ALWAYS AS ('multiple_faces') STORED,
    evidence_no TINYINT NOT NULL CHECK (evidence_no BETWEEN 1 AND 3),
    public_id VARCHAR(255) NOT NULL UNIQUE,
    image_format VARCHAR(8) NOT NULL CHECK (image_format IN ('jpg', 'jpeg', 'png')),
    byte_size INTEGER NOT NULL CHECK (byte_size BETWEEN 1 AND 5242880),
    width_px INTEGER NOT NULL CHECK (width_px BETWEEN 1 AND 4096),
    height_px INTEGER NOT NULL CHECK (height_px BETWEEN 1 AND 4096),
    sha256 CHAR(64) NOT NULL,
    uploaded_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE (event_id, sha256),
    UNIQUE (event_id, evidence_no),
    FOREIGN KEY (attempt_id) REFERENCES attempts (id),
    FOREIGN KEY (event_id, attempt_id, event_type)
        REFERENCES proctor_events (id, attempt_id, event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE INDEX proctor_evidence_attempt_idx ON proctor_evidence (attempt_id, uploaded_at, id);

DROP TRIGGER IF EXISTS proctor_events_validate_insert;

DELIMITER $$
CREATE TRIGGER proctor_events_validate_insert BEFORE INSERT ON proctor_events
FOR EACH ROW
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM attempts t
        JOIN assignments a ON a.id = t.assignment_id
        WHERE t.id = NEW.attempt_id
          AND a.mode = 'exam'
          AND (
              (NEW.event_type IN ('tab_hidden', 'tab_visible') AND a.monitor_tab)
              OR (NEW.event_type IN (
                    'camera_started', 'camera_stopped', 'camera_interrupted', 'camera_recovered',
                    'face_not_detected', 'face_detected', 'head_turned_away', 'head_returned',
                    'gaze_away', 'gaze_returned', 'multiple_faces', 'face_count_normal'
                 ) AND a.monitor_camera)
              OR (NEW.event_type IN ('fullscreen_exited', 'fullscreen_entered') AND a.monitor_fullscreen)
              OR (NEW.event_type IN ('share_granted', 'share_stopped', 'share_interrupted') AND a.recording_required)
          )
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'This assignment does not enable that monitoring event';
    END IF;
END$$
DELIMITER ;
