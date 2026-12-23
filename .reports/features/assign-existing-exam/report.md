# Assign an Existing Exam to Classes

- Type: feature
- Scope: Full-stack
- Branch: `feature/proctoring-tab-monitor` (isolated branch creation was blocked by read-only `.git` metadata)
- Slug: `assign-existing-exam`
- Date: 2026-12-23
- Status: Partial

## 1. Requirement

Allow a teacher to assign an already created exam from `/exams` to one or more classes, with Exam/Practice settings, optional due date, and one valid rubric per assignment.

## 2. Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| 1 | Assign only saved, approved exams | Done | Backend checks exam ownership and approval; UI exposes the action for approved exams only. |
| 2 | Select one or more owned classes; create one assignment per class | Done | Class rows are locked in sorted order and all selected classes are validated before writes. |
| 3 | Exam requires a positive duration; monitoring options are optional | Done | Duration is constrained to 1–600 minutes. |
| 4 | Practice has no duration and no monitoring | Done | UI hides the controls; backend rejects incompatible values. |
| 5 | Optional due date is stored and visible to enrolled students | Done | Student dashboard assignment data includes `dueAt`. |
| 6 | Each assignment has exactly one valid rubric | Done | Selects one of the existing `general`, `knowledge`, or `skills` rubric keys. |
| 7 | Reject duplicate exam assignment to the same class without partial writes | Done | Returns conflict; transaction protects multi-class writes. |
| 8 | Backend compile and tests verified | Partial | Frontend build passed. Gradle wrapper could not download its distribution because outbound network access was denied; tests were not run. |

## 3. Implementation Summary

- Added a teacher assignment endpoint for approved exam versions.
- Added mode, duration, monitoring, due date, and rubric validation.
- Added assignment persistence for each selected class and duplicate prevention.
- Added Flyway migration for `due_at` and constrained `rubric_code`.
- Added “Giao bài” in the saved exam list and a native accessible assignment dialog.
- Added the optional due date to student dashboard assignment responses. Existing student cards already render `dueAt`.

## 4. File Changes

| Status | File | Description |
|---|---|---|
| Added | `apps/api/src/main/java/com/wisefi/api/assignment/dto/AssignExamRequest.java` | Assignment request contract and rubric/mode types. |
| Added | `apps/api/src/main/java/com/wisefi/api/assignment/dto/response/AssignedExamResponse.java` | Assignment response. |
| Added | `apps/api/src/main/java/com/wisefi/api/assignment/repository/AssignmentRepository.java` | Duplicate lookup. |
| Added | `apps/api/src/main/java/com/wisefi/api/assignment/service/ExamAssignmentService.java` | Authorization, validation, and transactional assignment creation. |
| Modified | `apps/api/src/main/java/com/wisefi/api/assignment/entity/AssignmentEntity.java` | Maps assignment owner, monitoring, deadline, and rubric. |
| Modified | `apps/api/src/main/java/com/wisefi/api/exam/controller/TeacherExamController.java` | Added assignment endpoint. |
| Modified | `apps/api/src/main/java/com/wisefi/api/dashboard/dto/response/StudentAssignmentItem.java` | Adds `dueAt`. |
| Modified | `apps/api/src/main/java/com/wisefi/api/dashboard/repository/StudentDashboardRepository.java` | Selects deadline in assignment queries. |
| Modified | `apps/api/src/main/java/com/wisefi/api/dashboard/service/StudentDashboardService.java` | Maps deadline to student response. |
| Added | `apps/api/src/main/resources/db/migration/V7__support_exam_assignment_delivery.sql` | Adds deadline and rubric code columns. |
| Modified | `apps/web-teacher/src/features/exams/api/exams-api.js` | Calls assignment endpoint. |
| Modified | `apps/web-teacher/src/features/exams/pages/teacher-exam-page.jsx` | Adds assignment action and configuration dialog. |
| Modified | `apps/web-teacher/src/features/exams/pages/teacher-exam-page.css` | Styles assignment list and dialog. |
| Added | `spec/features/assign-existing-exam.md` | Feature behavior and API contract. |
| Modified | `spec/INDEX.md` | Links the feature spec. |

The pre-existing uncommitted proctoring hook and report were preserved and not edited.

## 5. Review Results

- Verdict: Approve by code inspection
- Findings: None remaining. Review flagged dialog focus and backdrop behavior; the dialog now uses native modal behavior and has no backdrop dismissal handler.

## 6. Testing Results

### Build

- Command: `apps/web-teacher/node_modules/.bin/vite.cmd build`
- Result: Passed.
- Backend compile command: `apps/api/gradlew.bat compileJava`
- Result: Blocked while downloading Gradle 9.9.4 (`Permission denied: getsockopt`).

### Tests

- Not run.

### Static checks

- `git diff --check`: Passed.

## 7. Open Issues / Follow-ups

- Backend compilation remains unverified until Gradle 9.9.4 is available in the wrapper cache or network access is available.
- Rubric attachment uses the existing three rubric keys; this feature does not add editable rubric criteria.
- Git could not create `feature/assign-existing-exam` because writes to `.git/refs` are denied, so changes remain on the current branch.
