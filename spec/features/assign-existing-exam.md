# Assign an Existing Exam

## Goal

Let teachers assign an approved saved exam to one or more of their own classes from `/exams`.

## Acceptance criteria

1. A teacher can open an assignment form for an approved saved exam. Draft exams cannot be assigned.
2. A teacher selects one or more owned, active classes. The server creates one assignment per selected class; empty, duplicate, foreign, or archived class selections are rejected without partial writes.
3. Exam mode requires a duration from 1 to 600 minutes. Tab monitoring and camera recording are optional independent settings.
4. Practice mode has no duration and stores monitoring and recording as disabled.
5. A due date is optional. When supplied, it must be in the future and is returned in student assignment data.
6. Exactly one rubric is attached to each assignment. The available rubric keys are `general`, `knowledge`, and `skills`.
7. Assignments are visible to enrolled students in the selected classes. Students outside those classes do not receive them.
8. Assigning the same exam to a class more than once is rejected, including when a request is retried.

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

For `PRACTICE`, `durationMinutes` must be null and both monitoring options must be false or omitted. A successful response contains one assignment per class.

## Scope notes

- Existing exam authoring and approval remain unchanged.
- Rubrics use the three existing classroom rubric keys. This feature links one key to each assignment; it does not add editable rubric criteria.
- Existing student assignment cards display the optional due date. Attempt submission behavior is outside this change.
