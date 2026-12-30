# Exam Monitoring Pre-check and Admission Gate

- **Type:** Feature
- **Scope:** FE
- **Branch:** `feature/exam-monitoring-stage-4`
- **Slug:** `exam-monitoring-precheck`
- **Date:** 2026-12-28
- **Status:** Partial
- **Report path:** `.reports/features/exam-monitoring/related/precheck/report.md`

## Summary

Changed Exam entry so the student must acknowledge face-signal processing, enter fullscreen, grant camera access, and pass a live face-detection check before the editor is opened. The acquired camera stream is retained across SPA navigation and adopted by the active attempt. Sustained face absence locks editing until face return. Live tab transitions now reach the API, and backend camera/fullscreen event acceptance matches the current Exam admission policy. Practice mode skips these checks. Unit tests and web build pass; a real browser/camera end-to-end run is still needed.

The pre-exam action now opens a dedicated device-check screen. It shows a live camera preview on the left and a checklist for camera, face/eyes, fullscreen, and tab monitoring on the right. The student enters the editor only after all required checks pass.

## Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| AC-1 | Explain monitoring and require student acknowledgement before Exam entry | Done | Pre-exam page describes local face processing, signal/event handling, still evidence, and external model/runtime behavior. |
| AC-2 | Establish fullscreen, camera, and detectable face before opening the editor | Done | User action triggers fullscreen and camera checks; MediaPipe must detect at least one face. |
| AC-3 | Block entry and release resources when a readiness check fails | Done | Camera/face failures stop the prepared stream; fullscreen is exited when this flow entered it. |
| AC-4 | Keep monitoring active after readiness and through the attempt | Partial | Stream handoff, detector readiness, sustained face-absence lock, return-to-face unlock, and live tab delivery are implemented; requires real browser validation. |
| AC-5 | Preserve Practice entry without camera/fullscreen pre-check | Done | The exam-only readiness path remains gated by `mode === 'exam'`. |
| AC-6 | Open a dedicated pre-check screen with camera preview and condition checklist | Done | Preview is on the left; individual readiness states and consent are on the right. |
| AC-7 | Keep entry blocked on failed checks and clean up unclaimed camera streams | Done | The student can retry; closing pre-check stops its stream and successful entry hands it off to the attempt. |

## Implementation status

- **Overall:** Partial
- **FE checks (`npx tsc --noEmit`, build):** Build Pass; `pnpm` unavailable; no TypeScript check (project files are JS/JSX).
- **BE tests:** Not verified; wrapper download was blocked by network policy, and cached Gradle could not resolve the Foojay settings plugin.
- **Unimplemented / partial ACs:** AC-4 real-browser lifecycle validation with a camera and fullscreen permission prompt.
- **Deviations from plan:** Exam mode now requires camera and fullscreen for every assignment, including assignments whose previous teacher flags were false, based on the latest request. Confirm whether per-assignment teacher settings should still control these requirements.

## File changes

