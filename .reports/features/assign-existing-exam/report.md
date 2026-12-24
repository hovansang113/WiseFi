# Mock Assign an Existing Exam

- Type: feature
- Scope: FE prototype
- Branch: `feature/assign-existing-exam`
- Slug: `assign-existing-exam`
- Date: 2026-12-24
- Status: Done for mock scope

## 1. Requirement

Show the assignment interaction for an approved saved exam while rubric and assignment persistence remain future backend work.

## 2. Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| 1 | Show `Giao bài` beside approved saved exams | Done | Drafts remain non-assignable. |
| 2 | Select multiple classes for one exam | Done | Temporary frontend state stores each mock batch. |
| 3 | Configure Exam/Practice, optional due date, and one rubric choice | Done | Values are mock-only. |
| 4 | Apply duration and monitoring controls by mode | Done | Exam requires duration and offers optional controls; Practice hides them. |
| 5 | Show mock assignment count and allow additional classes | Done | Previously selected classes are disabled on later mock assignments. |
| 6 | Make non-persistence clear | Done | Dialog and confirmation state that the server and student view are unchanged. |
| 7 | Avoid assignment backend/schema changes | Done | Assignment endpoint, V7 migration, and associated entity/dashboard changes were removed. |

## 3. Implementation Summary

- Kept the approved-exam assignment action and multi-class dialog.
- Replaced the API call with temporary frontend-only mock state.
- Retained mode, duration, monitoring, due date, and rubric selection as UI configuration only.
- Removed assignment persistence and database/schema changes from this feature.

## 4. File Changes

| Status | File | Description |
|---|---|---|
| Modified | `apps/web-teacher/src/features/exams/pages/teacher-exam-page.jsx` | Stores mock assignment batches in page state and displays their class count. |
| Modified | `apps/web-teacher/src/features/exams/pages/teacher-exam-page.css` | Styles the mock notice and assignment status. |
| Modified | `apps/web-teacher/src/features/exams/api/exams-api.js` | Removes the assignment API call. |
| Removed | `apps/api/src/main/java/com/wisefi/api/assignment/dto/AssignExamRequest.java` | No assignment API contract in the mock scope. |
| Removed | `apps/api/src/main/java/com/wisefi/api/assignment/dto/response/AssignedExamResponse.java` | No assignment API response in the mock scope. |
| Removed | `apps/api/src/main/java/com/wisefi/api/assignment/repository/AssignmentRepository.java` | No assignment persistence in the mock scope. |
| Removed | `apps/api/src/main/java/com/wisefi/api/assignment/service/ExamAssignmentService.java` | No assignment service in the mock scope. |
| Removed | `apps/api/src/main/resources/db/migration/V7__support_exam_assignment_delivery.sql` | Avoids database schema changes. |
| Modified | `apps/api/src/main/java/com/wisefi/api/assignment/entity/AssignmentEntity.java` | Restored to its pre-feature mapping. |
| Modified | `apps/api/src/main/java/com/wisefi/api/exam/controller/TeacherExamController.java` | Removed the assignment endpoint. |
| Modified | Student dashboard DTO/repository/service and `student-join-test-schema.sql` | Removed the deadline field added with the assignment persistence work. |
| Modified | `spec/features/assign-existing-exam.md` | Documents mock-only behavior and limits. |

## 5. Verification

- Frontend production build: passed with Vite.
- `apps/api/gradlew.bat test --tests "com.wisefi.api.class_management.StudentJoinClassIntegrationTests"`: passed, 2 tests, 0 failures.
- Existing unrelated proctoring work was not edited.

## 6. Limitations

- Mock assignment state clears when the page reloads.
- Students do not receive the assignment.
- Rubric choices are presentation-only and do not persist rubric data.
