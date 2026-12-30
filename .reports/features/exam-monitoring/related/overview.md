# WiseFi: QR tham gia lớp và giám sát bài thi

- **Type:** Feature review and system overview
- **Scope:** Full-stack
- **Branch:** `feature/exam-monitoring-stage-4`
- **Date:** 2026-12-28
- **Status:** Done — tổng hợp hoàn tất và hai finding Medium đã được sửa
- **Report path:** `.reports/features/exam-monitoring/related/overview.md`

## Summary

Tài liệu mô tả luồng tạo và sử dụng QR mời học sinh tham gia lớp, cùng luồng giám sát trong bài thi: giáo viên chọn yêu cầu trên assignment, ứng dụng học sinh theo dõi trạng thái tab/camera/fullscreen và tín hiệu khuôn mặt, backend lưu sự kiện và ảnh tĩnh, giáo viên xem timeline và bằng chứng. Review phát hiện và sửa hai lỗi: fullscreen bị yêu cầu ngoài cấu hình assignment, và giám sát chưa bật ngay sau khi attempt đầu tiên được tạo.

## Review results

- **Verdict:** Approve (static review after the fix)
- **Review method:** Static review of current worktree
- **Tests/build:** Không chạy lại trong lượt này
- **QR flow:** Không thấy finding cần sửa trong luồng tạo, cấp QR và tham gia lớp đã đọc.
- **Monitoring flow:** Hai finding Medium đã sửa: fullscreen theo cờ assignment và route nhận attempt vừa tạo để bật giám sát ngay lần vào editor đầu tiên.

### Findings

**Medium — fullscreen từng bị yêu cầu cho mọi exam; đã sửa**

- `pre-exam-page.jsx` giờ chỉ gọi `requestFullscreen()` khi `info.monitorFullscreen === true`.
- `assignment-list.jsx` giờ chỉ yêu cầu fullscreen khi resume nếu `item.monitorFullscreen === true`.
- Assignment chỉ bật camera hoặc theo dõi tab không còn bị ràng buộc fullscreen ở hai điểm này.
- Test tự động chưa chạy trong lượt này.

**Medium — monitoring chưa nhận attempt mới khi vào editor lần đầu; đã sửa**

- Trước đây `useWritingDraft` tạo attempt trong `WritingEditorPage`, trong khi `StudentAssignmentRoute` chỉ bật hook giám sát theo trạng thái assignment cũ.
- `useWritingDraft` giờ phát callback khi API trả attempt; `WritingEditorPage` chuyển callback đó lên route cha để route dùng attempt ID/trạng thái vừa tạo.
- Camera, tab và fullscreen được khởi động theo assignment ngay sau khi attempt chuyển sang `in_progress`, không cần học sinh tải lại dashboard.

## 1. Luồng tạo QR tham gia lớp

### 1.1 Giáo viên tạo lớp

1. Teacher web gửi yêu cầu tạo lớp đến API lớp học.
2. `ClassroomService` tạo mã mời gồm 8 ký tự từ alphabet loại bỏ các ký tự dễ nhầm.
3. Backend lưu mã tra cứu dạng HMAC-SHA256 và bản mã AES-256-GCM cùng nonce/version. Mã rõ được trả về cho giáo viên để hiển thị hoặc chia sẻ.
4. Backend tạo URL dạng `{WISEFI_STUDENT_BASE_URL}/join?code=...`, mã hóa query parameter, rồi dùng ZXing tạo QR 256×256 SVG và trả SVG dưới dạng data URI.
5. Teacher web hiển thị QR cùng mã lớp. Ở trang chi tiết lớp, QR được tải qua endpoint riêng có `Cache-Control: no-store`; controller chỉ trả dữ liệu khi JWT là teacher và classroom thuộc giáo viên đó.

### 1.2 Học sinh quét và tham gia

1. Quét QR mở route `/join?code=...` trên student web.
2. Route chuẩn hóa mã, lưu tạm vào `sessionStorage`, sau đó điều hướng về dashboard. Đây là bước điền sẵn mã; chưa tự thêm học sinh vào lớp.
3. Học sinh đăng nhập và gửi mã qua `POST /api/student/classes/join`.
4. Backend chuẩn hóa và kiểm tra định dạng mã, xác nhận tài khoản có role `student` và trạng thái `active`, tìm lớp theo HMAC hash (có fallback cho mã legacy), từ chối lớp đã khóa hoặc học sinh đã là thành viên, rồi tạo membership.

