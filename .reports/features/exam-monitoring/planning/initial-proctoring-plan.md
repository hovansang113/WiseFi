# Kế hoạch triển khai giám sát thi

- Feature: Chống gian lận trong kỳ thi bằng ghi nhận tín hiệu
- Repo: WiseFi
- Ngày: 2026-12-23
- Trạng thái: Giai đoạn 1 đã hoàn tất; các giai đoạn sau chưa triển khai
- Thiết kế tham khảo: [WiseFi AI Feedback — MVP v0.1](https://www.figma.com/design/IAbTjTmGgZV9xJoc3N3XxC/WiseFi-AI-Feedback-%E2%80%94-MVP-v0.1--UI---Design-System-?node-id=2-2)
- Frame student workspace: `ST-07 · Student Writing Workspace` (`71:445`)

## Mục tiêu

Ghi nhận các tín hiệu có thể cần giáo viên xem xét: rời tab/cửa sổ, camera bị gián đoạn và trạng thái khuôn mặt theo ngưỡng cấu hình. Tín hiệu không tự kết luận gian lận, trừ điểm hoặc tự kết thúc bài thi.

Phạm vi code chỉ gồm monitoring. Bài mock, pre-exam, timer, editor, câu trả lời và chấm điểm là ngữ cảnh/điểm nối do teammate phụ trách; không xây lại trong feature này.

## Hiện trạng WiseFi

- Student app đã có route `/assignments/:assignmentId/*`; editor/pre-exam hiện là handoff placeholder.
- Schema có `attempts` và `proctor_events`. Event hiện có: `tab_hidden`, `tab_visible`, `share_granted`, `share_stopped`, `share_interrupted`.
- Có entity `ProctorEventEntity`, chưa thấy controller/service proctor hoàn chỉnh.
- Figma link mở trang teacher; node học sinh phù hợp trong file là ST-07. Giai đoạn 1 chỉ chèn notice cho monitoring, không xây editor theo Figma.

## Kiến trúc

```text
Exam editor + active attempt
  -> Proctoring hook/controller (không phụ thuộc editor state)
      -> Event adapter (dev mock hiện tại | REST API sau này)
  -> Student status/notice qua props

REST API tương lai
  -> Spring proctor controller/service/repository
  -> proctor_events
  -> Teacher event review
```

Event được gắn với attempt; backend tương lai phải lấy student từ principal và kiểm tra quyền với attempt/assignment. Không gửi `studentId` làm căn cứ phân quyền.

## Lộ trình

### Giai đoạn 1 — Tab visibility (đã code)

- Theo dõi `visibilitychange` cho exam attempt đang `in_progress` trên editor route.
- Ghi cặp `tab_hidden`/`tab_visible`, dedupe state transition và cleanup listener khi rời route.
- Adapter mock chỉ bật ở dev; event chỉ lưu trong browser session/memory, chưa gọi backend.
- Pre-exam hoặc assignment không có `attemptId` không được theo dõi.

### Giai đoạn 2 — Camera permission và camera state

- Giải thích quyền camera, hiển thị trạng thái permission/preview.
- Theo dõi `MediaStreamTrack` bị dừng/mất và trạng thái hồi phục.
- Dừng tracks/cleanup resources khi attempt kết thúc hoặc rời route.
- Không gửi/lưu video ở scope này.

### Giai đoạn 3 — Face Landmarker signals

- Tích hợp model trong module proctoring riêng.
- Chỉ phát `face_not_detected`/`multiple_faces` sau threshold và debounce/hysteresis; không log từng frame.
- Tách feature flag, thử nghiệm thiết bị/ánh sáng và rà soát false positive trước rollout.
- Không triển khai gaze detection trong MVP.

### Giai đoạn 4 — Backend event persistence và authorization

- Tạo migration mới để mở rộng event types/fields cần thiết; đồng bộ check constraint/trigger.
- Thêm DTO, validation, repository, service và controller.
- Kiểm tra student sở hữu attempt, assignment bật loại monitoring đó, attempt state hợp lệ; thêm idempotency/dedupe.
- API đọc log chỉ cho teacher được giao assignment/class tương ứng.

### Giai đoạn 5 — Teacher review và rollout

- Hiển thị event detail theo attempt: loại, observed/received time, duration và context tối thiểu.
- Chốt retention, role access, cách xử lý ngoại lệ; pilot nhiều browser/thiết bị.
- Mở face events theo feature flag sau khi đánh giá độ chính xác.

## Khó khăn chính

| Khó khăn | Hướng xử lý |
|---|---|
| Browser có thể mất event khi đóng tab/mất mạng | Ghi event start, retry/idempotency ở backend sau này, ghi rõ giới hạn client. |
| False positive do thiết bị/ánh sáng | Threshold, hysteresis, device pilot và giáo viên review; không tự phạt. |
| Schema hiện giới hạn event types | Migration + trigger + entity + API phải đi cùng release. |
| UI teammate thay editor | Hook, adapter và notice nằm ngoài editor; ghép bằng props. |
| Camera lifecycle gây leak | Controller sở hữu tracks/listeners/model và cleanup khi route/attempt kết thúc. |

## Quyết định cần chốt trước giai đoạn 2+

- Camera bị từ chối hoặc không có thì tiếp tục, tạm dừng hay báo giáo viên?
- Threshold của face absence/multiple faces và loại event tab (pair hay duration).
- Retention và ai được xem event detail.
- Camera/face signals bật theo assignment config nào.

