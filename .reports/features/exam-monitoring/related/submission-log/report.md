# Report: Exam Monitoring and Submission Log

- **Type:** Feature
- **Scope:** Full-stack (student submission coordination; existing API event persistence)
- **Branch:** `feature/exam-monitoring-stage-4`
- **Slug:** `exam-monitoring-submission-log`
- **Date:** 2026-12-27
- **Status:** Partial
- **Spec:** `.reports/features/exam-monitoring/acceptance-criteria.md`
- **Report path:** `.reports/features/exam-monitoring/related/submission-log/report.md`

## Summary

Created and signed in with a new student account, joined the `TEST` class, and opened its assigned exam `kkkkkkk`. The exam required fullscreen but did not require camera. Added a pre-submission barrier that waits for outstanding monitoring events and retries failed deliveries with the same idempotency key; evidence upload work is also tracked. Local unit tests and the student web production build pass. A camera-required end-to-end attempt and persisted teacher review could not be verified because the existing assignment was already issued and immutable. Docker was subsequently available: the student image built and restarted, and Nginx returned HTTP 200 from inside the container. A host request to port `5174` timed out.

## Acceptance Criteria

See [acceptance-criteria.md](acceptance-criteria.md) for the bilingual criteria and statuses.

## Implementation status

- **Overall:** Partial
- **FE checks (build):** Pass — `apps/web-student` Vite production build.
- **BE tests:** N/A for this change; the event persistence API was already present in the current worktree.
- **Unimplemented / partial ACs:** Camera-required runtime verification and teacher-side persisted timeline verification remain unverified. The accessible assigned exam had `monitorCamera=false` and was already issued.
- **Deviations from plan:** The existing assignment was used for account/join/fullscreen workflow checks; duplicate assignment was rejected as already issued. No assignment settings or schema were mutated in order to force this test.

## File changes

| Status | File | Description |
|--------|------|-------------|
| M | `apps/web-student/src/features/proctoring/proctoring-api.js` | Tracks pending and failed event requests by attempt; flushes them before submission and retries with stable client event IDs. |
| M | `apps/web-student/src/features/writing/hooks/use-writing-draft.js` | Waits for monitoring delivery before finalizing a manual exam submission; preserves timed submission behavior. |
| M | `apps/web-student/src/features/proctoring/use-exam-face-monitoring.js` | Includes the multiple-face evidence upload workflow in the submission barrier. |
| M | `apps/web-student/src/features/proctoring/proctoring-camera-adapter.js` | Enables local mock events only when explicitly configured in development. |
| M | `apps/web-student/src/features/proctoring/proctoring-face-adapter.js` | Enables local mock events only when explicitly configured in development. |
| M | `apps/web-student/src/features/proctoring/proctoring-tab-adapter.js` | Enables local mock events only when explicitly configured in development. |
| A | `apps/web-student/src/features/proctoring/proctoring-api.test.js` | Covers waiting for in-flight event delivery, retry idempotency, and evidence workflow completion. |
| A | `.reports/features/exam-monitoring/related/submission-log/acceptance-criteria.md` | Bilingual testable acceptance criteria. |
| A | `.reports/features/exam-monitoring/related/submission-log/report.md` | This report. |

## Review results

- **Verdict:** Request changes for full feature acceptance; the submission coordination change passed its local checks, but camera-required runtime acceptance remains unverified.
- **AC satisfaction:** AC-1 Done, AC-2 Done, AC-3 Done, AC-4 Done, AC-5 Partial.

### Findings

**Critical**

- None found in the reviewed submission-log change.

**High**

- None found in the reviewed submission-log change.

**Medium**

- Runtime camera enforcement, evidence storage, and teacher event review were not verified end to end. The tested assignment had camera monitoring disabled and was immutable after issue. The rebuilt container serves internally, while the host request to port `5174` timed out.

**Low / Nitpicks**

- None.

## Testing results

### Unit/Build Tests

- Command: `node --test apps/web-student/src/features/proctoring/proctoring-api.test.js`
- Result: Pass — 3 tests, 0 failures.
- Command: `apps/web-student/node_modules/.bin/vite.cmd build`
- Result: Pass — Vite production build completed.
- Command: `docker compose build web-student` and `docker compose up -d web-student`
- Result: Pass — image rebuilt and container recreated successfully.
- Command: `docker compose exec -T web-student wget -S -O /dev/null http://127.0.0.1/`
- Result: Pass — Nginx returned HTTP 200 inside the container. A host request to `http://127.0.0.1:5174` timed out.
- Command: `git diff --check`
- Result: Pass — only line-ending warnings were reported for existing working files.

### API Tests

