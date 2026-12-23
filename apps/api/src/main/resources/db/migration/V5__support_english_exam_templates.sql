ALTER TABLE exam_versions
    ADD COLUMN exam_layout JSON CHECK (exam_layout IS NULL OR JSON_TYPE(exam_layout) = 'OBJECT'),
    ADD COLUMN answer_explanations JSON CHECK (answer_explanations IS NULL OR JSON_TYPE(answer_explanations) = 'OBJECT');

DROP PROCEDURE validate_approved_exam;
DROP PROCEDURE validate_attempt_answers;

DELIMITER $$

CREATE PROCEDURE validate_approved_exam(
    IN exam BIGINT, IN approver BIGINT, IN question_set JSON, IN answers JSON
)
BEGIN
    DECLARE question_count INT;
    DECLARE question_no INT DEFAULT 0;
    DECLARE question JSON;
    DECLARE question_id TEXT;
    DECLARE question_type VARCHAR(32);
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
        SET question_type = COALESCE(JSON_UNQUOTE(JSON_EXTRACT(question, '$.type')), 'MULTIPLE_CHOICE');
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
            OR NOT (JSON_TYPE(solution) <=> 'STRING')
            OR TRIM(JSON_UNQUOTE(solution)) = '' THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Each question needs an ID, prompt, topic, positive points and a valid answer';
        END IF;

        IF question_type IN ('MULTIPLE_CHOICE', 'TRUE_FALSE') THEN
            IF NOT (JSON_TYPE(options) <=> 'OBJECT') OR JSON_LENGTH(options) < 2
                OR NOT JSON_CONTAINS_PATH(options, 'one', CONCAT('$.', JSON_QUOTE(JSON_UNQUOTE(solution))))
                OR (question_type = 'TRUE_FALSE'
                    AND (JSON_LENGTH(options) <> 2 OR NOT JSON_CONTAINS_PATH(options, 'all', '$.T', '$.F'))) THEN
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A choice answer must select a valid option';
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
        ELSEIF question_type IN ('WORD_FORM', 'WORD_ORDER', 'SENTENCE_REWRITE', 'ESSAY') THEN
            IF NOT (JSON_TYPE(options) <=> 'OBJECT') OR JSON_LENGTH(options) <> 0
                OR CHAR_LENGTH(JSON_UNQUOTE(solution)) > 3000 THEN
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A written question needs a model answer and no options';
            END IF;
        ELSE
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Unsupported question type';
        END IF;

        SET seen = JSON_SET(seen, CONCAT('$.', JSON_QUOTE(question_id)), TRUE);
        SET question_no = question_no + 1;
    END WHILE;
END$$

CREATE PROCEDURE validate_attempt_answers(IN assignment BIGINT, IN saved_answers JSON)
BEGIN
    DECLARE question_set JSON;
    DECLARE question_id TEXT;
    DECLARE issued_question JSON;
    DECLARE question_type VARCHAR(32);
    DECLARE selection JSON;
    DECLARE answer_no INT DEFAULT 0;

    SELECT v.questions INTO question_set
    FROM assignments a JOIN exam_versions v ON v.id = a.exam_version_id
    WHERE a.id = assignment;

    WHILE answer_no < JSON_LENGTH(saved_answers) DO
        SET question_id = JSON_UNQUOTE(JSON_EXTRACT(JSON_KEYS(saved_answers), CONCAT('$[', answer_no, ']')));
        SET selection = JSON_EXTRACT(saved_answers, CONCAT('$.', JSON_QUOTE(question_id)));
        SET issued_question = (
            SELECT JSON_EXTRACT(question_set, CONCAT('$[', q.position_no - 1, ']'))
            FROM JSON_TABLE(question_set, '$[*]' COLUMNS (position_no FOR ORDINALITY)) AS q
            WHERE CAST(JSON_UNQUOTE(JSON_EXTRACT(question_set, CONCAT('$[', q.position_no - 1, '].id'))) AS BINARY)
                = CAST(question_id AS BINARY)
            LIMIT 1
        );
        SET question_type = COALESCE(JSON_UNQUOTE(JSON_EXTRACT(issued_question, '$.type')), 'MULTIPLE_CHOICE');
        IF issued_question IS NULL OR NOT (JSON_TYPE(selection) <=> 'STRING')
            OR CASE
                WHEN question_type IN ('MULTIPLE_CHOICE', 'TRUE_FALSE') THEN
                    NOT COALESCE(JSON_CONTAINS_PATH(JSON_EXTRACT(issued_question, '$.options'),
                        'one', CONCAT('$.', JSON_QUOTE(JSON_UNQUOTE(selection)))), FALSE)
                WHEN question_type IN ('WORD_FORM', 'WORD_ORDER', 'SENTENCE_REWRITE', 'ESSAY') THEN
                    CHAR_LENGTH(TRIM(JSON_UNQUOTE(selection))) NOT BETWEEN 1 AND 3000
                ELSE TRUE
            END THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Answer does not match a question in the issued exam version';
        END IF;
        SET answer_no = answer_no + 1;
    END WHILE;
END$$

DELIMITER ;