### 1.3 Cấu hình và lưu ý

- `WISEFI_STUDENT_BASE_URL` cần trỏ đến student web phù hợp môi trường; mặc định local là `http://localhost:5174`.
- `WISEFI_CLASSROOM_INVITE_ENCRYPTION_KEY` là cấu hình bắt buộc của backend; giá trị Base64 phải giải mã thành 32 byte.
- Mã lớp là thông tin mời tham gia. QR và mã rõ chỉ nên trả cho chủ lớp đã xác thực; endpoint QR hiện đặt `no-store`.

## 2. Luồng giám sát bài thi

### 2.1 Giáo viên cấu hình khi giao đề

Trong hộp thoại giao đề, teacher web có các lựa chọn độc lập:

- `monitorTab`: ghi nhận học sinh rời/quay lại tab.
- `monitorCamera`: yêu cầu camera hoạt động liên tục trong attempt.
- `monitorFullscreen`: yêu cầu fullscreen và chặn tiếp tục cho đến khi khôi phục.

Backend chỉ giữ các cờ này cho mode `EXAM`; assignment `PRACTICE` không được bật các yêu cầu giám sát. Các cờ được lưu ở `assignments` và trả về cho student web qua dữ liệu assignment/pre-exam.

### 2.2 Bắt đầu và giữ trạng thái giám sát

1. Student web nạp thông tin pre-exam. Khi editor gọi API tạo/tiếp tục attempt, response được chuyển lên route cha; hook chỉ hoạt động khi assignment là exam, attempt đang `in_progress`, và attempt ID có thật.
2. Khi camera được yêu cầu, ứng dụng yêu cầu quyền video sau thao tác của học sinh; không xin audio. Luồng camera được gắn vào editor và theo dõi `mute`, `unmute`, `ended`.
3. Khi camera bị từ chối/ngắt hoặc bị tắt, UI đặt attempt ở trạng thái tạm khóa. Học sinh phải bật lại camera để tiếp tục.
4. Khi tab bị ẩn, ứng dụng ghi transition nếu `monitorTab` bật. Khi fullscreen thoát, ứng dụng yêu cầu khôi phục fullscreen nếu `monitorFullscreen` bật.
5. Face Landmarker chạy trong trình duyệt sau khi camera đang hoạt động, flag bật và học sinh đồng ý riêng. Theo ngưỡng thời gian, ứng dụng ghi các transition như không thấy mặt, quay mặt, nhìn lệch và nhiều khuôn mặt. Đây là tín hiệu để giáo viên xem xét, không tự kết luận gian lận.

Fullscreen khi bắt đầu và tiếp tục bài thi hiện được gate bằng `monitorFullscreen` ở cả `pre-exam-page.jsx` và `assignment-list.jsx`. Attempt mới được chuyển từ editor lên route cha để giám sát bắt đầu ngay.

### 2.3 Ghi sự kiện và ảnh tĩnh

- Student web gửi sự kiện đến `POST /api/student/attempts/{attemptId}/proctor-events` với `clientEventId`, loại sự kiện, thời điểm quan sát và metadata giới hạn.
- Backend xác nhận JWT student, quyền sở hữu attempt, trạng thái `in_progress`, mode exam, cờ giám sát tương ứng, thời điểm hợp lệ và giới hạn tần suất; `clientEventId` giúp retry idempotent.
- Sự kiện được lưu trong `proctor_events`. FE retry tối đa ba lần; nếu thất bại UI báo rằng log chưa được lưu trên server.
- Chỉ khi có tín hiệu `multiple_faces`, FE chụp ảnh JPEG tĩnh để làm bằng chứng. Không ghi hoặc tải video.
- `POST /api/student/attempts/{attemptId}/proctor-events/{eventId}/evidence` chỉ nhận JPEG/PNG; backend kiểm tra nội dung ảnh, giới hạn 5 MiB, kích thước cạnh tối đa 4096 px, tổng tối đa 12 triệu pixel và tối đa 3 ảnh cho mỗi event.
- Ảnh được tải lên Cloudinary ở chế độ authenticated/private. Database chỉ lưu metadata, hash và public ID để truy xuất; không lưu video.

