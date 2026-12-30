# SCRUM-29 — Branch Delivery Report: Verified Score and Feedback Release

- Type: feature
- Scope: Full-stack
- Branch: `feature/SCRUM-29-verified-score-feedback-release`
- Base: `origin/main` at `abb135a`
- Slug: `verified-score-feedback-release`
- Date: 2026-12-29
- Status: Done

This is the canonical delivery report for the current SCRUM-29 branch. The matching specification and acceptance criteria are linked from this report and use the same `verified-score-feedback-release` slug.

## 1. Requirement

Require teacher verification of every component score and AI feedback item before releasing an exam result. Block incomplete individual releases with a message and focus on the first incomplete item. Batch release only fully verified submissions and report skipped submissions. Released results stay visible and cannot be returned to an unreleased state. Teachers can make audited post-release score or feedback corrections while retaining Released status. Use synthetic test-only data for verification cases.

## 2. Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| AC1 | Block incomplete single release and focus the first incomplete item | Done | Server returns the first incomplete component/feedback item; teacher UI displays the message and scrolls/focuses it. |
| AC2 | Release fully verified submission immediately | Done | Explicit score and empty-feedback confirmations are required; persisted status remains `sent`. |
| AC3 | Release only verified submissions in a batch | Done | Incomplete, AI-processing, and missing-result submissions count as skipped; released submissions are left alone. |
| AC4 | Results are immediately visible to the owning student | Done | Student result visibility continues to use the released `sent` status and published score/feedback. |
| AC5 | Do not un-release a result | Done | Normal review saves reject released rows; repeated release is idempotent. |
| AC6 | Allow audited post-release corrections | Done | Teacher-only correction route updates score/feedback, writes audit entries, and preserves `sent`; incomplete scores are rejected. |
| AC7 | Add synthetic fixtures for verification tests | Done | Test-only fixture covers missing/unconfirmed scores, pending AI feedback, empty feedback, verified submission with proctor alert, and mixed batch states. |

## 3. Implementation Summary

- Added explicit per-component score confirmation and empty-feedback confirmation to the review workspace JSON contract.
- Added server-side release verification and structured first-incomplete item responses.
- Updated single and batch release to use the same verification gate; batch results include released and skipped counts.
- Added a post-release correction endpoint with audit logging while keeping the result released.
- Updated teacher review and assignment submission screens for verification, release status, batch warnings, and corrections.
- Added deterministic synthetic test fixtures; no production seed data or schema migration was added.

## 4. File Changes

| Status | File | Description |
|--------|------|-------------|
| Modified | `apps/api/src/main/java/com/wisefi/api/attempt/entity/AttemptResultEntity.java` | Correction of a published score while preserving released state. |
| Modified | `apps/api/src/main/java/com/wisefi/api/attempt/repository/AttemptRepository.java` | Lists submitted attempts for batch verification. |
| Modified | `apps/api/src/main/java/com/wisefi/api/submission/controller/ReviewWorkspaceController.java` | Adds teacher correction endpoint. |
| Modified | `apps/api/src/main/java/com/wisefi/api/submission/controller/TeacherSubmissionController.java` | Returns single-release verification and batch skipped counts. |
| Modified | `apps/api/src/main/java/com/wisefi/api/submission/dto/request/SaveReviewWorkspaceRequest.java` | Accepts explicit score and feedback confirmations. |
| Modified | `apps/api/src/main/java/com/wisefi/api/submission/dto/response/ReviewWorkspace.java` | Exposes confirmation state for review UI. |
| Modified | `apps/api/src/main/java/com/wisefi/api/submission/service/ReviewWorkspaceService.java` | Enforces verification, audited updates, and post-release correction rules. |
| Modified | `apps/api/src/main/java/com/wisefi/api/submission/service/TeacherExamReviewService.java` | Applies verification to single and batch release. |
| Modified | `apps/api/src/main/java/com/wisefi/api/submission/service/TeacherSubmissionService.java` | Keeps batch release available while submissions remain unreleased. |
| Modified | `apps/api/src/test/java/com/wisefi/api/submission/service/ReviewWorkspaceServiceTests.java` | Tests score/feedback gates, alerts, and post-release correction. |
| Modified | `apps/api/src/test/java/com/wisefi/api/submission/service/TeacherSubmissionServiceTests.java` | Tests batch release availability. |
| Modified | `apps/api/src/test/java/com/wisefi/api/writing/ExamSubmissionIntegrationTests.java` | Uses explicit component and feedback confirmation fixtures; verifies result visibility and audit counts. |
| Modified | `apps/api/src/test/java/com/wisefi/api/notification/NotificationFlowIntegrationTests.java` | Uses explicit verification state before asserting release notifications. |
| Added | `apps/api/src/test/java/com/wisefi/api/submission/service/TeacherExamReviewServiceTests.java` | Tests single and mixed batch release. |
| Added | `apps/api/src/test/java/com/wisefi/api/submission/service/VerifiedReleaseFixtures.java` | Synthetic review states used only by tests. |
| Modified | `apps/web-teacher/src/app/api/teacher-request.js` | Preserves first-incomplete release error details. |
| Modified | `apps/web-teacher/src/features/submissions/api/submissions-api.js` | Adds correction and release API calls. |
| Modified | `apps/web-teacher/src/features/submissions/pages/assignment-submissions-page.jsx` | Shows Release All Reviewed and skipped count. |
| Modified | `apps/web-teacher/src/features/submissions/pages/submission-review-page.jsx` | Adds confirmations, single release, focus behavior, and correction UI. |
| Modified | `spec/INDEX.md` | Adds the feature spec to the index. |
| Added | `spec/features/verified-score-feedback-release.md` | Documents the contract, decisions, test fixtures, and implementation scope. |
| Added | `.reports/features/verified-score-feedback-release/acceptance-criteria.md` | Given/When/Then acceptance criteria. |
| Added | `.reports/features/verified-score-feedback-release/report.md` | Feature delivery report. |

## 5. Review Results

- Verdict: Approve
- Findings by severity: Medium correction null-score finding was fixed. Corrections now reject incomplete component totals before audit or result mutation; a regression test confirms score and released status remain unchanged. No remaining findings.

## 6. Testing Results

### Unit/Build Tests

- Command: `.\gradlew.bat test --tests com.wisefi.api.submission.service.ReviewWorkspaceServiceTests --tests com.wisefi.api.submission.service.TeacherSubmissionServiceTests --tests com.wisefi.api.submission.service.TeacherExamReviewServiceTests` (from `apps/api`)
- Result: Passed, 18 tests, 0 failures.
- Command: `npm run build --prefix apps/web-teacher`
- Result: Passed. Vite reports the existing large JavaScript chunk warning.
- Command: `git diff --check`
- Result: Passed.
- Command: `.\gradlew.bat test` (from `apps/api`)
- Result: Passed, 188 tests, 0 failures, including the updated release visibility, notification, batch release, and workspace audit integration cases.

### API Tests

| Endpoint/behavior | Method | Expected | Actual | Result |
|---|---|---|---|---|
| Single release verification | Service/controller path | Reject incomplete submission and identify first incomplete item | Verified by targeted tests and UI error handling | Pass |
| Batch release | Service/controller path | Release verified items and count skipped work | Verified, including missing-result and AI-processing cases | Pass |
| Post-release correction | Review workspace correction path | Audit edits and preserve released status; reject incomplete score | Verified by targeted regression test | Pass |

## 7. Open Issues / Follow-ups

- No unresolved review findings or implementation blockers remain.
- Persisted status remains `sent` for compatibility; teacher-facing UI labels it **Released**.
- The branch is local; no commit or push was performed.
