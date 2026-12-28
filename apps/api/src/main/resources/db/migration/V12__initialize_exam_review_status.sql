UPDATE attempt_results r
JOIN attempts t ON t.id = r.attempt_id
JOIN assignments a ON a.id = t.assignment_id
SET r.review_status = CASE WHEN a.mode = 'exam' THEN 'pending_review' ELSE 'sent' END,
    r.released_at = CASE WHEN a.mode = 'exam' THEN NULL ELSE r.graded_at END,
    r.ai_draft_score = CASE
        WHEN a.mode = 'exam' AND JSON_EXTRACT(r.item_results, '$.reviewCount') = 0 THEN r.score
        ELSE NULL
    END
WHERE r.grading_status = 'ready' AND r.review_status = 'ai_processing';
