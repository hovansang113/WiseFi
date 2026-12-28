# Exam monitoring and per-student teacher review — Acceptance Criteria

## Vietnamese

| # | Tiêu chí | Kết quả mong đợi |
|---|---|---|
| AC1 | Assignment Exam có bật giám sát; học sinh mở assignment | Màn hình chính sách nêu rõ camera, tab/focus, fullscreen và dữ liệu sự kiện. Nêu rõ web không đọc tên ứng dụng bên ngoài hoặc nội dung màn hình. |
| AC2 | Assignment bật camera; học sinh cho phép camera và bắt đầu | Camera hoạt động, pre-check khuôn mặt hoàn tất, trạng thái giám sát được xác nhận rồi mới mở bài. Fullscreen được yêu cầu nếu assignment bật. |
| AC3 | Assignment bật camera; học sinh từ chối camera | Nội dung bị chặn, hiển thị hướng dẫn cấp quyền camera. |
| AC4 | Học sinh chuyển tab hoặc cửa sổ trong khi thi | Lưu event có thời điểm; khi quay lại, event cặp lưu duration. Giáo viên thấy counter theo học sinh. |
| AC5 | Học sinh rời focus hoặc thoát fullscreen | Ghi nhận loại, thời điểm và duration khi quay lại; tăng counter. Split-screen/tên app chỉ được phản ánh gián tiếp qua tín hiệu browser, không xác nhận chính xác. |
| AC6 | Giáo viên mở nhật ký assignment đang thi | Roster mỗi học sinh hiển thị camera active/inactive/unknown/not-required và anomaly count; dữ liệu refresh mỗi 5 giây. Chọn học sinh để lọc timeline. |
| AC7 | Phát sinh monitoring event | Event có thời gian và liên kết đến attempt, từ đó xác định assignment và học sinh; lọc timeline không trả log của học sinh khác. |
| AC8 | Bảo vệ riêng tư | Không ghi/lưu video camera. Hệ thống vẫn lưu ảnh tĩnh khi phát hiện nhiều khuôn mặt theo yêu cầu trước đó; cần xác nhận nếu tiêu chí “chỉ log sự kiện” cấm cả ảnh tĩnh. |

## English

| # | Criterion | Expected result |
|---|---|---|
| AC1 | An Exam assignment has monitoring enabled and a student opens it | The policy screen explains camera, tab/focus, fullscreen, and event data. It states that the web app cannot read external app names or screen contents. |
| AC2 | Camera monitoring is enabled; the student grants camera access and starts | Camera runs, face readiness completes, and monitoring is confirmed before exam content opens. Fullscreen is required when enabled on the assignment. |
| AC3 | Camera monitoring is enabled; the student denies access | Exam content stays blocked with clear camera permission guidance. |
| AC4 | The student changes tab or window during the exam | A timestamped event is stored; a paired return event stores elapsed duration. The teacher sees a per-student counter. |
| AC5 | The student loses window focus or exits fullscreen | Store event type and time, and duration on return; increment the counter. Split-screen/app detection is only represented by browser signals and cannot be confirmed precisely. |
| AC6 | The teacher opens the assignment review while an exam is ongoing | Each enrolled student shows camera active/inactive/unknown/not-required and anomaly count; data refreshes every five seconds. Selecting a student filters the timeline. |
| AC7 | A monitoring event occurs | The timestamped event links to an attempt, which identifies the assignment and student; filtering does not return another student's events. |
| AC8 | Protect student privacy | Camera video is not recorded or stored. Still-image evidence for multiple faces remains from the earlier explicit requirement; confirm whether “event logs only” also prohibits still images. |
