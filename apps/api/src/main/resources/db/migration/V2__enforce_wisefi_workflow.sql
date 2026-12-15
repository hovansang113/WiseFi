DELIMITER $$

CREATE PROCEDURE validate_approved_exam(
    IN exam BIGINT, IN approver BIGINT, IN question_set JSON, IN answers JSON
)
BEGIN
    DECLARE question_count INT;
    DECLARE question_no INT DEFAULT 0;
    DECLARE question JSON;
    DECLARE question_id TEXT;
    DECLARE options JSON;
    DECLARE option_no INT;
    DECLARE option_id TEXT;
    DECLARE option_label JSON;
    DECLARE solution JSON;
    DECLARE seen JSON;

    SET question_count = JSON_LENGTH(question_set);
    SET seen = JSON_OBJECT();
    IF NOT EXISTS (SELECT 1 FROM exams WHERE id = exam AND owner_teacher_id = approver)
        OR JSON_TYPE(question_set) <> 'ARRAY' OR question_count = 0
        OR JSON_TYPE(answers) <> 'OBJECT' OR JSON_LENGTH(answers) <> question_count THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Approval requires a complete question set and the owner';
    END IF;

    WHILE question_no < question_count DO
        SET question = JSON_EXTRACT(question_set, CONCAT('$[', question_no, ']'));
        SET question_id = JSON_UNQUOTE(JSON_EXTRACT(question, '$.id'));
        SET options = JSON_EXTRACT(question, '$.options');
        SET solution = JSON_EXTRACT(answers, CONCAT('$.', JSON_QUOTE(question_id)));
        IF NOT (JSON_TYPE(JSON_EXTRACT(question, '$.id')) <=> 'STRING')
            OR TRIM(question_id) = ''
            OR JSON_CONTAINS_PATH(seen, 'one', CONCAT('$.', JSON_QUOTE(question_id)))
            OR NOT (JSON_TYPE(JSON_EXTRACT(question, '$.prompt')) <=> 'STRING')
            OR TRIM(JSON_UNQUOTE(JSON_EXTRACT(question, '$.prompt'))) = ''
            OR NOT (JSON_TYPE(JSON_EXTRACT(question, '$.topic')) <=> 'STRING')
            OR TRIM(JSON_UNQUOTE(JSON_EXTRACT(question, '$.topic'))) = ''
            OR COALESCE(JSON_TYPE(JSON_EXTRACT(question, '$.points')), '') NOT IN ('INTEGER', 'DOUBLE', 'DECIMAL')
            OR CAST(JSON_UNQUOTE(JSON_EXTRACT(question, '$.points')) AS DOUBLE) <= 0
            OR NOT (JSON_TYPE(options) <=> 'OBJECT') OR JSON_LENGTH(options) < 2
            OR NOT (JSON_TYPE(solution) <=> 'STRING')
            OR NOT JSON_CONTAINS_PATH(options, 'one', CONCAT('$.', JSON_QUOTE(JSON_UNQUOTE(solution)))) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Each question needs an ID, prompt, topic, positive points and a valid answer';
        END IF;

        SET option_no = 0;
        WHILE option_no < JSON_LENGTH(options) DO
            SET option_id = JSON_UNQUOTE(JSON_EXTRACT(JSON_KEYS(options), CONCAT('$[', option_no, ']')));
            SET option_label = JSON_EXTRACT(options, CONCAT('$.', JSON_QUOTE(option_id)));
            IF TRIM(option_id) = '' OR JSON_TYPE(option_label) <> 'STRING'
                OR TRIM(JSON_UNQUOTE(option_label)) = '' THEN
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Every option needs a nonempty ID and label';
            END IF;
            SET option_no = option_no + 1;
        END WHILE;
        SET seen = JSON_SET(seen, CONCAT('$.', JSON_QUOTE(question_id)), TRUE);
        SET question_no = question_no + 1;
    END WHILE;
END$$

CREATE TRIGGER exam_versions_validate_insert BEFORE INSERT ON exam_versions
FOR EACH ROW
BEGIN
    IF NEW.approved_at IS NOT NULL THEN
        CALL validate_approved_exam(NEW.exam_id, NEW.approved_by, NEW.questions, NEW.answer_key);
    END IF;
END$$

CREATE TRIGGER exam_versions_validate_update BEFORE UPDATE ON exam_versions
FOR EACH ROW
BEGIN
    IF OLD.approved_at IS NOT NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'An approved exam version is immutable';
    END IF;
    IF NEW.approved_at IS NOT NULL THEN
        CALL validate_approved_exam(NEW.exam_id, NEW.approved_by, NEW.questions, NEW.answer_key);
    END IF;
END$$

CREATE TRIGGER exam_versions_validate_delete BEFORE DELETE ON exam_versions
FOR EACH ROW
BEGIN
    IF OLD.approved_at IS NOT NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'An approved exam version is immutable';
    END IF;
END$$

CREATE TRIGGER assignments_validate_insert BEFORE INSERT ON assignments
FOR EACH ROW
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM exam_versions v
        JOIN exams e ON e.id = v.exam_id
        JOIN classrooms c ON c.id = NEW.classroom_id
        JOIN users u ON u.id = NEW.assigned_by AND u.role = 'teacher'
        WHERE v.id = NEW.exam_version_id AND v.approved_at IS NOT NULL
            AND e.owner_teacher_id = NEW.assigned_by AND c.teacher_id = NEW.assigned_by
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'An assignment needs an approved version owned by the class teacher';
    END IF;
