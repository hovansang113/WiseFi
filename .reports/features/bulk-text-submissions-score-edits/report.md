# SCRUM-35 — Bulk Text Submissions and Post-Release Score Edits

- Type: feature
- Scope: Full-stack
- Branch: `feature/Scrum-35-bulk-text-submissions-score-edits`
- Slug: `bulk-text-submissions-score-edits`
- Date: 2026-12-30
- Status: Done

## 1. Requirement

Allow teachers to upload additional `.txt`, `.docx`, and `.csv` writing submissions for assigned tasks, validate word-count limits, map submissions to students, reuse the grading pipeline, edit released score components/comments with an audit reason and timestamp, and notify students after successful corrections.

## 2. Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| AC1 | Upload and map text files; validate configured word limits before accepting | Implemented | Supports writing-only exam tasks with no structured questions or a single essay question. CSV uses `studentId` and `text` headers. Invalid rows show an error. |
| AC2 | Save valid submissions into the existing grading pipeline | Implemented | Creates finalized attempts for new student/task pairs and hands them to the existing grading and feedback worker flow. |
| AC3 | Edit released component scores/comments and log reason/timestamp | Implemented | Correction reason is required and stored with each changed audit row; audit history is available from the review page. |
| AC4 | Notify student when a released result is updated | Implemented | Notification is created in the correction transaction and deduplicated by submission revision. |

## 3. Implementation Summary

- Added teacher endpoints for roster lookup, multipart validation, and upload confirmation.
- Extracts `.txt` text and `.docx` text with Apache POI; parses CSV rows with student ID and text columns.
- Applies task word limits server-side, rejects duplicate or already-submitted students, and caps a batch at 100 files, 5 MB per file, and 50 MB total.
- Imports accepted text as a finalized attempt and calls the existing automatic grading service so the grading worker can process PII-safe AI feedback.
- Requires a correction reason, writes it alongside changed score/comment audit rows, adds a read-only audit endpoint, and shows correction history in the teacher review screen.
- Adds a student `RESULT_UPDATED` notification with a revision-specific dedupe key.

## 4. File Changes

| Status | File | Description |
|---|---|---|
| Added | `apps/api/src/main/java/com/wisefi/api/submission/controller/AdditionalTextSubmissionController.java` | Teacher upload and roster endpoints. |
| Added | `apps/api/src/main/java/com/wisefi/api/submission/service/AdditionalTextSubmissionService.java` | File parsing, mapping, word validation, and grading handoff. |
| Added | `apps/api/src/main/java/com/wisefi/api/submission/dto/response/AdditionalTextSubmissionResponse.java` | Upload validation and result response. |
| Modified | `apps/api/src/main/java/com/wisefi/api/attempt/entity/AttemptEntity.java` | Factory for imported finalized submissions. |
| Modified | `apps/api/src/main/java/com/wisefi/api/submission/dto/request/SaveReviewWorkspaceRequest.java` | Correction reason field. |
| Modified | `apps/api/src/main/java/com/wisefi/api/submission/service/ReviewWorkspaceService.java` | Reasoned audit entries, no-op correction rejection, and notification call. |
| Modified | `apps/api/src/main/java/com/wisefi/api/submission/controller/ReviewWorkspaceController.java` | Audit history endpoint. |
| Added | `apps/api/src/main/java/com/wisefi/api/submission/dto/response/ReviewAuditResponse.java` | Audit history response. |
| Added | `apps/api/src/main/resources/db/migration/V28__add_review_audit_reason.sql` | Durable audit reason column. |
| Modified | `apps/api/src/main/resources/application.properties` | Configures request size for bulk uploads. |
| Modified | `apps/api/src/main/java/com/wisefi/api/notification/model/NotificationType.java` | Student result update notification type. |
| Modified | `apps/api/src/main/java/com/wisefi/api/notification/service/NotificationService.java` | Creates deduplicated result update notifications. |
| Modified | `apps/api/src/test/resources/writing-draft-test-schema.sql` | Adds the audit reason column to the test schema. |
| Modified | `apps/api/src/test/java/com/wisefi/api/submission/service/ReviewWorkspaceServiceTests.java` | Aligns review fixtures with the current essay component structure. |
| Modified | `apps/api/src/test/java/com/wisefi/api/submission/service/VerifiedReleaseFixtures.java` | Uses the current generated component IDs. |
| Added | `apps/web-teacher/src/features/submissions/components/additional-text-upload-dialog.jsx` | Upload, student mapping, validation preview, and confirmation dialog. |
| Modified | `apps/web-teacher/src/features/submissions/api/submissions-api.js` | Upload and audit API calls. |
| Modified | `apps/web-teacher/src/features/submissions/pages/assignment-submissions-page.jsx` | Adds upload entry point. |
| Modified | `apps/web-teacher/src/features/submissions/pages/submission-review-page.jsx` | Adds correction reason input and audit history view. |
| Modified | `apps/web-teacher/src/features/submissions/pages/submission-review-page.css` | Correction reason and audit history styling. |
| Modified | `packages/ui/src/lib/notification-presenter.js` | Registers the result update notification type. |
| Modified | `packages/ui/src/components/notification-bell-popover.jsx` | Styles the new student notification. |
| Modified | `spec/INDEX.md` | Links the feature specification. |
| Added | `spec/features/bulk-text-submissions-score-edits.md` | Documents scope and API contract. |
| Added | `.reports/features/bulk-text-submissions-score-edits/acceptance-criteria.md` | Acceptance criteria. |
| Added | `.reports/features/bulk-text-submissions-score-edits/report.md` | Delivery report. |

## 5. Review Results

- Verdict: Approved after fixes
- Findings addressed: Mixed essay/objective task import is rejected, unsupported task errors return HTTP 400, malformed CSV quoting is rejected, and upload count is capped at 100.
- No remaining blocking review findings were reported.

## 6. Verification Results

### Builds and checks

- `npm run build` from `apps/web-teacher`: passed. Vite reports its existing large-chunk warning.
- `git diff --check`: passed.
- API `gradlew.bat test --no-daemon` on the SCRUM-35 branch: passed, 191 tests, 0 failures, 0 errors, 0 skipped. Main and test sources compiled as part of the run.

## 7. Open Issues / Follow-ups

- Text uploads intentionally support only writing-only exam tasks (an empty structured question list or exactly one essay question); mixed objective tasks and tasks with multiple essay questions are rejected to avoid incomplete answer mapping.
- The branch is local. No commit or push was performed.
