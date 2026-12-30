# Teacher Management of Issued Assignments

- **Type:** Feature
- **Scope:** Full-stack
- **Branch:** `feature/exam-monitoring-stage-4`
- **Slug:** `teacher-assignment-management`
- **Date:** 2026-12-28
- **Status:** Partial
- **Spec:** `spec/features/teacher-assignment-management.md`
- **Report path:** `.reports/features/exam-monitoring/related/teacher-assignment-management/report.md`

## Summary

Added a teacher management dialog to each assignment card. Before any student starts, the teacher can update camera, fullscreen, and tab monitoring settings or soft-withdraw/reactivate the assignment. A new API endpoint enforces teacher ownership and the pre-start rule. Flyway V20 adds an active flag and replaces the unconditional assignment update trigger with a guard that keeps content immutable and locks policy/active changes after the first started attempt. Inactive assignments disappear for students without a started attempt; their assignment data and any existing attempt history are preserved.

## Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| AC-1 | Change Exam monitoring before a student starts | Done | Teacher UI sends settings to the management API; pre-exam reads the updated fields. |
| AC-2 | Withdraw an unstarted assignment and block new student access | Done | Soft withdrawal sets `is_active=false`; student list, pre-exam, and writing checks hide/block it. |
| AC-3 | Reactivate an unstarted assignment | Done | Teacher can restore the same assignment. |
| AC-4 | Lock settings and active state after a student starts | Done | Service and database trigger reject changes when `started_at` exists. |
| AC-5 | Preserve existing work/history | Done | No assignment, attempt, event, or evidence deletion is performed. Existing started attempts remain accessible. |
| AC-6 | Enforce teacher ownership | Done | Management query is scoped to the authenticated teacher. |

## Implementation status

- **Overall:** Partial
- **FE build:** Pass (Docker build of `web-teacher`).
- **BE build:** Pass (`docker compose build api web-teacher`).
- **Migration:** Pass; Flyway applied V20 to the local `wisefi` schema.
- **Automated tests:** Not run in this change.
- **Unimplemented / partial ACs:** Live browser validation of edit, withdrawal, student hiding, and post-start lock.
- **Deviations from plan:** Assignment content fields remain immutable; only monitoring flags and active state are editable, as requested.

## File changes

| Status | File | Description |
|---|---|---|
| A | `apps/api/src/main/resources/db/migration/V20__allow_pre_start_assignment_management.sql` | Adds soft active state and enforces post-start immutability. |
| M | `apps/api/src/main/java/com/wisefi/api/assignment/entity/AssignmentEntity.java` | Maps active state and management updates. |
| M | `apps/api/src/main/java/com/wisefi/api/assignment/repository/AssignmentRepository.java` | Locks owned assignment and counts started attempts. |
| A | `apps/api/src/main/java/com/wisefi/api/assignment/dto/UpdateAssignmentManagementRequest.java` | Defines the management request. |
| M | `apps/api/src/main/java/com/wisefi/api/assignment/service/ExamAssignmentService.java` | Enforces ownership, mode, and started-attempt rules. |
| M | `apps/api/src/main/java/com/wisefi/api/exam/controller/TeacherExamController.java` | Exposes the management endpoint. |
| M | `apps/api/src/main/java/com/wisefi/api/dashboard/repository/TeacherDashboardRepository.java` | Returns policy, active, and started-attempt data to teachers. |
| M | `apps/api/src/main/java/com/wisefi/api/dashboard/dto/response/AssignmentSummary.java` | Exposes assignment management state. |
| M | `apps/api/src/main/java/com/wisefi/api/dashboard/service/TeacherDashboardService.java` | Shows withdrawn state in class details. |
| M | `apps/api/src/main/java/com/wisefi/api/dashboard/repository/StudentDashboardRepository.java` | Hides withdrawn assignments from students without started attempts. |
| M | `apps/api/src/main/java/com/wisefi/api/pre_exam/repository/StudentPreExamRepository.java` | Blocks pre-exam access for withdrawn, unstarted assignments. |
| M | `apps/api/src/main/java/com/wisefi/api/writing/service/WritingDraftService.java` | Blocks new attempts for withdrawn assignments while allowing started attempts. |
| M | `apps/web-teacher/src/features/dashboard/pages/class-detail-page.jsx` | Adds the assignment management dialog and status. |
| M | `apps/web-teacher/src/features/dashboard/api/dashboard-api.js` | Calls the management endpoint. |
| M | `apps/web-teacher/src/app/api/teacher-request.js` | Supports no-content responses. |
| M | `apps/web-teacher/src/app/app.jsx` | Wires management save and refresh. |
| A | `spec/features/teacher-assignment-management.md` | Defines scope, rules, and API contract. |
| M | `spec/INDEX.md` | Links the feature spec. |

