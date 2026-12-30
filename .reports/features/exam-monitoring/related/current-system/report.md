# Current Exam Monitoring and Anti-Cheating System

- **Type:** Feature documentation
- **Scope:** Full-stack
- **Branch:** `feature/Scrum-28-Teacher-ai-submission-review`
- **Slug:** `exam-monitoring-current-system`
- **Date:** 2026-12-28
- **Status:** Partial (documentation complete; implementation has the limitations listed below)
- **Spec:** `spec/features/exam-monitoring-student-dashboard.md`, `spec/features/exam-eye-detection.md`, `spec/features/teacher-assignment-management.md`
- **Report path:** `.reports/features/exam-monitoring/related/current-system/report.md`

## Summary

This report explains the exam monitoring behavior currently implemented in WiseFi. Teachers can enable tab/focus, camera/face, and fullscreen requirements per exam assignment. Students complete a pre-exam check, then browser-side signals are recorded against the active attempt and reviewed per student by the owning teacher. The camera stream is processed in the browser and is not uploaded as video; still evidence is uploaded only for a sustained multiple-face signal. Browser monitoring cannot reliably identify split-screen use when the exam window remains visible and focused, and assignment policy edits can race with attempt start; both are recorded as open issues.

## Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| AC-1 | Show the monitoring policy and pre-check camera, face detector, and fullscreen requirements before a monitored exam starts. | Done | Pre-exam page requests camera permission and verifies the configured checks before continuing. |
| AC-2 | Block or pause the exam when a required camera, face detector, or fullscreen condition is not ready. | Done | The exam editor is locked behind the monitoring resume dialog until required checks recover. |
| AC-3 | Record tab visibility, focus, fullscreen, camera, face, head direction, gaze, and eye signals with timestamps. | Done | Events carry client-observed and server-received timestamps; duration is optional. |
| AC-4 | Store monitoring events against an attempt and let the teacher review them by student. | Done | Teacher queries are scoped to an assignment owned by the authenticated teacher; timeline can be filtered and paginated. |
| AC-5 | Detect split-screen and external application use. | Partial | Browser visibility and focus changes are recorded. Split-screen that leaves the exam window visible and focused is not reliably detectable. |
| AC-6 | Save still evidence for a sustained multiple-face signal without recording video. | Done | Up to three JPEG/PNG stills per `multiple_faces` event; uploaded images are private Cloudinary assets. |
| AC-7 | Allow assignment monitoring policy changes or withdrawal only before a student starts. | Partial | Service checks for started attempts, but the student start path does not take the same assignment lock, leaving a concurrency race. |
| AC-8 | Present grouped event counts and per-student details to the teacher. | Done | Summary, student status, timeline, and evidence metadata/access endpoints are available. |

## Implementation status

- **Overall:** Partial
- **FE checks (`npx tsc --noEmit`, build):** Not run for this documentation task.
- **BE tests (`mvnw test` / targeted):** The API suite passed after the test schema fixes were made on the monitoring branch (`.\gradlew.bat test`, `BUILD SUCCESSFUL`). Not rerun while preparing this document.
- **Unimplemented / partial ACs:** Reliable split-screen/external-app detection; race-free synchronization between teacher policy updates and student attempt start; retention/deletion policy for evidence.
- **Deviations from plan:** Monitoring signals are browser-reported. There is no operating-system agent or screen capture implementation.

## How the current flow works

1. **Teacher configures the assignment.** Exam assignments have independent `monitorTab`, `monitorCamera`, and `monitorFullscreen` settings. Practice assignments do not use these exam monitoring requirements.
2. **Student opens the pre-exam page.** The page explains the required checks, requests camera permission when required, checks for a face/eyes through MediaPipe, and requests fullscreen when configured. The exam is not started until required checks pass.
3. **The attempt begins.** While the attempt is active, browser hooks monitor configured signals. Camera frames are analyzed locally; the normal camera stream is not sent to the API.
4. **Signals are stored.** The student client posts events to the API. Events include `observedAt`, a server `receivedAt`, an idempotency ID, optional duration, and bounded signal metadata. The service verifies student ownership, active attempt state, exam mode, enabled monitor type, timestamp range, signal fields, and event rate.
5. **The editor pauses on required monitoring loss.** Losing required fullscreen, camera, face detection, or face detector readiness makes the student editor read-only and displays a resume dialog. The student must restore the required checks to continue.
6. **Teacher reviews the class.** Teacher APIs return student statuses, grouped event counts, a paginated timeline, evidence metadata, and short-lived evidence access URLs. Access attempts for evidence are audited.
7. **Submission flushes pending logs.** Before normal submission, the client waits for pending monitoring events and retries failed deliveries. If required logs still cannot be delivered, normal submission is blocked with a retry message; timeout submission uses its timeout-specific path.

