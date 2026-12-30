# Acceptance Criteria: Exam Monitoring and Submission Log

## English

| # | Acceptance criterion | Status | Notes |
|---|---|---|---|
| AC-1 | A newly registered student can sign in, join a classroom, and see an assigned exam. | Done | Verified in Edge. Student joined `TEST` using the class invitation code and saw `kkkkkkk`. |
| AC-2 | Monitoring events sent during an exam are delivered before the attempt is finalized. | Done | Submission waits for in-flight event deliveries and retries failed deliveries with their original idempotency keys. |
| AC-3 | A failed monitoring event keeps manual submission from silently finalizing without the log. | Done | Manual submission shows the delivery error and can be retried. Timed submission remains allowed after waiting for in-flight deliveries. |
| AC-4 | Face-event evidence upload work already started is included in the pre-submission flush. | Done | Multiple-face event and evidence upload workflow are tracked until completion. |
| AC-5 | A camera-required exam keeps camera enforcement and face signal collection active and the teacher can review persisted events. | Partial | The available assigned exam required fullscreen but explicitly did not require a camera. The existing assignment was immutable/already assigned, so a camera-enabled runtime attempt could not be created in this test. |

## Tiếng Việt

| # | Tiêu chí chấp nhận | Trạng thái | Ghi chú |
|---|---|---|---|
| AC-1 | Học sinh mới đăng ký có thể đăng nhập, tham gia lớp và thấy bài thi đã giao. | Đạt | Đã kiểm tra trên Edge. Tài khoản mới tham gia lớp `TEST` bằng mã mời và thấy bài `kkkkkkk`. |
| AC-2 | Các sự kiện giám sát được gửi trong lúc thi phải hoàn tất trước khi chốt bài. | Đạt | Luồng nộp bài chờ các request log đang chạy và thử gửi lại log lỗi với cùng mã idempotency. |
| AC-3 | Log giám sát gửi lỗi không được bị bỏ qua âm thầm khi học sinh nộp thủ công. | Đạt | Nộp thủ công báo lỗi gửi log và cho phép thử lại. Khi hết giờ, hệ thống vẫn chờ các log đang gửi nhưng không chặn nộp tự động nếu mạng lỗi. |
| AC-4 | Tác vụ tải ảnh bằng chứng đã bắt đầu phải được tính vào bước chờ log trước khi nộp. | Đạt | Sự kiện nhiều khuôn mặt và tác vụ tải ảnh bằng chứng được theo dõi đến khi kết thúc. |
| AC-5 | Bài thi yêu cầu camera phải giữ enforcement camera, thu tín hiệu khuôn mặt và cho giáo viên xem log đã lưu. | Một phần | Bài đã giao sẵn chỉ yêu cầu toàn màn hình và ghi rõ không yêu cầu camera. Bài này đã bất biến/được giao rồi nên không thể tạo lượt chạy camera trên cùng assignment trong lần kiểm thử. |