| Endpoint | Method | Expected | Actual | Result |
|----------|--------|----------|--------|--------|
| `/api/student/attempts/{attemptId}/proctor-events` | POST | Events remain deliverable before attempt finalization. | Covered by client delivery tests with mocked HTTP success/failure; live API round-trip was not verified in this pass. | Partial |
| `/api/student/attempts/{attemptId}/proctor-events/{eventId}/evidence` | POST | Evidence upload completes before submission flush resolves. | Workflow barrier covered by a unit test; live storage/API result was not verified. | Partial |

### Manual UI Checks

- Registered and signed in a new student account: `wisefi.proctor.test.1798396283665@example.com`.
- Joined class `TEST` and confirmed the assigned `kkkkkkk` exam appeared.
- Pre-exam screen showed fullscreen required, camera not required, and tab monitoring not enabled.
- Opened the editor and verified the attempt started. The attempt was left in progress; no answers were submitted.
- Attempted to assign the same exam again with camera enabled; the API/UI rejected it because that exam had already been assigned to the selected class.
- Rebuilt the student web container from the current source; Nginx served the built page internally.

## Open items / follow-ups

- Issue a fresh camera-enabled exam to a test class, then verify camera permission, continuous camera lock, face/head/gaze signals, photo evidence storage, event persistence, and teacher timeline.
- Resolve the host-to-container access timeout on port `5174` and repeat the interactive runtime smoke test against the rebuilt student container.
- Finish or reset the in-progress test attempt before reusing the test account.
- Provide a test-account password through the browser credential manager or another secure handoff. The generated password was not written to the repository or report.

---

# Báo cáo: Log giám sát khi nộp bài thi

- **Loại:** Tính năng
- **Phạm vi:** Full-stack (đồng bộ luồng nộp bài học sinh; API lưu sự kiện đã có trong mã nguồn hiện tại)
- **Nhánh:** `feature/exam-monitoring-stage-4`
- **Slug:** `exam-monitoring-submission-log`
- **Ngày:** 2026-12-27
- **Trạng thái:** Một phần
- **Đặc tả:** `.reports/features/exam-monitoring/acceptance-criteria.md`
- **Đường dẫn báo cáo:** `.reports/features/exam-monitoring/related/submission-log/report.md`

## Tóm tắt

Đã tạo và đăng nhập tài khoản học sinh mới, tham gia lớp `TEST` và mở bài thi `kkkkkkk` đã giao. Bài thi yêu cầu toàn màn hình nhưng không yêu cầu camera. Đã thêm bước chờ các log giám sát đang gửi và thử gửi lại log lỗi với cùng mã idempotency trước khi nộp bài; tác vụ tải ảnh bằng chứng cũng được theo dõi. Unit test cục bộ và production build của web học sinh đều đạt. Chưa xác minh được trọn luồng bài thi bật camera và màn hình giáo viên xem log đã lưu vì assignment hiện có đã giao và bất biến. Sau đó Docker hoạt động: image web học sinh đã build/restart; Nginx trả HTTP 200 khi gọi từ bên trong container. Request từ host tới cổng `5174` bị timeout.

## Tiêu chí chấp nhận

Xem [acceptance-criteria.md](acceptance-criteria.md) để biết tiêu chí song ngữ và trạng thái.

## Trạng thái triển khai

- **Tổng thể:** Một phần
- **Kiểm tra FE (build):** Đạt — Vite production build cho `apps/web-student`.
- **BE tests:** Không áp dụng cho thay đổi này; API lưu sự kiện đã có trong worktree hiện tại.
- **Tiêu chí chưa xong / một phần:** Chưa xác minh runtime bài thi yêu cầu camera và timeline log phía giáo viên. Bài được giao sẵn có `monitorCamera=false` và đã được phát hành.
- **Khác biệt so với kế hoạch:** Dùng assignment sẵn có để kiểm tra tạo tài khoản, tham gia lớp và toàn màn hình; giao trùng bị từ chối do assignment đã phát hành. Không sửa cấu hình assignment hoặc schema để ép thử nghiệm.

## File thay đổi

| Trạng thái | File | Mô tả |
|---|---|---|
| M | `apps/web-student/src/features/proctoring/proctoring-api.js` | Theo dõi request log đang chạy/bị lỗi theo attempt; chờ log trước khi nộp và thử gửi lại với client event ID ổn định. |
| M | `apps/web-student/src/features/writing/hooks/use-writing-draft.js` | Chờ giao log giám sát trước khi chốt bài thi nộp thủ công; giữ cách xử lý nộp khi hết giờ. |
| M | `apps/web-student/src/features/proctoring/use-exam-face-monitoring.js` | Tính tác vụ tải ảnh bằng chứng nhiều khuôn mặt vào bước chờ trước khi nộp. |
| M | `apps/web-student/src/features/proctoring/proctoring-camera-adapter.js` | Chỉ bật mock log cục bộ khi được cấu hình rõ ràng trong development. |
| M | `apps/web-student/src/features/proctoring/proctoring-face-adapter.js` | Chỉ bật mock log cục bộ khi được cấu hình rõ ràng trong development. |
| M | `apps/web-student/src/features/proctoring/proctoring-tab-adapter.js` | Chỉ bật mock log cục bộ khi được cấu hình rõ ràng trong development. |
| A | `apps/web-student/src/features/proctoring/proctoring-api.test.js` | Kiểm tra chờ log đang chạy, thử lại idempotent và chờ tác vụ bằng chứng kết thúc. |
| A | `.reports/features/exam-monitoring/related/submission-log/acceptance-criteria.md` | Tiêu chí chấp nhận song ngữ, có thể kiểm thử. |
| A | `.reports/features/exam-monitoring/related/submission-log/report.md` | Báo cáo này. |