## Signal and evidence behavior

### Browser and device signals

- Tab: `tab_hidden`, `tab_visible`.
- Window focus: `focus_lost`, `focus_returned`.
- Fullscreen: `fullscreen_exited`, `fullscreen_entered`.
- Camera: `camera_started`, `camera_stopped`, `camera_interrupted`, `camera_recovered`.
- Face and head: `face_not_detected`, `face_detected`, `head_turned_away`, `head_returned`, `multiple_faces`, `face_count_normal`.
- Eyes and gaze: `gaze_away`, `gaze_returned`, `eyes_closed`, `eyes_opened`, `eyes_not_detected`, `eyes_detected`.

Current client thresholds are 500 ms between face inference frames, 2 seconds for face absence, and 5 seconds for multiple faces, head turn, gaze away, and eyes-closed/not-detected signals. Thresholds can be overridden through the `VITE_PROCTOR_*` variables in the student app.

### Evidence and privacy

- Face landmarks and eye/gaze checks run on the student's device using MediaPipe. The UI says that video is not recorded or uploaded. MediaPipe runtime/model assets are fetched from an external host; the consent copy also notes Google usage/performance telemetry.
- When multiple faces persist past the threshold, the client captures up to three still images. The API accepts JPEG/PNG only, at most 5 MB each, with image dimensions/pixel limits.
- Evidence is uploaded to Cloudinary as authenticated assets. Teachers receive an access URL that expires after five minutes. Image access attempts are written to an audit table.
- The system stores monitoring signals and evidence images, not a continuous video recording. An automatic retention/deletion policy is not implemented in this feature.
- Signals are evidence for teacher review, not an automatic finding of cheating. Because detection runs in the browser, a hostile client can suppress or falsify reported signals; the server validates event structure and ownership but cannot prove the browser observed the event.

## API surface

| Endpoint | Method | Purpose |
|---|---|---|
| `/api/student/attempts/{attemptId}/proctor-events` | POST | Record an allowed monitoring event for the authenticated student's active exam attempt. |
| `/api/student/attempts/{attemptId}/proctor-events/{eventId}/evidence` | POST | Upload a still image for a `multiple_faces` event. |
| `/api/teacher/assignments/{assignmentId}/proctor-events` | GET | Paginated/filterable event timeline, optionally filtered by student, type, evidence, and time range. |
| `/api/teacher/assignments/{assignmentId}/proctoring/summary` | GET | Event/evidence totals grouped by event type, optionally for one student. |
| `/api/teacher/assignments/{assignmentId}/proctoring/students` | GET | Student attempt status, camera status, anomaly count, and latest event time. |
| `/api/teacher/assignments/{assignmentId}/proctor-events/{eventId}/evidence` | GET | Evidence metadata for an event. |
| `/api/teacher/assignments/{assignmentId}/proctor-events/{eventId}/evidence/{evidenceId}/access` | GET | Audited, short-lived access URL for one image. |

## File changes

This is a system explanation, so it does not change application code. The implementation it describes is primarily in:

| Status | File area | Description |
|---|---|---|
| Reference | `apps/web-student/src/features/pre-exam/` | Student pre-check and readiness UI. |
| Reference | `apps/web-student/src/features/proctoring/` | Camera, face/eye, tab/focus/fullscreen monitoring and API client. |
| Reference | `apps/web-student/src/features/writing/` | Exam edit lock and pending event flush before submission. |
| Reference | `apps/api/src/main/java/com/wisefi/api/proctor/` | Student event/evidence APIs and teacher review services. |
| Reference | `apps/api/src/main/java/com/wisefi/api/assignment/` | Teacher assignment monitoring policy and withdrawal rules. |
| Reference | `apps/api/src/main/resources/db/migration/V15__*` through `V20__*` | Monitoring, evidence, event-type, and assignment-management schema changes. |
| Reference | `apps/web-teacher/src/features/proctoring/` | Teacher student status, event summary/timeline, and evidence review UI. |

