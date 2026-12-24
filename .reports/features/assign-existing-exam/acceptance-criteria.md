# WF-06 — Assign an Existing Exam

## Scope

From the teacher `/exams` page, assign an approved saved exam version to one or more classes owned by the teacher. Persist one assignment per class and expose it to enrolled students through the existing dashboard API. Use the current rubric codes (`general`, `knowledge`, `skills`) without introducing editable rubric infrastructure.

## Acceptance criteria

1. Only approved exam versions owned by the authenticated teacher can be assigned.
2. Teacher selects one or more owned, active classes. The server creates one assignment per class, all-or-nothing. Empty, duplicate, foreign, or archived class selections are rejected.
3. Exam mode requires a positive duration from 1 to 600 minutes. Tab monitoring and camera recording are optional independent settings.
4. Practice mode has no duration and stores both monitoring flags as false.
5. Due date is optional, must be in the future when supplied, and is returned in student dashboard/class detail assignment data.
6. Each assignment stores exactly one supported rubric code: `general`, `knowledge`, or `skills`.
7. Enrolled students in selected classes see the assigned exam after dashboard data reloads; students outside those classes do not.
8. Reassigning the same exam version to the same class is rejected without partial writes.
9. Successful assignment shows a dismissible confirmation toast.

## API

`POST /api/teacher/exams/versions/{id}/assignments`

```json
{
  "classroomIds": [12, 18],
  "mode": "EXAM",
  "durationMinutes": 60,
  "monitorTab": true,
  "recordingRequired": false,
  "dueAt": "2027-01-15T10:00:00Z",
  "rubric": "GENERAL"
}
```

For `PRACTICE`, `durationMinutes` must be null and both monitoring options must be false or omitted.