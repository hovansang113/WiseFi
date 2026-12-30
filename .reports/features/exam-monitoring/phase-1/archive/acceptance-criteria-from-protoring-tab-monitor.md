# Tiêu chí chấp nhận — Giai đoạn 1 theo dõi chuyển tab

## Phạm vi

Chỉ theo dõi tab visibility của student exam attempt đang hoạt động. Không làm editor, dữ liệu câu hỏi, autosave đáp án, camera, Face Landmarker, API backend hoặc teacher event page.

## Tiêu chí

1. **Given** học sinh đang ở editor của bài exam có trạng thái `in_progress` và `attemptId`, **when** document chuyển sang hidden, **then** adapter ghi đúng một `tab_hidden` event.
2. **Given** một `tab_hidden` event đang mở, **when** document trở lại visible, **then** adapter ghi đúng một `tab_visible` event liên kết với hidden event tương ứng.
3. **Given** document đã hidden hoặc visible, **when** trạng thái đó được phát lặp, **then** không tạo event trùng.
4. **Given** route unmount, **when** component bị tháo, **then** listener `visibilitychange` được gỡ.
5. **Given** assignment ở pre-exam, không phải exam, không `in_progress` hoặc thiếu `attemptId`, **when** route render, **then** monitoring không khởi động và không tạo fake attempt ID.
6. **Given** môi trường production, **when** app chạy, **then** dev mock adapter không ghi event và không hiển thị thông báo rằng server đã nhận event.
7. **Given** môi trường dev, **when** event được ghi, **then** thông báo nói rõ dữ liệu chỉ lưu cục bộ trong phiên trình duyệt và không tự kết luận vi phạm.

## Kết quả review hiện tại

- Reviewer verdict: Approve; không còn finding chặn sau khi gate monitoring vào active attempt.
- Build/test chưa chạy.

