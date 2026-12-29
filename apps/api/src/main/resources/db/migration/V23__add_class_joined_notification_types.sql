ALTER TABLE notifications
    DROP CHECK notifications_chk_2;

ALTER TABLE notifications
    ADD CONSTRAINT notifications_type_check CHECK (type IN (
        'ASSIGNMENT_CREATED',
        'RESULTS_READY',
        'DEADLINE_REMINDER',
        'AI_GRADING_READY',
        'CLASS_JOINED',
        'STUDENT_JOINED_CLASS'
    ));
