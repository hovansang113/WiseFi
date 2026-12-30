# Teacher Management of Issued Assignments — Acceptance Criteria

## Scope

Allow the teacher to correct exam monitoring requirements or withdraw/reactivate an issued assignment before a student starts. Attempts and assignment history must remain protected.

| ID | Given | When | Then |
|---|---|---|---|
| AC-1 | The teacher owns an issued Exam assignment and no student has started an attempt | They change camera, fullscreen, or tab monitoring | The new policy is saved and returned to student pre-exam data |
| AC-2 | The teacher owns an assignment with no started attempts | They withdraw it | It is marked inactive, hidden from students who have not started, and cannot be used to start a new attempt |
| AC-3 | An assignment is inactive with no started attempts | The teacher reactivates it | The same assignment becomes available to enrolled students |
| AC-4 | At least one attempt has `started_at` | The teacher changes monitoring or active state | API and DB reject the mutation and the UI explains the lock |
| AC-5 | A student has a started attempt | Assignment is inactive | Existing attempt work, events, and evidence are preserved and remain accessible |
| AC-6 | Caller is not the assignment's teacher | They call the management API | No assignment details are exposed and no mutation occurs |

## Decision

- Content, exam version, duration, due date, rubric, and classroom remain immutable.
- Monitoring flags and active state can only change before any student starts.
- Withdrawal is soft and retains records. The teacher UI blocks withdrawal after the first started attempt.