## Review results

- **Verdict:** Request changes (based on review of the merged SCRUM-24 change set)
- **AC satisfaction:** AC-1 Done, AC-2 Done, AC-3 Done, AC-4 Done, AC-5 Partial, AC-6 Done, AC-7 Partial, AC-8 Done.

### Findings

**Medium**
- `apps/api/src/main/java/com/wisefi/api/assignment/service/ExamAssignmentService.java:91` and `apps/api/src/main/java/com/wisefi/api/writing/service/WritingDraftService.java:373` - teacher update locks the assignment while student attempt start does not take the same lock; a concurrent start can pass validation using the old policy while the teacher changes or withdraws the assignment. Lock/re-read the assignment in the start transition and add a concurrency integration test.
- `apps/web-student/src/features/proctoring/use-exam-tab-monitoring.js:51` - browser visibility/focus signals do not reliably detect split-screen while the exam remains visible and focused. Narrow the documented promise to browser focus/visibility signals or approve a separate detection mechanism.

## Testing results

### Unit/Build Tests
- **Command:** `cd apps/api && .\\gradlew.bat test`
- **Result:** Passed after H2 test fixture schemas were aligned with the current `assignments` columns. This result is from the monitoring branch verification before merge; tests were not rerun during documentation work.

### API Tests

| Endpoint | Method | Expected | Actual | Result |
|---|---|---|---|---|
| Student and teacher proctor endpoints | POST / GET | Covered by controller/service tests and full API suite. | Full API suite completed successfully after fixture fixes. | Pass |

## Open items / follow-ups

- Synchronize assignment policy updates with attempt creation so “change only before start” remains true under concurrency.
- Decide whether the product will promise only tab/window-focus/fullscreen signals or fund a separate, explicit screen-sharing/native mechanism for split-screen and external-app signals.
- Define evidence retention, deletion, and Cloudinary cleanup behavior.
- Pilot face/eye thresholds on varied cameras and lighting, and review false positives before broad rollout.

---

# Hệ thống giám sát và chống gian lận hiện tại

- **Loại:** Tài liệu giải thích chức năng
- **Phạm vi:** Full-stack
- **Nhánh:** `feature/Scrum-28-Teacher-ai-submission-review`
- **Slug:** `exam-monitoring-current-system`
- **Ngày:** 2026-12-28
- **Trạng thái:** Một phần (tài liệu đã hoàn thành; chức năng còn các giới hạn bên dưới)
- **Spec:** `spec/features/exam-monitoring-student-dashboard.md`, `spec/features/exam-eye-detection.md`, `spec/features/teacher-assignment-management.md`
- **Đường dẫn report:** `.reports/features/exam-monitoring/related/current-system/report.md`

## Tóm tắt

Tài liệu này giải thích cách giám sát bài thi hiện được triển khai trong WiseFi. Giáo viên có thể bật riêng yêu cầu theo dõi tab/focus, camera/khuôn mặt và toàn màn hình cho từng bài thi. Học sinh thực hiện kiểm tra trước khi vào bài; các tín hiệu từ trình duyệt được ghi vào attempt đang làm và giáo viên sở hữu lớp có thể xem theo từng học sinh. Luồng camera được xử lý trên trình duyệt, không tải video lên máy chủ; ảnh tĩnh chỉ được chụp khi phát hiện nhiều khuôn mặt kéo dài. Hiện chưa thể phát hiện đáng tin cậy việc chia màn hình nếu cửa sổ bài thi vẫn hiển thị và đang focus; việc giáo viên sửa chính sách đồng thời lúc học sinh bắt đầu cũng còn race condition.

## Tiêu chí chấp nhận

