# SCRUM-35 — Bulk Text Submissions and Post-Release Score Edits

## AC1 — Upload additional text submissions and validate limits

**Given** a teacher owns an assigned task with enrolled students
**When** the teacher selects **Upload Additional Text Submissions**, uploads `.txt`, `.docx`, or `.csv` files, and maps each submission to a student
**Then** the system extracts text, calculates word count using the assignment's configured limits, and reports valid and invalid rows before confirmation
**And** files with unsupported format, empty/unreadable content, missing/ambiguous student mapping, duplicate student mapping within the batch, or a word count outside the allowed range cannot be confirmed
**And** no submission is persisted for invalid rows.

## AC2 — Queue confirmed valid submissions

**Given** the teacher has confirmed a batch with valid student mappings and word counts
**When** the teacher saves the batch
**Then** each accepted submission is persisted against the assigned task and mapped student
**And** each enters the existing grading workflow: PII anonymization before AI dispatch, AI scoring, then `pending_review` after grading completes
**And** the response identifies accepted and rejected items without silently losing a file
**And** a partial failure does not create duplicate submissions when the teacher retries.

## AC3 — Correct scores and comments after release

**Given** an authorized teacher opens a submission whose result has been released (`sent`)
**When** the teacher selects **Edit Scores**, changes one or more editable component scores and/or comments, provides a reason, and saves
**Then** the server validates score values against each component's maximum and the current workspace version
**And** it records every changed value, the correction reason, teacher identity, revision, and timestamp in the audit trail
**And** the result remains released and the student's visible result reflects the saved correction.

## AC4 — Notify student of a correction

**Given** a post-release correction is successfully saved
**When** the correction transaction completes
**Then** a notification is created for the student associated with the submission identifying that their result was updated
**And** the notification is not sent for failed, rejected, or no-op correction saves.

## Cross-cutting cases

- Only the owning teacher may upload to an assignment or edit its released submissions; student access remains scoped to the student's own result.
- Validate both file extension/content parsing and server-side word counts; do not trust browser-reported counts.
- Enforce assignment min/max when configured; do not invent a default limit where the assignment has none.
- Reject malformed CSV mappings, unknown student identifiers/names, duplicate student targets, and files that cannot be parsed. Return actionable per-item errors.
- The submission pipeline must not send raw student PII to the AI provider; reuse the existing PII-safe grading gateway.
- Corrections use optimistic workspace versioning, preserve release state, and are audited atomically with workspace/result updates.
- A correction notification must target the owning student and avoid duplicate notices on retry.

## Confirmed decisions

- Supported file extensions: `.txt`, `.docx`, `.csv`.
- Additional uploads apply to an already assigned task and are mapped to existing students in its class.
- Post-release edits require an explicit reason and produce an audit record and student notification.
