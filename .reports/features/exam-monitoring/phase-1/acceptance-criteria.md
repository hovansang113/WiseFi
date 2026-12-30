# Acceptance criteria — Phase 1: theo dõi chuyển tab

1. **Given** student đang ở editor của exam có trạng thái `in_progress` và `attemptId`, **when** document trở thành hidden, **then** ghi đúng một `tab_hidden` event.
2. **Given** hidden event đang mở, **when** document visible trở lại, **then** ghi một `tab_visible` liên kết với event hidden.
3. Lặp cùng một visibility state không tạo event trùng.
4. Route unmount gỡ listener `visibilitychange`.
5. Pre-exam, practice, attempt thiếu ID hoặc không `in_progress` không bật monitoring.
6. Dev mock ghi event cục bộ và nói rõ chưa gửi server; production mặc định không bật mock.
7. Monitoring không tự kết luận vi phạm hoặc kết thúc attempt.

