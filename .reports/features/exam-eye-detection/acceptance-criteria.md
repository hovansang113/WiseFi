# Exam eye detection — Acceptance Criteria

## Tiếng Việt

| # | Tiêu chí | Kết quả mong đợi |
|---|---|---|
| AC1 | Assignment bật camera và học sinh bắt đầu pre-check | Hệ thống xác minh khuôn mặt cùng landmarks của cả hai mắt; yêu cầu cả hai mắt mở rõ trong các mẫu camera trước khi cho vào bài. |
| AC2 | Học sinh chớp mắt bình thường khi thi | Không ghi event mắt nhắm nếu trạng thái chỉ kéo dài ngắn hơn ngưỡng cấu hình. |
| AC3 | Mắt nhắm liên tục hoặc không nhận diện được landmarks mắt quá ngưỡng | Gửi event `eyes_closed` hoặc `eyes_not_detected` có thời điểm, gắn với attempt; khi khôi phục gửi event tương ứng. |
| AC4 | Giáo viên xem nhật ký theo học sinh | Có thể lọc và xem các event mắt cùng các tín hiệu giám sát khác. |
| AC5 | Bảo vệ riêng tư | Eye landmarks được xử lý trên thiết bị; không tải ảnh mắt hoặc video lên backend. |

## English

| # | Criterion | Expected result |
|---|---|---|
| AC1 | Camera is enabled and the student starts pre-check | Verify the face and both eye landmarks; require both eyes to be visibly open in camera samples before admission. |
| AC2 | The student blinks normally during an exam | Do not record a closed-eye event when the state lasts less than the configured threshold. |
| AC3 | Eyes stay closed or eye landmarks remain unavailable beyond the threshold | Send timestamped `eyes_closed` or `eyes_not_detected` events linked to the attempt; send a corresponding recovery event when detected again. |
| AC4 | The teacher views student-filtered monitoring logs | Eye events appear alongside the other monitoring signals. |
| AC5 | Protect student privacy | Eye landmarks are processed on-device; no eye images or video are uploaded. |
