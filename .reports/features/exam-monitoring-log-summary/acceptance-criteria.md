# Exam monitoring log summary — Acceptance Criteria

## Tiếng Việt

| # | Tiêu chí | Kết quả mong đợi |
|---|---|---|
| AC1 | Giáo viên mở nhật ký assignment hoặc chọn một học sinh | Hiện tổng số tín hiệu và ảnh; số liệu lấy từ toàn bộ event phù hợp, không bị giới hạn bởi 25 mục của một trang. |
| AC2 | Nhật ký được chia theo loại | Có nhóm riêng cho tab/cửa sổ, fullscreen, camera, khuôn mặt/mắt/hướng nhìn và chia sẻ màn hình; mỗi nhóm hiển thị tổng số lần. |
| AC3 | Giáo viên nhấn “Chi tiết” ở một nhóm | Bung danh sách loại event và số lần; chọn một loại mới tải timeline phân trang cho loại đó. Mặc định không hiện tất cả timeline. |
| AC4 | Giáo viên mở nhóm ảnh bằng chứng | Hiện riêng tổng số ảnh; nút mở chi tiết chỉ trả event có ảnh, ảnh được tải riêng qua quyền truy cập hiện có. |
| AC5 | Giáo viên chọn học sinh khác | Summary và timeline chỉ tính log của học sinh đã chọn; chọn “Cả lớp” trở về summary assignment. |
| AC6 | MediaPipe phát hiện face/eye/head/gaze signals | Các event đang hỗ trợ được giữ nguyên và phân loại đúng; không lưu video hoặc ảnh mới chỉ để tạo summary. |

## English

| # | Criterion | Expected result |
|---|---|---|
| AC1 | Teacher opens assignment logs or selects one student | Show total signal and image counts, aggregated across all matching events rather than the current 25-item page. |
| AC2 | Logs are grouped by type | Separate tab/window, fullscreen, camera, face/eyes/gaze, and screen-sharing groups, each with a total count. |
| AC3 | Teacher clicks a group’s details control | Expand event-type counts; selecting a type loads its paginated timeline. The full timeline is hidden by default. |
| AC4 | Teacher opens image evidence | Show image count separately; details return only events with evidence and use existing protected image access. |
| AC5 | Teacher selects another student | Summary and timeline are scoped to that student; “All students” returns to assignment-wide summary. |
| AC6 | MediaPipe produces face/eye/head/gaze signals | Existing supported events remain unchanged and are grouped correctly; no video or new image is stored for the summary. |
