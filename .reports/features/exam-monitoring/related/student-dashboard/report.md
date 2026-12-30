# Report: Exam monitoring and per-student teacher review

- **Type:** Feature
- **Scope:** Full-stack
- **Branch:** `feature/exam-monitoring-stage-4`
- **Slug:** `exam-monitoring-student-dashboard`
- **Date:** 2026-12-28
- **Status:** Partial
- **Spec:** `spec/features/exam-monitoring-student-dashboard.md`
- **Report path:** `.reports/features/exam-monitoring/related/student-dashboard/report.md`

## Tóm tắt

Đã hoàn thiện pre-check theo cấu hình giám sát trên từng assignment, bổ sung event tab/focus/fullscreen có thời lượng, và dashboard giáo viên chia roster, trạng thái camera, số anomaly và timeline theo từng học sinh. Trạng thái được làm mới mỗi 5 giây. Web chỉ ghi nhận tín hiệu trình duyệt, không thể xác minh ứng dụng bên ngoài hay split-screen. Video camera không được ghi/lưu; ảnh tĩnh cho event nhiều khuôn mặt vẫn được lưu theo yêu cầu trước đó, nên AC8 cần xác nhận nếu “chỉ log sự kiện” đồng nghĩa cấm ảnh.

## Acceptance Criteria

| # | Tiêu chí | Trạng thái | Ghi chú |
|---|---|---|---|
| AC1 | Chính sách giám sát rõ trước khi vào bài | Partial | Có camera/tab-focus/fullscreen và giới hạn của browser; không phát hiện tên app bên ngoài. |
| AC2 | Cấp camera, xác minh rồi mới vào bài | Done | Chỉ áp dụng khi assignment bật camera; fullscreen theo cờ riêng của assignment. |
| AC3 | Từ chối camera thì chặn bài | Done | Pre-check hiển thị hướng dẫn và không khởi chạy attempt khi camera bắt buộc. |
| AC4 | Log chuyển tab có timestamp và counter theo học sinh | Done | Hidden/visible event được ghép duration; teacher UI cập nhật gần thời gian thực. |
| AC5 | Split/app event có type, time, duration và counter | Partial | Tab/focus/fullscreen được ghi; browser không cung cấp xác nhận split-screen hay danh tính app. |
| AC6 | Dashboard live theo học sinh | Done | Roster bao gồm cả học sinh chưa bắt đầu, trạng thái camera, anomaly count, lọc timeline; polling 5 giây. |
| AC7 | Log gắn với submission record | Partial | Log gắn `attemptId` (liên kết assignment/student); schema không có submission ID riêng. |
| AC8 | Không lưu camera feed/video; chỉ anomaly logs | Partial | Không có video. Ảnh tĩnh multiple-faces vẫn được lưu theo yêu cầu trước; cần xác nhận chính sách. |

## Implementation status

- **Overall:** Partial
- **FE checks:** Student and teacher Vite production builds passed; 15 focused student Node tests passed.
- **BE tests:** Unit tests remain unrun. Docker API image build passed, including `:compileJava` and `:bootJar`.
- **Unimplemented / partial ACs:** AC1 and AC5 cannot identify external apps or reliably detect split-screen in a browser. AC7 links through attempt rather than a separate submission entity. AC8 still-image policy conflicts with strict “event logs only.”
- **Deviations:** Backend/build verification was blocked by environment network restrictions. Changes are on the existing dirty feature branch; no commit was created.

## File changes

| Status | File | Description |
|---|---|---|
| A | `spec/features/exam-monitoring-student-dashboard.md` | API contract, monitoring behavior, browser constraints. |
| M | `spec/INDEX.md` | Added feature spec link. |
| A | `.reports/features/exam-monitoring/related/student-dashboard/acceptance-criteria.md` | Bilingual AC1–AC8. |
| A | `.reports/features/exam-monitoring/related/student-dashboard/report.md` | This report, following report template sections. |
| M/A | `apps/api/src/main/java/com/wisefi/api/proctor/{controller,dto,repository,service}/...` | Teacher roster/status endpoint, student filter, event validation and status mapping. |
| A | `apps/api/src/main/resources/db/migration/V18__add_focus_monitoring_events.sql` | Adds focus event types and aligns DB trigger with assignment flags. |
| M | `apps/web-student/src/features/pre-exam/...` | Assignment-specific camera/fullscreen pre-check and consent gates. |
| M | `apps/web-student/src/features/proctoring/{proctoring-tab-events.js,proctoring-tab-adapter.js,use-exam-tab-monitoring.js}` | Tab/focus/fullscreen event transition timing and delivery. |
| M | `apps/web-student/src/app/app.jsx` | Enforces camera/fullscreen only when enabled on the assignment. |
| M/A | `apps/web-teacher/src/features/proctoring/...` | Student roster, camera status, anomaly counters, polling and per-student timeline filter. |
| M | `apps/api/src/test/java/com/wisefi/api/proctor/...` | Updated event/filter tests and added roster mapping coverage. |