| Status | File | Description |
|---|---|---|
| M | `apps/web-student/src/features/pre-exam/lib/pre-exam-readiness.js` | Require camera for Exam readiness and support retaining the verified stream. |
| M | `apps/web-student/src/features/pre-exam/lib/pre-exam-readiness.test.js` | Verify exam-wide camera/fullscreen requirements and retained stream behavior. |
| M | `apps/web-student/src/features/pre-exam/pages/pre-exam-page.jsx` | Add the split camera-preview/readiness screen, explicit consent, fullscreen/camera/face checks, and admission blocking. |
| A | `apps/web-student/src/features/proctoring/proctoring-preflight-session.js` | Hand off the camera stream and consent across SPA navigation. |
| A | `apps/web-student/src/features/proctoring/verify-camera-face.js` | Load the configured FaceLandmarker and confirm at least one face is visible. |
| M | `apps/web-student/src/features/proctoring/use-exam-camera-monitoring.js` | Adopt the preflight stream and log camera start for the attempt. |
| M | `apps/web-student/src/features/proctoring/use-exam-face-monitoring.js` | Expose detector readiness and report runtime failures to the admission gate. |
| M | `apps/web-student/src/features/proctoring/proctoring-face-signals.jsx` | Carry preflight face-signal consent into the active attempt. |
| M | `apps/web-student/src/features/proctoring/proctoring-status-notice.jsx` | Require face consent again when resuming after reload or interruption. |
| M | `apps/web-student/src/features/writing/pages/writing-editor-page.jsx` | Make answer controls read-only and block save/manual submission while monitoring is paused. |
| A | `apps/web-student/src/features/proctoring/face-monitoring-readiness.js` | Share detector readiness and errors with the exam lock. |
| A | `apps/web-student/src/features/proctoring/face-monitoring-readiness.test.js` | Cover readiness updates consumed by the exam admission gate. |
| A | `apps/web-student/src/features/proctoring/proctoring-preflight-session.test.js` | Cover stream claim/cleanup and consent handoff behavior. |
| M | `apps/web-student/src/features/proctoring/use-exam-tab-monitoring.js` | Confirm fullscreen actually became active when resuming. |
| A | `apps/web-student/src/features/proctoring/proctoring-tab-events.js` | Route live tab visibility transitions through the tab adapter. |
| A | `apps/web-student/src/features/proctoring/proctoring-tab-events.test.js` | Verify live tab hidden/visible transitions are dispatched. |
| M | `apps/web-student/src/app/app.jsx` | Enforce camera and fullscreen requirements while an Exam attempt is active. |
| M | `apps/api/src/main/java/com/wisefi/api/proctor/service/ProctorEventService.java` | Accept camera/fullscreen events for Exam attempts consistently with the student admission flow. |
| M | `apps/api/src/test/java/com/wisefi/api/proctor/service/ProctorEventServiceTests.java` | Verify Exam camera/fullscreen eligibility while tab monitoring stays assignment-controlled. |
| A | `apps/api/src/main/resources/db/migration/V17__align_exam_monitor_event_persistence.sql` | Update the database insert trigger without rewriting prior migrations. |

## Review results

- **Verdict:** Approve
- Latest UI update: reviewed the two-step admission flow and stream handoff; no blocking issue found after removing a deferred state-updater side effect.
- **AC satisfaction:** AC-1 Done, AC-2 Done, AC-3 Done, AC-4 Partial, AC-5 Done

### Findings

**Critical**
- None known.

**High**
- None.

**Medium**
- Real browser behavior remains unverified for initial entry, refresh/resume, face loss/return, and camera/model failures. Independent review approved the implementation and found no blocking issue. Timed submission remains active for deadline handling.
- Teacher assignment settings may still display camera/fullscreen as disabled even though runtime and event persistence now require/accept them for every Exam.

**Low / Nitpicks**
- None recorded.

## Testing results

### Unit/Build Tests

- Command: `node --test src/features/pre-exam/lib/pre-exam-readiness.test.js src/features/proctoring/proctoring-preflight-session.test.js src/features/proctoring/face-monitoring-readiness.test.js` (from `apps/web-student`)
- Result: Pass, 11 tests.
- Command: `npm run build` (from `apps/web-student`)
- Result: Pass. Vite builds the MediaPipe runtime as a separate chunk.
- Command: `pnpm build`
- Result: Not run; `pnpm` was unavailable in this shell.

### API Tests

- Command: `gradlew.bat test --tests com.wisefi.api.proctor.service.ProctorEventServiceTests`
- Result: Blocked: network policy prevented downloading the Gradle wrapper. Running cached Gradle directly also failed because the Foojay settings plugin is not cached.

## Open items / follow-ups

- Verify camera permission prompt, face detection, fullscreen entry/exit, and stream continuity in Chrome with a real camera.
- Verify the editor locks after sustained face absence and unlocks when the face returns; include an already-open submit dialog and pending save.
- Apply migration V17 before expecting camera/fullscreen event writes to follow the updated Exam rule.
- Align teacher assignment controls and summaries with the effective all-Exam camera/fullscreen policy, or restore per-assignment gating consistently across frontend, service, and database trigger.

## Bản cập nhật tiếng Việt

Khi detector không thấy khuôn mặt liên tục quá ngưỡng cấu hình, editor chuyển sang chỉ đọc; lưu và nộp thủ công bị chặn. Khi khuôn mặt xuất hiện lại, hệ thống tự mở khóa. Review code độc lập đã Approve. Cần kiểm thử Chrome với camera thật để xác nhận mất mặt/hiện lại và trường hợp hộp thoại nộp bài đã mở.
---

