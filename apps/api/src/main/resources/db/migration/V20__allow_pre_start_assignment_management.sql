ALTER TABLE assignments
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

DROP TRIGGER IF EXISTS assignments_validate_update;

DELIMITER $$
CREATE TRIGGER assignments_validate_update BEFORE UPDATE ON assignments
FOR EACH ROW
BEGIN
    IF NOT (OLD.classroom_id <=> NEW.classroom_id)
        OR NOT (OLD.exam_version_id <=> NEW.exam_version_id)
        OR NOT (OLD.assigned_by <=> NEW.assigned_by)
        OR NOT (OLD.mode <=> NEW.mode)
        OR NOT (OLD.duration_seconds <=> NEW.duration_seconds)
        OR NOT (OLD.due_at <=> NEW.due_at)
        OR NOT (OLD.rubric_code <=> NEW.rubric_code) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Issued assignment details cannot be changed';
    END IF;

    IF (NOT (OLD.is_active <=> NEW.is_active)
        OR NOT (OLD.monitor_tab <=> NEW.monitor_tab)
        OR NOT (OLD.recording_required <=> NEW.recording_required)
        OR NOT (OLD.monitor_camera <=> NEW.monitor_camera)
        OR NOT (OLD.monitor_fullscreen <=> NEW.monitor_fullscreen))
        AND EXISTS (
            SELECT 1 FROM attempts t
            WHERE t.assignment_id = OLD.id AND t.started_at IS NOT NULL
        ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Assignment cannot be changed after a student starts';
    END IF;

    IF NEW.mode <> 'exam' AND (NEW.monitor_tab OR NEW.recording_required
        OR NEW.monitor_camera OR NEW.monitor_fullscreen) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Practice assignments cannot enable exam monitoring';
    END IF;
END$$
DELIMITER ;