## Review results

- **Review follow-up:** The Required request-validation finding was fixed by making all four request fields nullable/required at the DTO boundary and applying `@Valid` in the controller. The service converts values explicitly after validation.
- **Review ref:** `9d5ed5b` on `feature/exam-monitoring-stage-4`; working tree had 88 changed/untracked paths, so this was a source-only review of the assignment-management files.
- **Remaining verification gap:** No targeted automated tests cover owner authorization, policy update/withdraw/reactivate, inactive-student blocking, or the post-start lock. These remain to be added before merge.

## Testing results

### Unit/Build Tests

- `docker compose build api web-teacher`: Pass.
- `docker compose build api` after request-validation fix: Pass.
- `docker compose up -d api web-teacher`: Pass; API and teacher frontend are running.
- `docker compose up -d api` after request-validation fix: API container recreated.
- Flyway log: V20 applied successfully.
- `git diff --check`: Pass.

### API Tests

| Endpoint | Method | Expected | Actual | Result |
|---|---|---|---|---|
| `/api/teacher/exams/assignments/{id}/management` | PUT | Teacher can update before attempt start; reject after start | Not exercised over HTTP in this turn | Pending |

## Open items / follow-ups

- Use the teacher UI and a student account to validate setting correction and withdrawal.
- Confirm post-start changes return HTTP 409, including after a submitted attempt.
- No student work was deleted; withdrawal does not delete any assignment records.

---

# Bản tiếng Việt

## Tóm tắt

Đã thêm hộp thoại quản lý trên từng thẻ bài đã giao. Trước khi có học sinh bắt đầu, giáo viên có thể đổi yêu cầu camera, toàn màn hình, theo dõi tab hoặc thu hồi/mở lại bài. API mới kiểm tra quyền sở hữu và trạng thái attempt. Migration Flyway V20 thêm cờ hiệu lực và thay trigger khóa toàn bộ bằng quy tắc giữ nội dung bất biến, đồng thời khóa thay đổi cấu hình/trạng thái sau attempt đầu tiên. Bài bị thu hồi được ẩn với học sinh chưa bắt đầu; dữ liệu bài và lịch sử attempt được giữ lại.

## Tiêu chí chấp nhận

| Mã | Tiêu chí | Trạng thái | Ghi chú |
|---|---|---|---|
| AC-1 | Đổi giám sát Exam trước khi học sinh bắt đầu | Hoàn tất | Giao diện giáo viên lưu qua API; trang pre-exam nhận cấu hình mới. |
| AC-2 | Thu hồi bài chưa bắt đầu và chặn học sinh mới | Hoàn tất | `is_active=false`; danh sách học sinh ẩn và API chặn truy cập/tạo attempt mới. |
| AC-3 | Mở lại bài chưa bắt đầu | Hoàn tất | Giáo viên kích hoạt lại đúng assignment cũ. |
| AC-4 | Khóa cấu hình/trạng thái sau khi bắt đầu | Hoàn tất | Service và trigger DB từ chối nếu đã có `started_at`. |
| AC-5 | Giữ bài làm/lịch sử hiện có | Hoàn tất | Không xóa assignment, attempt, log hay ảnh; attempt đã bắt đầu vẫn truy cập được. |
| AC-6 | Kiểm tra quyền giáo viên | Hoàn tất | API chỉ truy xuất assignment do giáo viên đăng nhập sở hữu. |

## Trạng thái triển khai

- **Tổng thể:** Một phần
- **Build FE:** Đạt (Docker build `web-teacher`).
- **Build BE:** Đạt (`docker compose build api web-teacher`).
- **Migration:** Đạt; Flyway đã áp dụng V20 vào database local `wisefi`.
- **Automated tests:** Chưa chạy trong thay đổi này.
- **Còn thiếu:** Kiểm tra trực tiếp bằng trình duyệt, tài khoản giáo viên/học sinh và xác nhận HTTP 409 sau khi bắt đầu.
- **Phạm vi giữ nguyên:** Nội dung đề, thời lượng, hạn nộp, rubric và lớp vẫn bất biến; chỉ cho đổi cờ giám sát/trạng thái trước khi bắt đầu.

## Kết quả kiểm tra

- `docker compose build api web-teacher`: Đạt.
- `docker compose up -d api web-teacher`: Đạt; hai container đang chạy.
- Flyway log xác nhận V20 đã áp dụng thành công.
- `git diff --check`: Đạt.

## Việc tiếp tục

- Dùng giao diện giáo viên và tài khoản học sinh để kiểm tra sửa cấu hình, thu hồi và hiển thị.
- Xác nhận API trả 409 nếu sửa/thu hồi sau khi attempt bắt đầu hoặc đã nộp.
