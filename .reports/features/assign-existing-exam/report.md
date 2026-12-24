# Assign an Existing Exam to Classes

- Type: feature
- Scope: Full-stack
- Branch: `feature/assign-existing-exam`
- Slug: `assign-existing-exam`
- Date: 2026-12-24
- Status: Partial (API verification blocked by network access)

## 1. Requirement

Allow a teacher to assign a saved, approved exam to one or more classes and have enrolled students see it on their dashboard.

## 2. Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| 1 | Assign only a saved, approved exam owned by the teacher | Done | Teacher-only route and ownership/approval checks. |
| 2 | Create one assignment per selected owned class | Done | Validates all selected classes before transactional writes. |
| 3 | Configure Exam/Practice modes and monitoring | Done | Exam duration is required; Practice forces monitoring off. Student app gates monitoring based on saved assignment flags. |
| 4 | Optional future due date and one supported rubric code | Done | Persisted through V7 migration. |
| 5 | Make assigned exams visible to students in selected classes | Done by code path | Student dashboard and class detail query assignments through membership. Requires the API server to run V7 and the student dashboard to reload. |
| 6 | Show assignment success notification | Done | Dismissible toast auto-hides after six seconds. |
| 7 | Verify affected API integration test | Blocked | Gradle wrapper could not download Gradle because outbound network access was denied. |

## 3. Implementation Summary

- Restored the authenticated teacher assignment endpoint and transactional service.
- Persisted a row per selected class with mode, duration, monitoring, due date, and rubric code.
- Restored Flyway V7 and updated the student join integration test schema.
- Student dashboard projections now include deadline and monitoring flags; student exam monitoring follows each assignment's saved settings.
- Replaced mock success with an API-backed success toast.
- Restyled the assignment dialog with clearer mode cards, Exam settings, selected-class count, select-all control, and responsive settings columns. Kept the saved-exam action aligned with its row.

## 4. Verification

- `npm run build` in `apps/web-teacher`: passed after the assignment UI restyle.
- `npm run build` in `apps/web-student`: passed.
- `git diff --check`: passed.
- `apps/api/gradlew.bat test --tests "com.wisefi.api.class_management.StudentJoinClassIntegrationTests"`: blocked before test execution while downloading Gradle 9.9.4 (`Permission denied: getsockopt`).
- Reviewer: one finding about student monitoring flags was addressed by exposing both flags in the dashboard response and gating each monitor in the student app.

## 5. Evidence

- Detailed acceptance and verification evidence: [evidence.md](evidence.md).
- Screenshot-based browser verification is still pending.

## 6. Open Issues / Follow-ups

- Restart the API so Flyway applies V7, then refresh the student dashboard after assigning.
- Backend compilation and integration tests remain unverified until Gradle 9.9.4 is available locally or network access is allowed.
- Existing uncommitted proctoring hook/report were preserved and not edited.