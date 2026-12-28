ALTER TABLE proctor_events
    DROP CHECK proctor_events_event_type_check;

ALTER TABLE proctor_events
    ADD CONSTRAINT proctor_events_event_type_check CHECK (event_type IN (
        'tab_hidden', 'tab_visible', 'focus_lost', 'focus_returned',
        'share_granted', 'share_stopped', 'share_interrupted',
        'camera_started', 'camera_stopped', 'camera_interrupted', 'camera_recovered',
        'fullscreen_exited', 'fullscreen_entered',
        'face_not_detected', 'face_detected',
        'head_turned_away', 'head_returned', 'gaze_away', 'gaze_returned',
        'multiple_faces', 'face_count_normal',
        'eyes_closed', 'eyes_opened', 'eyes_not_detected', 'eyes_detected'
    ));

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
              (NEW.event_type IN ('tab_hidden', 'tab_visible', 'focus_lost', 'focus_returned') AND a.monitor_tab)
              OR (NEW.event_type IN (
                    'camera_started', 'camera_stopped', 'camera_interrupted', 'camera_recovered',
                    'face_not_detected', 'face_detected', 'head_turned_away', 'head_returned',
                    'gaze_away', 'gaze_returned', 'multiple_faces', 'face_count_normal',
                    'eyes_closed', 'eyes_opened', 'eyes_not_detected', 'eyes_detected'
                 ) AND a.monitor_camera)
              OR (NEW.event_type IN ('fullscreen_exited', 'fullscreen_entered') AND a.monitor_fullscreen)
              OR (NEW.event_type IN ('share_granted', 'share_stopped', 'share_interrupted') AND a.recording_required)
          )
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'This assignment does not enable that monitoring event';
    END IF;
END$$
DELIMITER ;
