# Report: Phase 4 — Assignment settings and persisted exam monitoring

- **Type:** Feature
- **Scope:** Full-stack
- **Branch:** `feature/exam-monitoring-stage-4`
- **Slug:** `exam-monitoring-stage-4`
- **Date:** 2026-12-25
- **Status:** Done
- **Spec:** `.reports/features/exam-monitoring-stage-4/acceptance-criteria.md`
- **Report path:** `.reports/features/exam-monitoring-stage-4/report.md`

## Summary

Implemented assignment-level camera and fullscreen settings, student-side camera/fullscreen resume gates, transition-based face/head/gaze signals, and authenticated backend persistence for proctor events. Multiple-person events can attach a bounded number of validated still images to private Cloudinary assets; no video is recorded or uploaded. Student face analysis remains opt-in. Cloudinary credentials are intentionally blank in the repository, so evidence upload becomes available after deployment configuration.

## Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| AC-1 | Teacher configures camera and fullscreen independently per assignment; settings persist and reach student APIs. | Done | New assignment fields and migration preserve the legacy camera requirement. |
| AC-2 | Required camera is checked before the exam and starts for the active attempt. | Done | Permission request is user initiated; only an active exam attempt is monitored. |
| AC-3 | Required fullscreen blocks continuation until restored and records transitions. | Done | Independent of tab monitoring. |
| AC-4 | Camera denial/interruption blocks continuation until restored and records transitions. | Done | Delivery retries three times; persistent failures show a student-visible warning. |
| AC-5 | Opted-in face analysis emits thresholded absent/multiple/head/gaze transitions. | Done | 5-second defaults and configurable thresholds; accuracy still needs pilot validation. |
| AC-6 | Valid owner events persist with timestamps and idempotency. | Done | Student identity comes from JWT; rate limit is 240 events per attempt per hour. |
| AC-7 | Foreign, inactive, practice, or disabled-monitor events are rejected. | Done | Attempt ownership, status, mode and assignment flags are checked. |
| AC-8 | Retried event IDs do not create duplicates. | Done | Unique DB constraint and stable ID across retries. |
| AC-9 | Multiple-person still evidence is validated and stored privately; no video. | Done | Up to 3 JPEG/PNG images per event, 5 MB each. Cloudinary env values remain unset until user configures an account. |
| AC-10 | Only the attempt owner can append events/evidence; students cannot read evidence. | Done | Student write endpoints are owner-scoped; review/read UI is deferred. |

## Implementation status

- **Overall:** Done for Phase 4 scope
- **FE checks (build):** Pass — student and teacher Vite production builds
- **BE tests:** Pass — full Gradle suite: 27 suites, 99 tests, 0 failures/errors; targeted proctor service tests passed
- **Additional check:** `node --test src/features/pre-exam/lib/pre-exam-readiness.test.js` — 4/4 passed; `git diff --check` passed
- **Unimplemented / partial ACs:** No Phase 4 AC is partial. Cloudinary evidence upload requires the user-provided account credentials; without them events persist while evidence upload returns service unavailable, as designed.
- **Deviations from plan:** Added server-side per-attempt event rate limiting and bounded client event retries with a visible delivery warning. Kept existing per-attempt student opt-in for face analysis.

## File changes

| Status | File | Description |
|--------|------|-------------|
| M | `.env.example`, `compose.yaml`, `apps/api/src/main/resources/application.properties` | Cloudinary backend environment wiring; no credentials committed. |
| M | `apps/api/build.gradle` | Cloudinary Java SDK dependency. |
| M | `apps/api/src/main/java/com/wisefi/api/assignment/**` | Assignment camera/fullscreen settings and persistence. |
| M | `apps/api/src/main/java/com/wisefi/api/dashboard/**`, `apps/api/src/main/java/com/wisefi/api/pre_exam/**` | Return monitor settings to student dashboard and pre-exam APIs. |
| A/M | `apps/api/src/main/java/com/wisefi/api/proctor/**` | Student event/evidence APIs, DTOs, persistence, validation, authorization and Cloudinary storage. |
| A | `apps/api/src/main/resources/db/migration/V11__add_proctor_monitoring_schema.sql` | Assignment/event/evidence schema, constraints and monitor-aware trigger. |
| M/A | `apps/api/src/test/java/com/wisefi/api/proctor/**`, pre-exam test files and `apps/api/src/test/resources/*-test-schema.sql` | Proctor service tests and existing fixture schema updates. |
| M | `apps/web-teacher/src/features/exams/pages/teacher-exam-page.jsx` | Per-assignment camera and fullscreen options. |
| M/A | `apps/web-student/src/app/app.jsx`, `apps/web-student/src/features/pre-exam/**`, `apps/web-student/src/features/proctoring/**`, `apps/web-student/.env.example` | Camera/fullscreen gates, API delivery, transition signals, still evidence capture and disclosure/configuration. |
| M/A | `../exam-monitoring-student-dashboard/exam-monitoring-plan.md`, `.reports/features/exam-monitoring-stage-4/**` | Phase plan, acceptance criteria, report, copied report template, and Phase 1–3 history. |

