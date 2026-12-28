# Exam monitoring and per-student teacher review

## Scope

Complete the exam pre-check and monitoring flows against assignment-level camera, tab/focus, and fullscreen settings. Give teachers a roster dashboard and a student-filtered event timeline for one assignment.

## API contract

- `GET /api/teacher/assignments/{assignmentId}/proctoring/students` returns the enrolled class roster, attempt status, camera status, anomaly count, and latest event time. Students without an attempt remain present with null attempt fields.
- `GET /api/teacher/assignments/{assignmentId}/proctor-events` accepts optional `studentId` in addition to existing event/time filters and pagination.
- Both endpoints require teacher ownership of the assignment and disable caching.
- Events are attached to `attemptId`; the attempt uniquely links assignment and student. There is no separate submission identifier in this schema.

## Monitoring behavior

- Camera consent, camera permission, and face readiness are required only if the assignment enables camera monitoring.
- Camera pre-check verifies that both eye contours are present and both eyes are open in a short series of samples; normal blinking during the exam is ignored.
- During an exam, sustained closed eyes or unavailable eye landmarks are logged after the configured threshold, with a recovery event when detected again.
- Eye events are review signals; they do not independently pause the attempt.
- Fullscreen entry and resume lock are required only if the assignment enables fullscreen monitoring.
- Tab-hidden/visible events, window focus-lost/returned events, and fullscreen-exited/entered events record observed time; return events contain elapsed duration when the browser session observes both transitions.
- Window focus loss is debounced to reduce duplicate signals when a tab switch also fires `visibilitychange`.
- Browser APIs do not reveal the name of an external application or reliably detect split-screen. The policy screen describes those limits.
- Teacher status polling runs every five seconds while the review page is open.
- Camera video is not recorded. Existing multiple-face behavior stores still-image evidence, as previously requested.

## Non-goals and limits

- Detecting which external application is open, reliably classifying split-screen, or capturing screen contents.
- WebSocket push updates; status is near-real-time through polling.
- Changing evidence retention policy or object storage configuration.