| # | Tiêu chí | Trạng thái | Ghi chú |
|---|---|---|---|
| AC-1 | Hiển thị chính sách giám sát và kiểm tra camera, bộ nhận diện khuôn mặt, toàn màn hình trước khi bắt đầu bài có giám sát. | Đạt | Trang trước bài yêu cầu quyền camera và xác nhận các điều kiện được cấu hình. |
| AC-2 | Chặn hoặc tạm khóa bài thi nếu camera, bộ nhận diện khuôn mặt hoặc toàn màn hình bắt buộc chưa sẵn sàng. | Đạt | Trình soạn bài bị khóa sau hộp thoại khôi phục giám sát cho đến khi điều kiện đạt lại. |
| AC-3 | Ghi nhận tín hiệu tab, focus, toàn màn hình, camera, khuôn mặt, hướng mặt, hướng nhìn và mắt kèm thời điểm. | Đạt | Sự kiện có thời điểm quan sát trên máy học sinh và thời điểm máy chủ nhận; thời lượng là tùy chọn. |
| AC-4 | Lưu sự kiện gắn với attempt và cho giáo viên xem theo học sinh. | Đạt | API giới hạn theo assignment giáo viên sở hữu; timeline hỗ trợ lọc và phân trang. |
| AC-5 | Phát hiện chia màn hình và sử dụng ứng dụng bên ngoài. | Một phần | Có ghi nhận tab ẩn và mất focus; không thể đảm bảo phát hiện chia màn hình khi cửa sổ bài thi vẫn hiển thị và đang focus. |
| AC-6 | Lưu ảnh tĩnh khi phát hiện nhiều người kéo dài, không quay video. | Đạt | Tối đa ba ảnh JPEG/PNG cho mỗi sự kiện `multiple_faces`; ảnh được lưu dưới dạng asset riêng tư trên Cloudinary. |
| AC-7 | Chỉ cho đổi chính sách giám sát hoặc thu hồi bài trước khi học sinh bắt đầu. | Một phần | Service kiểm tra attempt đã bắt đầu, nhưng luồng bắt đầu bài của học sinh chưa dùng cùng khóa assignment, dẫn đến race condition. |
| AC-8 | Hiển thị tổng hợp sự kiện và chi tiết theo từng học sinh cho giáo viên. | Đạt | Có API trạng thái học sinh, tổng hợp sự kiện, timeline và metadata/quyền truy cập ảnh. |

## Trạng thái triển khai

- **Tổng thể:** Một phần
- **Kiểm tra FE (`npx tsc --noEmit`, build):** Không chạy trong tác vụ viết tài liệu này.
- **BE tests (`mvnw test` / targeted):** API test suite đã chạy thành công sau khi cập nhật schema H2 (`.\\gradlew.bat test`, `BUILD SUCCESSFUL`). Không chạy lại trong lúc viết tài liệu.
- **Tiêu chí còn thiếu/một phần:** Phát hiện tin cậy chia màn hình/ứng dụng khác; đồng bộ khóa giữa cập nhật chính sách của giáo viên và lúc học sinh bắt đầu; chính sách lưu giữ/xóa bằng chứng.
- **Khác với kế hoạch:** Tín hiệu do trình duyệt học sinh báo lên. Chưa có agent hệ điều hành hoặc chức năng quay/chia sẻ màn hình.

## Luồng hiện tại

1. **Giáo viên cấu hình bài giao.** Bài thi có ba tùy chọn độc lập `monitorTab`, `monitorCamera` và `monitorFullscreen`. Bài practice không dùng yêu cầu giám sát phòng thi.
2. **Học sinh mở trang kiểm tra trước bài.** Trang này giải thích các yêu cầu, xin quyền camera nếu cần, kiểm tra khuôn mặt/mắt qua MediaPipe và yêu cầu toàn màn hình nếu được bật. Bài thi chỉ bắt đầu khi các yêu cầu bắt buộc đạt.
3. **Attempt bắt đầu.** Trong lúc attempt đang chạy, các hook trình duyệt theo dõi tín hiệu đã bật. Khung hình camera được phân tích cục bộ; luồng video thông thường không được gửi lên API.
4. **Tín hiệu được lưu.** Client gửi sự kiện đến API. Dữ liệu có `observedAt`, `receivedAt` do máy chủ đặt, ID chống ghi trùng, thời lượng tùy chọn và metadata tín hiệu có giới hạn. Service kiểm tra quyền sở hữu học sinh, trạng thái attempt, chế độ exam, loại giám sát được bật, thời điểm, signal và giới hạn số sự kiện.
5. **Trình làm bài tạm khóa khi mất yêu cầu bắt buộc.** Thoát toàn màn hình, mất camera, mất khuôn mặt hoặc bộ nhận diện lỗi khiến trình soạn bài thành chỉ đọc và hiện hộp thoại khôi phục. Học sinh phải khôi phục yêu cầu để tiếp tục.
6. **Giáo viên xem lớp.** API giáo viên trả trạng thái học sinh, tổng hợp sự kiện, timeline có phân trang, metadata bằng chứng và URL ảnh có thời hạn ngắn. Các lần truy cập ảnh được ghi audit.
7. **Nộp bài chờ gửi log.** Trước khi nộp bình thường, client chờ các log đang gửi và thử lại log lỗi. Nếu vẫn chưa gửi được, thao tác nộp bình thường bị chặn kèm thông báo thử lại; nộp do hết giờ đi theo nhánh xử lý riêng.