## Review results

- **Verdict:** Approve
- **AC satisfaction:** AC-1 through AC-10 Done

### Findings

**Critical**
- None known.

**High**
- None known.

**Medium**
- None. The independent second-pass review approved the current Phase 4 paths.

**Low / Nitpicks**
- None known.

## Testing results

### Unit/Build Tests

- Command: `.\gradlew.bat test`
- Result: Pass — 27 suites, 99 tests, no failures or errors.
- Command: `node --test src/features/pre-exam/lib/pre-exam-readiness.test.js` (from `apps/web-student`)
- Result: Pass — 4 tests.
- Command: `npm run build` (from `apps/web-student` and `apps/web-teacher`)
- Result: Pass for both apps.
- Command: `git diff --check`
- Result: Pass.

### API Tests (if applicable)

| Endpoint | Method | Expected | Actual | Result |
|----------|--------|----------|--------|--------|
| `/api/student/attempts/{attemptId}/proctor-events` | POST | Validate owner, active exam, enabled monitor and bounded payload; idempotently persist | Service/controller and full suite cover validation and persistence behavior | Pass |
| `/api/student/attempts/{attemptId}/proctor-events/{eventId}/evidence` | POST multipart | Accept validated image for owner's multiple-person event; reject invalid image/config | Service tests cover validation and ownership/config paths; no live Cloudinary account configured | Pass with external configuration pending |

## Open items / follow-ups

