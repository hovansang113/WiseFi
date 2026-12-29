-- Finalization stores the submitted writing under the reserved "__writing" key
-- of attempts.answers (see AttemptFinalizationService). The answer validator must
-- not treat it as a question of the issued exam version.
DROP PROCEDURE validate_attempt_answers;

DELIMITER $$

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
        IF question_id <> '__writing' THEN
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
        END IF;
        SET answer_no = answer_no + 1;
    END WHILE;
END$$

DELIMITER ;