## Loại tín hiệu và bằng chứng

### Tín hiệu trình duyệt và thiết bị

- Tab: `tab_hidden`, `tab_visible`.
- Focus cửa sổ: `focus_lost`, `focus_returned`.
- Toàn màn hình: `fullscreen_exited`, `fullscreen_entered`.
- Camera: `camera_started`, `camera_stopped`, `camera_interrupted`, `camera_recovered`.
- Khuôn mặt và hướng mặt: `face_not_detected`, `face_detected`, `head_turned_away`, `head_returned`, `multiple_faces`, `face_count_normal`.
- Mắt và hướng nhìn: `gaze_away`, `gaze_returned`, `eyes_closed`, `eyes_opened`, `eyes_not_detected`, `eyes_detected`.

Ngưỡng hiện tại là 500 ms giữa các frame nhận diện, 2 giây để ghi nhận mất khuôn mặt và 5 giây cho nhiều khuôn mặt, quay mặt, nhìn lệch và mắt nhắm/không nhận diện được. Có thể cấu hình lại qua biến `VITE_PROCTOR_*` của ứng dụng học sinh.

### Bằng chứng và quyền riêng tư

- Nhận diện mặt và mắt chạy trên thiết bị học sinh bằng MediaPipe. Giao diện thông báo video không được quay hoặc tải lên. Runtime/model MediaPipe được tải từ máy chủ bên ngoài; nội dung đồng ý cũng nêu dữ liệu sử dụng/hiệu năng có thể được gửi đến Google.
- Khi phát hiện nhiều khuôn mặt kéo dài qua ngưỡng, client chụp tối đa ba ảnh tĩnh. API chỉ nhận JPEG/PNG, tối đa 5 MB mỗi ảnh và giới hạn kích thước/số pixel.
- Ảnh được tải lên Cloudinary dưới dạng asset xác thực. Giáo viên nhận URL truy cập hết hạn sau 5 phút. Các lần truy cập ảnh được ghi vào bảng audit.
- Hệ thống lưu tín hiệu giám sát và ảnh bằng chứng, không lưu video liên tục. Chức năng tự động lưu giữ/xóa dữ liệu chưa được triển khai trong phần này.
- Tín hiệu là thông tin để giáo viên xem xét, không phải kết luận gian lận tự động. Vì nhận diện chạy trên trình duyệt, client có chủ ý gian lận có thể chặn hoặc giả tín hiệu; máy chủ kiểm tra cấu trúc và quyền sở hữu nhưng không thể chứng minh trình duyệt thực sự quan sát được sự kiện.

## API hiện tại

| Endpoint | Method | Mục đích |
|---|---|---|
| `/api/student/attempts/{attemptId}/proctor-events` | POST | Ghi sự kiện hợp lệ cho attempt exam đang chạy của học sinh đăng nhập. |
| `/api/student/attempts/{attemptId}/proctor-events/{eventId}/evidence` | POST | Tải ảnh tĩnh lên cho sự kiện `multiple_faces`. |
| `/api/teacher/assignments/{assignmentId}/proctor-events` | GET | Timeline có phân trang/lọc theo học sinh, loại, ảnh bằng chứng và thời gian. |
| `/api/teacher/assignments/{assignmentId}/proctoring/summary` | GET | Tổng hợp số sự kiện/ảnh theo loại, tùy chọn theo học sinh. |
| `/api/teacher/assignments/{assignmentId}/proctoring/students` | GET | Trạng thái attempt, camera, số tín hiệu bất thường và thời điểm sự kiện gần nhất của học sinh. |
| `/api/teacher/assignments/{assignmentId}/proctor-events/{eventId}/evidence` | GET | Metadata bằng chứng của một sự kiện. |
| `/api/teacher/assignments/{assignmentId}/proctor-events/{eventId}/evidence/{evidenceId}/access` | GET | URL truy cập ảnh có thời hạn ngắn và có audit. |