## Kết quả review

- **Kết luận:** Yêu cầu thay đổi để xác nhận hoàn tất đầy đủ tính năng; phần đồng bộ nộp bài đạt kiểm tra cục bộ nhưng tiêu chí runtime camera chưa được xác minh.
- **Mức đáp ứng AC:** AC-1 Đạt, AC-2 Đạt, AC-3 Đạt, AC-4 Đạt, AC-5 Một phần.

### Findings

**Critical**

- Không phát hiện trong phần log nộp bài được review.

**High**

- Không phát hiện trong phần log nộp bài được review.

**Medium**

- Chưa kiểm tra end-to-end enforcement camera, lưu bằng chứng và giáo viên xem sự kiện. Assignment đã thử không bật camera và bất biến sau khi giao. Container đã build/restart; request từ host tới cổng `5174` bị timeout.

**Low / Nitpicks**

- Không có.

## Kết quả kiểm thử

### Unit/Build Tests

- Lệnh: `node --test apps/web-student/src/features/proctoring/proctoring-api.test.js`
- Kết quả: Đạt — 3 test, 0 lỗi.
- Lệnh: `apps/web-student/node_modules/.bin/vite.cmd build`
- Kết quả: Đạt — Vite production build hoàn tất.
- Lệnh: `docker compose build web-student` và `docker compose up -d web-student`
- Kết quả: Đạt — image đã build và container đã tạo lại thành công.
- Lệnh: `docker compose exec -T web-student wget -S -O /dev/null http://127.0.0.1/`
- Kết quả: Đạt — Nginx trả HTTP 200 bên trong container. Request host tới `http://127.0.0.1:5174` bị timeout.
- Lệnh: `git diff --check`
- Kết quả: Đạt — chỉ có cảnh báo line ending trên file làm việc hiện có.

### API Tests

| Endpoint | Method | Kỳ vọng | Thực tế | Kết quả |
|---|---|---|---|---|
| `/api/student/attempts/{attemptId}/proctor-events` | POST | Log có thể giao xong trước khi chốt attempt. | Đã kiểm thử client khi HTTP giả lập thành công/thất bại; chưa xác minh request live tới API. | Một phần |
| `/api/student/attempts/{attemptId}/proctor-events/{eventId}/evidence` | POST | Tác vụ tải bằng chứng xong trước khi flush nộp bài trả về. | Đã kiểm thử barrier bằng unit test; chưa xác minh live storage/API. | Một phần |

### Kiểm tra UI thủ công

- Đăng ký và đăng nhập tài khoản học sinh mới: `wisefi.proctor.test.1798396283665@example.com`.
- Tham gia lớp `TEST` và xác nhận bài `kkkkkkk` xuất hiện.
- Trang trước thi cho biết yêu cầu toàn màn hình, không yêu cầu camera và không bật theo dõi rời tab.
- Mở editor và xác nhận attempt được bắt đầu. Attempt được để ở trạng thái đang làm; chưa trả lời/nộp bài.
- Thử giao lại cùng đề với camera bật; UI/API từ chối vì đề đã giao cho lớp được chọn.
- Build lại web học sinh từ source hiện tại; Nginx phục vụ trang build bên trong container.

## Việc cần làm tiếp

- Giao một bài thi mới có yêu cầu camera cho lớp test; kiểm tra quyền camera, khóa khi camera gián đoạn, tín hiệu mặt/hướng đầu/hướng nhìn, lưu ảnh bằng chứng, lưu event và timeline của giáo viên.
- Khắc phục timeout truy cập từ host tới cổng `5174`, rồi lặp lại smoke test tương tác với container web học sinh vừa build.
- Hoàn tất hoặc reset attempt test đang làm trước khi tái sử dụng tài khoản.
- Cung cấp mật khẩu tài khoản qua trình quản lý mật khẩu của trình duyệt hoặc kênh bàn giao bảo mật. Mật khẩu được tạo không ghi vào repo hoặc report.