END$$

CREATE TRIGGER assignments_validate_update BEFORE UPDATE ON assignments
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'An issued assignment is immutable';
END$$

CREATE PROCEDURE validate_attempt_answers(IN assignment BIGINT, IN saved_answers JSON)
BEGIN
    DECLARE question_set JSON;
    DECLARE question_id TEXT;
    DECLARE selection JSON;
    DECLARE answer_no INT DEFAULT 0;

    SELECT v.questions INTO question_set
    FROM assignments a JOIN exam_versions v ON v.id = a.exam_version_id
    WHERE a.id = assignment;

    WHILE answer_no < JSON_LENGTH(saved_answers) DO
        SET question_id = JSON_UNQUOTE(JSON_EXTRACT(JSON_KEYS(saved_answers), CONCAT('$[', answer_no, ']')));
        SET selection = JSON_EXTRACT(saved_answers, CONCAT('$.', JSON_QUOTE(question_id)));
        IF JSON_TYPE(selection) <> 'STRING' OR NOT EXISTS (
            SELECT 1
            FROM JSON_TABLE(question_set, '$[*]' COLUMNS (position_no FOR ORDINALITY)) AS q
            WHERE CAST(JSON_UNQUOTE(JSON_EXTRACT(question_set, CONCAT('$[', q.position_no - 1, '].id'))) AS BINARY) = CAST(question_id AS BINARY)
                AND JSON_CONTAINS_PATH(
                    JSON_EXTRACT(question_set, CONCAT('$[', q.position_no - 1, '].options')),
                    'one', CONCAT('$.', JSON_QUOTE(JSON_UNQUOTE(selection)))
                )
        ) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'An answer must select an option in the issued exam version';
        END IF;
        SET answer_no = answer_no + 1;
    END WHILE;
END$$

CREATE TRIGGER attempts_validate_insert BEFORE INSERT ON attempts
FOR EACH ROW
BEGIN
    IF NEW.status IN ('submitted', 'timed_out') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Start an attempt before submitting';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM users WHERE id = NEW.student_id AND role = 'student') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'An attempt requires a student account';
    END IF;
    CALL validate_attempt_answers(NEW.assignment_id, NEW.answers);
END$$

CREATE TRIGGER attempts_validate_update BEFORE UPDATE ON attempts
FOR EACH ROW
BEGIN
    IF OLD.status IN ('submitted', 'timed_out') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A submitted attempt is immutable';
    END IF;
    IF NEW.id <> OLD.id OR NEW.assignment_id <> OLD.assignment_id
        OR NEW.classroom_id <> OLD.classroom_id OR NEW.student_id <> OLD.student_id
        OR (OLD.started_at IS NOT NULL
            AND (NOT (NEW.started_at <=> OLD.started_at) OR NOT (NEW.deadline_at <=> OLD.deadline_at))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Attempt identity and started timing are fixed';
    END IF;
    IF (OLD.status = 'in_progress' AND NEW.status = 'awaiting_permission')
        OR (OLD.status = 'awaiting_permission' AND NEW.status IN ('submitted', 'timed_out')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid attempt transition';
    END IF;
    IF NEW.save_revision < OLD.save_revision
        OR (NOT (NEW.answers <=> OLD.answers) AND NEW.save_revision <= OLD.save_revision) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Answers require a newer revision';
    END IF;
    IF NOT (NEW.answers <=> OLD.answers) THEN
        CALL validate_attempt_answers(NEW.assignment_id, NEW.answers);
    END IF;
END$$

CREATE TRIGGER attempt_results_validate_insert BEFORE INSERT ON attempt_results
FOR EACH ROW
BEGIN
    IF NOT EXISTS (SELECT 1 FROM attempts WHERE id = NEW.attempt_id AND status IN ('submitted', 'timed_out')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Only a finalized attempt can have a result';
    END IF;
END$$

CREATE TRIGGER attempt_results_validate_update BEFORE UPDATE ON attempt_results
FOR EACH ROW
BEGIN
    IF NEW.attempt_id <> OLD.attempt_id OR (OLD.grading_status = 'ready' AND (
        NEW.grading_status <> OLD.grading_status OR NOT (NEW.score <=> OLD.score)
        OR NOT (NEW.correct_count <=> OLD.correct_count) OR NOT (NEW.incorrect_count <=> OLD.incorrect_count)
        OR NOT (NEW.blank_count <=> OLD.blank_count) OR NOT (NEW.item_results <=> OLD.item_results)
        OR NOT (NEW.graded_at <=> OLD.graded_at)
    )) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A completed grade is immutable';
    END IF;
END$$

CREATE TRIGGER proctor_events_validate_insert BEFORE INSERT ON proctor_events
FOR EACH ROW
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM attempts t JOIN assignments a ON a.id = t.assignment_id
        WHERE t.id = NEW.attempt_id AND a.mode = 'exam'
            AND IF(NEW.event_type IN ('tab_hidden', 'tab_visible'), a.monitor_tab, a.recording_required)
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'This assignment does not enable that type of monitoring';
    END IF;
END$$

DELIMITER ;
