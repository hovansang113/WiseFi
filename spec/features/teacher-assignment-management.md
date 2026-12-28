# Teacher Management of Issued Assignments

## Scope

Teachers can update exam monitoring flags or withdraw/reactivate an assignment from the class detail page, but only before any student has started an attempt. Withdrawn assignments are hidden from students without a started attempt. Existing started attempts and their history remain readable and writable according to the existing attempt rules.

## Acceptance criteria

| ID | Given | When | Then |
|---|---|---|---|
| AC-1 | A teacher owns an issued Exam assignment with no started attempts | The teacher changes camera, fullscreen, or tab monitoring | The assignment policy is saved and the student pre-exam flow receives the new settings |
| AC-2 | A teacher owns an issued assignment with no started attempts | The teacher withdraws it | The assignment is marked inactive, hidden from students who have not started it, and cannot be opened or used to create a new attempt |
| AC-3 | An assignment is withdrawn and has no started attempts | The teacher reactivates it | The same assignment becomes visible and available to enrolled students again |
| AC-4 | An assignment has at least one attempt with `started_at` | The teacher tries to change monitoring or active state | API and database reject the change; the teacher UI explains the assignment is locked |
| AC-5 | A student already has a started attempt | The assignment is withdrawn by an administrative/database action | The existing attempt remains available; the system does not delete its work, events, or evidence |
| AC-6 | A user is not the assignment's teacher | They call the management endpoint | The API does not expose or change the assignment |

## Policy

- Assignment content, class, duration, deadline, rubric, and exam version remain immutable after issue.
- Only monitoring flags and active/inactive state can be changed before a student starts.
- Withdrawal is soft: preserve the assignment row and related history. This screen permits withdrawal only before any attempt starts.

## API

- `PUT /api/teacher/exams/assignments/{assignmentId}/management`
- Request fields: `monitorTab`, `monitorCamera`, `monitorFullscreen`, `active`.
- Returns `204 No Content`; returns `404` for an assignment not owned by the teacher, `400` for incompatible Practice monitoring, and `409` after an attempt starts.