## Thay đổi file

Đây là tài liệu giải thích hệ thống, không sửa code ứng dụng. Các phần triển khai được mô tả nằm chủ yếu tại:

| Trạng thái | Khu vực file | Mô tả |
|---|---|---|
| Tham khảo | `apps/web-student/src/features/pre-exam/` | UI kiểm tra trước bài và trạng thái sẵn sàng. |
| Tham khảo | `apps/web-student/src/features/proctoring/` | Theo dõi camera, mặt/mắt, tab/focus/toàn màn hình và API client. |
| Tham khảo | `apps/web-student/src/features/writing/` | Khóa phần làm bài và chờ gửi log trước khi nộp. |
| Tham khảo | `apps/api/src/main/java/com/wisefi/api/proctor/` | API sự kiện/bằng chứng của học sinh và service xem xét của giáo viên. |
| Tham khảo | `apps/api/src/main/java/com/wisefi/api/assignment/` | Chính sách giám sát và thu hồi bài giao. |
| Tham khảo | `apps/api/src/main/resources/db/migration/V15__*` đến `V20__*` | Schema monitoring, bằng chứng, loại sự kiện và quản lý bài đã giao. |
| Tham khảo | `apps/web-teacher/src/features/proctoring/` | UI trạng thái học sinh, tổng hợp/timeline và xem bằng chứng. |

## Kết quả review

- **Kết luận:** Request changes (theo review thay đổi SCRUM-24 đã merge)
- **Mức đáp ứng AC:** AC-1 Đạt, AC-2 Đạt, AC-3 Đạt, AC-4 Đạt, AC-5 Một phần, AC-6 Đạt, AC-7 Một phần, AC-8 Đạt.

### Findings

**Medium**
- `apps/api/src/main/java/com/wisefi/api/assignment/service/ExamAssignmentService.java:91` và `apps/api/src/main/java/com/wisefi/api/writing/service/WritingDraftService.java:373` - luồng giáo viên khóa assignment còn luồng học sinh bắt đầu attempt không lấy cùng khóa; hai thao tác đồng thời có thể làm học sinh bắt đầu với chính sách cũ trong khi giáo viên đổi cấu hình hoặc thu hồi. Cần khóa/đọc lại assignment khi chuyển attempt sang bắt đầu và thêm integration test đồng thời.
- `apps/web-student/src/features/proctoring/use-exam-tab-monitoring.js:51` - tín hiệu visibility/focus của trình duyệt không đảm bảo phát hiện chia màn hình khi cửa sổ bài thi vẫn hiển thị và đang focus. Cần giới hạn mô tả ở tín hiệu tab/focus hoặc duyệt một cơ chế riêng.

## Kết quả kiểm thử

### Unit/Build Tests
- **Lệnh:** `cd apps/api && .\\gradlew.bat test`
- **Kết quả:** Đạt sau khi schema fixture H2 được đồng bộ với các cột `assignments` hiện tại. Đây là kết quả xác minh trên nhánh monitoring trước khi merge; không chạy lại khi viết tài liệu.

### API Tests

| Endpoint | Method | Mong đợi | Thực tế | Kết quả |
|---|---|---|---|---|
| API giám sát của học sinh và giáo viên | POST / GET | Được bao phủ bởi controller/service tests và API suite. | Toàn bộ API suite hoàn thành thành công sau khi sửa fixture. | Đạt |

## Việc cần làm tiếp

- Đồng bộ khóa giữa cập nhật chính sách assignment và tạo attempt để quy tắc “chỉ đổi trước khi bắt đầu” đúng trong trường hợp đồng thời.
- Quyết định sản phẩm chỉ cam kết tín hiệu tab/focus/toàn màn hình hay đầu tư cơ chế chia sẻ màn hình/native rõ ràng cho split screen và ứng dụng bên ngoài.
- Quy định thời hạn lưu, xóa ảnh bằng chứng và dọn asset trên Cloudinary.
- Thử nghiệm ngưỡng nhận diện trên nhiều loại camera/ánh sáng và xem lại false positive trước khi triển khai rộng.