- Set `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, and `CLOUDINARY_API_SECRET` in the runtime environment to enable authenticated still-image uploads.
- Pilot head-turn/gaze/face thresholds on varied cameras and lighting, then review false positives before broad rollout.
- Phase 5: teacher event/evidence review UI and secure image access, retention/purge policy, and rollout policy.
- Monitoring events are review signals and do not automatically decide misconduct or apply penalties.

---

# Báo cáo: Giai đoạn 4 — Cấu hình bài giao và lưu sự kiện giám sát thi

- **Loại:** Tính năng
- **Phạm vi:** Full-stack
- **Nhánh:** `feature/exam-monitoring-stage-4`
- **Mã tính năng:** `exam-monitoring-stage-4`
- **Ngày:** 2026-12-25
- **Trạng thái:** Hoàn tất
- **Tiêu chí chấp nhận:** `.reports/features/exam-monitoring-stage-4/acceptance-criteria.md`
- **Đường dẫn báo cáo:** `.reports/features/exam-monitoring-stage-4/report.md`

## Tóm tắt

Đã triển khai cấu hình camera và toàn màn hình riêng cho từng bài giao, cơ chế chặn tiếp tục làm bài khi camera/toàn màn hình chưa được khôi phục, các tín hiệu khuôn mặt/quay đầu/hướng nhìn theo ngưỡng, và API backend có xác thực để lưu sự kiện giám sát. Sự kiện phát hiện nhiều người có thể đính kèm số lượng ảnh tĩnh đã giới hạn và kiểm tra định dạng trước khi tải lên Cloudinary ở chế độ riêng tư; không quay hoặc tải video. Học sinh vẫn cần chủ động đồng ý bật phân tích khuôn mặt. Thông tin Cloudinary được để trống trong repo; cần cấu hình môi trường khi triển khai thì tải ảnh bằng chứng mới hoạt động.

## Tiêu chí chấp nhận

| # | Tiêu chí | Trạng thái | Ghi chú |
|---|---|---|---|
| AC-1 | Giáo viên cấu hình camera và toàn màn hình độc lập theo từng bài giao; cấu hình được lưu và trả về cho API phía học sinh. | Hoàn tất | Thêm trường cấu hình mới và migration giữ lại yêu cầu camera từ dữ liệu cũ. |
| AC-2 | Nếu bài thi yêu cầu camera, hệ thống kiểm tra trước khi thi và bật giám sát cho lượt làm bài đang hoạt động. | Hoàn tất | Học sinh chủ động cấp quyền qua thao tác người dùng; chỉ giám sát lượt thi đang hoạt động. |
| AC-3 | Nếu bài thi yêu cầu toàn màn hình, học sinh bị chặn tiếp tục đến khi khôi phục; các lần thoát/vào lại được ghi nhận. | Hoàn tất | Cấu hình này độc lập với giám sát chuyển tab. |
| AC-4 | Khi camera bị từ chối hoặc gián đoạn, học sinh bị chặn tiếp tục đến khi khôi phục; các chuyển trạng thái được ghi lại. | Hoàn tất | Gửi sự kiện được thử lại tối đa ba lần; nếu vẫn thất bại thì hiển thị cảnh báo cho học sinh. |
| AC-5 | Khi học sinh đồng ý phân tích khuôn mặt, các tín hiệu vắng mặt/nhiều người/quay mặt/nhìn lệch được ghi khi kéo dài quá ngưỡng. | Hoàn tất | Mặc định 5 giây và có thể cấu hình; cần pilot để đánh giá độ chính xác. |
| AC-6 | Sự kiện hợp lệ của chủ sở hữu được lưu cùng thời điểm và mã chống trùng. | Hoàn tất | Danh tính học sinh lấy từ JWT; giới hạn 240 sự kiện mỗi lượt thi mỗi giờ. |
| AC-7 | Từ chối sự kiện của lượt thi không thuộc học sinh, không hoạt động, là bài luyện tập hoặc tắt loại giám sát tương ứng. | Hoàn tất | Kiểm tra quyền sở hữu, trạng thái, chế độ và cờ giám sát của bài giao. |
| AC-8 | Gửi lại cùng mã sự kiện không tạo bản ghi trùng. | Hoàn tất | Có ràng buộc duy nhất trong DB; client dùng cùng mã trong các lần thử lại. |
| AC-9 | Ảnh tĩnh bằng chứng khi phát hiện nhiều người được kiểm tra và lưu riêng tư; không có video. | Hoàn tất | Tối đa 3 ảnh JPEG/PNG cho mỗi sự kiện, mỗi ảnh tối đa 5 MB. Biến môi trường Cloudinary vẫn để trống đến khi người dùng cấu hình tài khoản. |
| AC-10 | Chỉ chủ sở hữu lượt thi được thêm sự kiện/ảnh; học sinh không thể đọc ảnh bằng chứng. | Hoàn tất | API ghi dữ liệu giới hạn theo chủ sở hữu; giao diện xem cho giáo viên được để sang phase sau. |

## Trạng thái triển khai

- **Tổng thể:** Hoàn tất phạm vi Phase 4.
- **Build frontend:** Đạt — build production Vite của ứng dụng học sinh và giáo viên.
- **Kiểm thử backend:** Đạt — toàn bộ Gradle suite: 27 suite, 99 test, không lỗi/không thất bại; test service proctoring có mục tiêu cũng đạt.
- **Kiểm tra bổ sung:** `node --test src/features/pre-exam/lib/pre-exam-readiness.test.js` đạt 4/4; `git diff --check` đạt.
- **Tiêu chí chưa triển khai/một phần:** Không có tiêu chí Phase 4 nào còn một phần. Tải ảnh Cloudinary cần thông tin tài khoản do người dùng cấu hình; nếu chưa cấu hình, sự kiện vẫn được lưu còn API tải ảnh trả về trạng thái dịch vụ chưa sẵn sàng theo thiết kế.
- **Điều chỉnh so với kế hoạch:** Bổ sung giới hạn số sự kiện phía server theo lượt thi, thử gửi lại sự kiện phía client có giới hạn và cảnh báo khi không gửi được. Giữ cơ chế học sinh đồng ý riêng cho phân tích khuôn mặt như hiện tại.

## Các file đã thay đổi

| Trạng thái | File | Mô tả |
|---|---|---|
| M | `.env.example`, `compose.yaml`, `apps/api/src/main/resources/application.properties` | Kết nối biến môi trường Cloudinary cho backend; không commit thông tin bí mật. |
| M | `apps/api/build.gradle` | Thêm Cloudinary Java SDK. |
| M | `apps/api/src/main/java/com/wisefi/api/assignment/**` | Cấu hình camera/toàn màn hình và lưu vào assignment. |
| M | `apps/api/src/main/java/com/wisefi/api/dashboard/**`, `apps/api/src/main/java/com/wisefi/api/pre_exam/**` | Trả cấu hình giám sát trong API dashboard và chuẩn bị thi. |
| A/M | `apps/api/src/main/java/com/wisefi/api/proctor/**` | API sự kiện/ảnh bằng chứng phía học sinh, DTO, lưu trữ, kiểm tra dữ liệu, phân quyền và Cloudinary. |
| A | `apps/api/src/main/resources/db/migration/V11__add_proctor_monitoring_schema.sql` | Cập nhật schema assignment/sự kiện/ảnh, các ràng buộc và trigger theo cấu hình giám sát. |
| M/A | `apps/api/src/test/java/com/wisefi/api/proctor/**`, test chuẩn bị thi và `apps/api/src/test/resources/*-test-schema.sql` | Thêm test service giám sát và cập nhật schema fixture hiện có. |
| M | `apps/web-teacher/src/features/exams/pages/teacher-exam-page.jsx` | Thêm lựa chọn camera và toàn màn hình theo từng assignment. |
| M/A | `apps/web-student/src/app/app.jsx`, `apps/web-student/src/features/pre-exam/**`, `apps/web-student/src/features/proctoring/**`, `apps/web-student/.env.example` | Chặn tiếp tục khi camera/toàn màn hình bị gián đoạn, gửi API, phát hiện tín hiệu chuyển trạng thái, chụp ảnh tĩnh và hiển thị thông tin/cấu hình. |
| M/A | `../exam-monitoring-student-dashboard/exam-monitoring-plan.md`, `.reports/features/exam-monitoring-stage-4/**` | Kế hoạch, tiêu chí chấp nhận, báo cáo, bản sao report template và lịch sử Phase 1–3. |

## Kết quả review

- **Kết luận:** Đạt yêu cầu.
- **Đáp ứng tiêu chí:** AC-1 đến AC-10 hoàn tất.
- **Lỗi mức Critical/High/Medium/Low còn lại:** Không có. Reviewer độc lập ở lượt thứ hai đã duyệt đạt các luồng Phase 4 hiện tại.

## Kết quả kiểm thử

### Unit test và build

- Lệnh: `.\gradlew.bat test` — Đạt: 27 suite, 99 test, không thất bại hoặc lỗi.
- Lệnh: `node --test src/features/pre-exam/lib/pre-exam-readiness.test.js` (trong `apps/web-student`) — Đạt: 4 test.
- Lệnh: `npm run build` (trong `apps/web-student` và `apps/web-teacher`) — Cả hai ứng dụng build thành công.
- Lệnh: `git diff --check` — Đạt.

### Kiểm tra API

| Endpoint | Phương thức | Kỳ vọng | Kết quả thực tế | Trạng thái |
|---|---|---|---|---|
| `/api/student/attempts/{attemptId}/proctor-events` | POST | Kiểm tra chủ sở hữu, lượt thi đang hoạt động, loại giám sát được bật và payload; lưu chống trùng. | Service/controller và toàn bộ test suite bao phủ kiểm tra/lưu sự kiện. | Đạt |
| `/api/student/attempts/{attemptId}/proctor-events/{eventId}/evidence` | POST multipart | Nhận ảnh hợp lệ cho sự kiện nhiều người của lượt thi thuộc học sinh; từ chối ảnh/cấu hình không hợp lệ. | Service test bao phủ kiểm tra ảnh, quyền sở hữu và cấu hình; chưa có tài khoản Cloudinary thật để kiểm tra upload trực tiếp. | Đạt; còn chờ cấu hình dịch vụ ngoài |

## Việc cần tiếp tục

- Cấu hình `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY` và `CLOUDINARY_API_SECRET` trong môi trường chạy để bật tải ảnh tĩnh riêng tư.
- Pilot ngưỡng quay mặt/nhìn lệch/nhận diện mặt trên nhiều loại camera và điều kiện ánh sáng; rà soát cảnh báo nhầm trước khi rollout rộng.
- Phase 5: giao diện giáo viên xem sự kiện/ảnh và truy cập ảnh an toàn, chính sách lưu/xóa dữ liệu, chính sách rollout.
- Sự kiện giám sát chỉ là tín hiệu để xem xét; không tự kết luận vi phạm hoặc áp dụng hình phạt.