## Review results

- **Verdict:** Request changes for the remaining AC capability/privacy policy gaps; no code blocker found in the implemented paths after follow-up review.
- **AC satisfaction:** AC1 Partial, AC2 Done, AC3 Done, AC4 Done, AC5 Partial, AC6 Done, AC7 Partial, AC8 Partial.

### Findings

**Critical**

- None found.

**High**

- None found.

**Medium**

- `apps/web-student/src/features/proctoring/use-exam-tab-monitoring.js` — browser blur/focus and fullscreen signals cannot prove external-app usage or split-screen; policy and report state this limit. AC5 remains partial.
- `apps/web-student/src/features/proctoring/use-exam-face-monitoring.js` — static image evidence for `multiple_faces` remains enabled by the earlier explicit requirement. If AC8 means event logs only and forbids still images, this behavior must be removed after resolving the requirement conflict.

**Low / Nitpicks**

- None.

## Testing results

### Unit/Build Tests

- Command: `node --test src/features/pre-exam/lib/pre-exam-readiness.test.js src/features/proctoring/*.test.js` (from `apps/web-student`)
- Result: Pass — 15 tests.
- Command: `apps/web-student/node_modules/.bin/vite.cmd build`
- Result: Pass.
- Command: `apps/web-teacher/node_modules/.bin/vite.cmd build`
- Result: Pass.
- Command: `docker compose build api`
- Result: Pass — `:compileJava`, `:bootJar`, and API image build succeeded after correcting the repository argument order.
- Command: `apps/api/gradlew.bat :test --tests ...`
- Result: Not run — the production Docker build verifies compilation/package creation, but the focused JUnit suite was not rerun.
- Command: `git diff --check`
- Result: Pass; Git printed line-ending/config read warnings only.

### API Tests

| Endpoint | Method | Expected | Actual | Result |
|---|---|---|---|---|
| `/api/teacher/assignments/{assignmentId}/proctoring/students` | GET | Owned teacher receives full enrolled roster and per-student status | Implemented; backend test execution blocked | Not verified against runtime |
| `/api/teacher/assignments/{assignmentId}/proctor-events?studentId=...` | GET | Timeline only for selected student with existing filters/page bounds | Implemented; backend test execution blocked | Not verified against runtime |

## Open items / follow-ups

- Apply `V18__add_focus_monitoring_events.sql` through the normal Flyway deployment path; do not edit old applied migration checksums.
- Confirm whether multiple-face still images remain allowed under AC8. Current behavior follows the earlier image-evidence requirement and stores no video.
- If precise external-app or split-screen identification is required, a browser-only implementation cannot satisfy it; choose an explicitly supported native/proctoring capability.
- Run the focused backend tests in an environment with the configured Gradle distribution available.

---

# Report: Giám sát bài thi và nhật ký giáo viên theo từng học sinh

- **Loại:** Tính năng
- **Phạm vi:** Full-stack
- **Nhánh:** `feature/exam-monitoring-stage-4`
- **Ngày:** 2026-12-28
- **Trạng thái:** Một phần

## Tổng kết

Đã thêm roster giám sát tách theo từng học sinh, trạng thái camera, anomaly count và bộ lọc timeline theo học sinh. Tab, mất focus cửa sổ và thoát fullscreen được lưu theo thời điểm, duration được ghi khi có tín hiệu quay lại. Giáo viên thấy cập nhật sau tối đa khoảng 5 giây. Camera và fullscreen được áp dụng theo cờ của assignment. Trình duyệt không thể xác nhận app ngoài hoặc split-screen; video không được lưu nhưng ảnh tĩnh nhiều khuôn mặt vẫn được giữ theo yêu cầu cũ.

## Kết quả review và kiểm thử

- Review độc lập: không còn lỗi chặn trong các đường đi đã triển khai; AC5/AC8 còn giới hạn nghiệp vụ/nền tảng như nêu trên.
- Frontend: 15 test Node pass; build web-student và web-teacher pass.
- Backend: chưa chạy được do Gradle wrapper cần tải distribution nhưng môi trường từ chối kết nối mạng.
- Migration mới: `V18__add_focus_monitoring_events.sql`; cần chạy qua Flyway khi triển khai.

## Việc còn lại

- Xác nhận ảnh tĩnh nhiều khuôn mặt có được phép theo AC8 hay chỉ giữ event metadata.
- Chạy backend test trong môi trường có Gradle distribution.
- Không thể cung cấp phát hiện tên app hoặc split-screen chính xác chỉ bằng Web APIs.
