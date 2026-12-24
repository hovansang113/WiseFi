# PR evidence: assign an existing exam to classes

- Branch: `feature/assign-existing-exam`
- Commit: `9929f5b` (`feat: persist exam assignments for students`)
- Scope: Teacher assignment flow, API persistence, student dashboard visibility
- UI update: assignment modal grouped into mode cards, Exam settings, and class selection with a count/select-all action; the saved-exam action has explicit row alignment and responsive behavior.
- Manual UI screenshots: Not captured in this environment.

## Acceptance evidence

| Criterion | Evidence | Result |
|---|---|---|
| Only approved teacher-owned exams can be assigned | `apps/api/src/main/java/com/wisefi/api/exam/controller/TeacherExamController.java:87` exposes the role-protected endpoint; `apps/api/src/main/java/com/wisefi/api/assignment/service/ExamAssignmentService.java:33` loads the teacher-owned version and checks approval. | Implemented; API runtime test blocked (see below). |
| One assignment per selected class, transactionally | `ExamAssignmentService.java:32-74` validates the selected class IDs, ownership, archive state, duplicates, and saves assignments inside one transaction. | Implemented; not exercised against a running API in this evidence run. |
| Exam and Practice settings | `AssignExamRequest.java` validates mode/duration/rubric; `ExamAssignmentService.java` rejects invalid duration or Practice monitoring settings. | Implemented. |
| Students see assignments for their classes | `StudentDashboardRepository.java:74-130` selects assignments by `ClassroomMemberEntity` for dashboard and class detail; `StudentDashboardService.java:48-72` maps those results into student responses. | Implemented; requires V7 migration and a dashboard reload. |
| Monitoring follows teacher settings | Student response includes both flags; `apps/web-student/src/app/app.jsx:195-204` enables tab and camera monitoring independently based on those fields. | Implemented; reviewer re-check found no remaining Required/High issues. |
| Assignment UI layout and multi-class selection | `apps/web-teacher/src/features/exams/pages/teacher-exam-page.jsx` and `teacher-exam-page.css` group mode settings, show selected class count/select-all, and keep Assign to Classes disabled until a class is selected. | Implemented; Vite production build passes. Browser screenshot not captured. |
| Teacher receives success feedback | `apps/web-teacher/src/features/exams/pages/teacher-exam-page.jsx:103-112,208-212` shows a dismissible success toast after the API returns successfully. | Implemented. |

## Automated checks

| Check | Command | Result |
|---|---|---|
| Teacher production build | `npm run build` from `apps/web-teacher` | Passed after UI restyle (Vite 7.3.8). |
| Student production build | `npm run build` from `apps/web-student` | Passed (Vite 7.3.8). |
| API integration test | `.\gradlew.bat test --tests "com.wisefi.api.class_management.StudentJoinClassIntegrationTests"` from `apps/api` | Blocked before test execution: wrapper download of Gradle 9.9.4 failed with `Permission denied: getsockopt`. |
| Whitespace check | `git diff --check` | Passed before commit. |

## Database and rollout

Flyway migration `apps/api/src/main/resources/db/migration/V7__support_exam_assignment_delivery.sql` adds `due_at` and constrained `rubric_code` columns. Restart the API so Flyway can apply V7, then reload the student dashboard after assigning an exam.

## Screenshot / manual verification

No screenshot or manual browser run is attached. The frontend builds were verified, and API-to-student visibility is supported by code inspection; end-to-end runtime visibility still needs a working API/database session.