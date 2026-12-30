# Bulk Text Submissions and Post-Release Score Edits

## Scope

Teachers can add text submissions to an existing assigned task in a batch. The teacher uploads `.txt`, `.docx`, or `.csv` files, maps each submission to a student in the class, and sees server-validated word counts against assignment limits before confirming. Confirmed items must reuse the established submission and grading lifecycle: persist a finalized submission, anonymize PII before AI dispatch, and expose the result as **Pending Review** after AI scoring finishes.

Teachers can correct component scores and student-visible comments after results have been released. The correction flow is explicit, requires a reason, uses the existing versioned review workspace, preserves the released `sent` status, records an audit trail including reason and timestamp, and notifies the affected student after a successful change.

## API and data contract

- Upload validation is server-authoritative. The API accepts the assignment/class, file payloads, and student mapping; returns per-file parse status, normalized word count, applicable min/max, validation error, and eligible-to-confirm status.
- CSV rows use `studentId` and `text` columns. `.txt` and `.docx` files use the student selected in the teacher dialog. The server rejects unknown students, duplicate targets, and students who already have a submission.
- Text import supports exam tasks with no structured questions or one essay question. Mixed objective and essay tasks are rejected because the upload contains one essay response and cannot safely fill objective answers.
- The existing API has a PII-safe grading gateway and an anonymized grading queue. Bulk accepted entries should create attempt/result records that the existing queue worker can process; do not introduce a parallel AI path.
- Existing release correction endpoint is `PUT /api/teacher/classes/{classId}/assignments/{assignmentId}/submissions/{attemptId}/workspace/correction`; its request currently has no correction reason. Add a required reason in the contract and persist it with correction audit records.
- Current `submission_review_audit` stores attempt, teacher, revision, target, before/after JSON, and changed time. A schema change or equivalent durable audit field is needed to store the required reason.
- The current notification infrastructure uses persisted student notifications. Add a correction event/type and create it in the same transaction as the correction (or an equivalent reliable outbox flow) so failed correction writes cannot notify students.
- Assignment/task ownership must be checked server-side for upload and correction. Student-facing result reads stay scoped to the authenticated student.

## Edge cases

- Enforce configured min and max word counts; if limits are absent, accept any non-empty parseable text unless existing assignment rules impose another constraint.
- Reject unsupported extension, invalid/empty text, malformed CSV, `.docx` parsing failure, mapping to a student outside the class, duplicate mapping, and text over configured max.
- Accept a maximum of 100 files per batch, 5 MB per file, and 50 MB total per batch.
- Batch confirmation should be atomic or clearly report item-level partial success. Retries must not create duplicate attempts for the same assignment/student/file operation.
- Editing validates all submitted component IDs and score bounds, enforces workspace revision to prevent stale overwrites, and requires a nonblank bounded reason.
- Notify only after a persisted score/comment change; handle notification retry without producing duplicates.
- Preserve `sent` and student visibility after correction; do not route corrections through normal pre-release review save.

## Non-goals

- Changing the existing AI grading model, score rubric, or PII anonymization policy.
- Creating new assignments as part of upload.
- Releasing newly uploaded results automatically; they follow the existing teacher review process.

## Existing implementation notes

- Teacher assignment submission list and review screen live in `apps/web-teacher/src/features/submissions`.
- `ReviewWorkspaceService.correctAfterRelease` already offers a separate correction path, requires complete valid scores, writes before/after audit entries, and preserves `sent`.
- Existing audit rows do not include a reason; correction requests do not include one either.
- Existing submission/attempt and grading infrastructure is under `apps/api/src/main/java/com/wisefi/api/submission`, `attempt`, and `grading`.
- Existing student notifications are persisted and exposed through the notification feed.

## Acceptance criteria

See [acceptance criteria](../../.reports/features/bulk-text-submissions-score-edits/acceptance-criteria.md).