### 2.4 Giáo viên xem timeline và bằng chứng

- Trang review mở từ assignment trong lớp: `/classes/:classId/assignments/:assignmentId/monitoring`.
- API trả timeline có phân trang, lọc theo loại sự kiện/thời gian; teacher phải là chủ lớp/assignment.
- Metadata ảnh được tải riêng. Khi giáo viên mở ảnh, backend kiểm tra lại quan hệ assignment → attempt → event → evidence và cấp URL Cloudinary có thời hạn 5 phút.
- Việc cấp, từ chối hoặc lỗi truy cập ảnh được ghi vào bảng audit. `WISEFI_PROCTOR_REVIEW_ENABLED` điều khiển trang/API review; không tắt luồng ghi nhận sự kiện của attempt.

## 3. Thành phần mã chính

| Phần | File chính | Vai trò |
|---|---|---|
| QR tạo và mã hóa | `../../../../apps/api/src/main/java/com/wisefi/api/class_management/service/ClassroomService.java`, `JoinCodeCipher.java`, `QrCodeGenerator.java` | Tạo mã mời, lưu hash/bản mã, tạo URL và SVG QR. |
| QR hiển thị | `../../../../apps/api/src/main/java/com/wisefi/api/dashboard/controller/TeacherDashboardController.java`, `apps/web-teacher/src/features/dashboard/api/dashboard-api.js`, `class-detail-page.jsx` | Cấp QR riêng cho teacher sở hữu lớp và hiển thị. |
| Học sinh tham gia lớp | `../../../../apps/web-student/src/app/app.jsx`, `features/dashboard/lib/join-code.js`, `features/dashboard/api/student-classroom-api.js`, `apps/api/src/main/java/com/wisefi/api/class_management/service/ClassroomJoinService.java` | Nhận link QR, điền mã và tạo membership. |
| Cấu hình assignment | `../../../../apps/web-teacher/src/features/exams/pages/teacher-exam-page.jsx`, `apps/api/src/main/java/com/wisefi/api/assignment/service/ExamAssignmentService.java` | Chọn và lưu các cờ giám sát. |
| Giám sát phía học sinh | `../../../../apps/web-student/src/features/proctoring`, `features/pre-exam/`, `features/dashboard/components/assignment-list.jsx` | Camera, Face Landmarker, tab/fullscreen, event delivery và resume gate. |
| Lưu sự kiện/ảnh | `../../../../apps/api/src/main/java/com/wisefi/api/proctor/controller`, `service/`, `repository/`, `V15__add_proctor_monitoring_schema.sql` | Xác thực và lưu event, validate ảnh, tích hợp Cloudinary. |
| Giáo viên review | `../../../../apps/web-teacher/src/features/proctoring`, `apps/api/src/main/java/com/wisefi/api/proctor/service/TeacherProctorReviewService.java`, `TeacherProctorReviewController.java`, `V16__proctor_teacher_review_access_audit.sql` | Timeline, metadata/bằng chứng và audit quyền truy cập. |

## 4. Cấu hình và việc còn lại

- Cần cấu hình `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` để tải/xem ảnh bằng chứng; thiếu cấu hình thì event vẫn có thể được ghi, nhưng upload ảnh trả unavailable.
- Cần xác nhận retention và quy trình xóa ảnh/sự kiện/audit trước rollout rộng.
- Cần pilot nhiều webcam/ánh sáng để hiệu chỉnh ngưỡng và đánh giá false positives.
- Cần chạy kiểm tra UI cho exam bật/tắt fullscreen khi có tài khoản teacher/student test.

## Testing results

- Review mã và tài liệu: hoàn tất bằng static review; finding Medium đã sửa và đọc lại hai điều kiện.
- Student web build: `apps/web-student/node_modules/.bin/vite.cmd build` — Pass.
- Migration recovery: khôi phục V10 về nội dung đã áp dụng, chạy Flyway `repair`, sau đó rebuild/restart API.
- Flyway history local: V10, V11 và V12 đều `success=1`; API `/actuator/health` trả `UP`.
- Postcheck V11: số assignment lệch giữa `monitor_camera` và `recording_required` là 0; bảng `proctor_evidence` và cột `proctor_events.client_event_id` đã có.
- Unit/build/browser test: chưa chạy lại trong lượt tổng hợp này.