# Bản tiếng Việt

## Tóm tắt

Đã đổi luồng vào bài thi: học sinh phải đọc và đồng ý với việc xử lý tín hiệu khuôn mặt, vào chế độ toàn màn hình, cấp quyền camera và để hệ thống nhận diện được ít nhất một khuôn mặt trước khi mở màn hình làm bài. Luồng camera được giữ qua điều hướng SPA và chuyển sang attempt để tiếp tục giám sát. Bài Practice không chạy các bước này. Unit test readiness và build đều đạt; vẫn cần kiểm tra đầu cuối trên trình duyệt thật có camera.

## Tiêu chí chấp nhận

| Mã | Tiêu chí | Trạng thái | Ghi chú |
|---|---|---|---|
| AC-1 | Giải thích giám sát và yêu cầu học sinh xác nhận trước khi vào Exam | Hoàn tất | Trang trước bài thi mô tả xử lý tín hiệu trên thiết bị, sự kiện, ảnh bằng chứng và model/runtime bên ngoài. |
| AC-2 | Thiết lập toàn màn hình, camera và nhận diện được khuôn mặt trước khi mở editor | Hoàn tất | Thao tác của học sinh gọi yêu cầu fullscreen/camera; MediaPipe cần thấy ít nhất một khuôn mặt. |
| AC-3 | Chặn vào bài và giải phóng tài nguyên nếu kiểm tra thất bại | Hoàn tất | Luồng camera được dừng khi camera/nhận diện lỗi; fullscreen được thoát nếu bước pre-check đã bật nó. |
| AC-4 | Duy trì giám sát sau pre-check trong attempt | Một phần | Đã nối luồng camera sang attempt; cần xác nhận vòng đời trên trình duyệt thật. |
| AC-5 | Practice không yêu cầu pre-check camera/fullscreen | Hoàn tất | Nhánh readiness chỉ áp dụng khi `mode === 'exam'`. |

## Trạng thái thực hiện

- **Tổng thể:** Một phần
- **Kiểm tra FE (`npx tsc --noEmit`, build):** Build đạt; shell không có `pnpm`; dự án dùng JS/JSX nên không chạy kiểm tra TypeScript.
- **Kiểm tra BE:** Không áp dụng
- **AC chưa hoàn tất:** Cần chạy thật trên browser/camera để xác nhận luồng fullscreen, quyền camera và handoff stream.
- **Khác biệt so với kế hoạch:** Hiện tất cả Exam đều bắt buộc camera và fullscreen, kể cả assignment trước đó tắt hai cờ này, theo yêu cầu mới nhất. Cần xác nhận có giữ quyền chọn riêng từng assignment của giáo viên hay không.

## Kết quả review

- **Kết luận:** Approve; không còn lỗi chặn theo review code độc lập.
- **AC:** AC-1 Hoàn tất, AC-2 Hoàn tất, AC-3 Hoàn tất, AC-4 Một phần, AC-5 Hoàn tất

### Kiểm thử

- `node --test src/features/pre-exam/lib/pre-exam-readiness.test.js src/features/proctoring/proctoring-preflight-session.test.js src/features/proctoring/face-monitoring-readiness.test.js`: đạt, 9 test.
- `npm run build`: đạt; runtime MediaPipe được tách thành chunk riêng.
- `pnpm build`: không chạy được vì shell không tìm thấy `pnpm`.

## Việc cần tiếp tục

- Dùng Chrome và camera thật để xác nhận hộp thoại quyền, nhận diện mặt, fullscreen và camera duy trì hoạt động trong attempt. Kiểm tra cả refresh/tiếp tục bài và lỗi model giữa bài.
- Xác nhận camera/fullscreen bắt buộc cho mọi Exam hay theo thiết lập từng assignment của giáo viên.
- Kiểm tra các trường hợp từ chối camera, CDN/model không tải được, không thấy mặt và từ chối fullscreen.


## Latest pre-check UI verification

- `npm run build` (in `apps/web-student`): Pass.
- `node --test src/features/pre-exam/lib/pre-exam-readiness.test.js src/features/proctoring/proctoring-preflight-session.test.js` (in `apps/web-student`): 8 passed.
- `git diff --check`: Pass.
- Browser/camera interaction: Not run; permission prompt, live preview, and fullscreen still need end-to-end verification.
