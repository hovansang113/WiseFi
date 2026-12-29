-- Recover legacy writing only where the draft predates submission. Never infer
-- the historical original from a draft edited after the submission timestamp.
UPDATE attempts a
JOIN assignments assignment ON assignment.id = a.assignment_id
JOIN exam_versions ev ON ev.id = assignment.exam_version_id
JOIN writing_drafts d ON d.assignment_id = a.assignment_id AND d.student_id = a.student_id
SET a.answers = JSON_SET(a.answers, '$.__writing', d.content)
WHERE a.status IN ('submitted', 'timed_out')
  AND JSON_LENGTH(ev.questions) = 0
  AND JSON_CONTAINS_PATH(a.answers, 'one', '$.__writing') = 0
  AND d.updated_at <= a.submitted_at;
