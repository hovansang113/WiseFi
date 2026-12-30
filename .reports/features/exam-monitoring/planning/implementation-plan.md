# Kế hoạch triển khai giám sát thi

- Feature: Chống gian lận bằng ghi nhận tín hiệu để giáo viên xem xét
- Branch: `feature/exam-monitoring-stage-4`
- Trạng thái: Phase 1–3 đã merge vào `main`; Phase 4 đang triển khai theo codebase hiện tại
- Figma tham khảo: [WiseFi AI Feedback — MVP v0.1](https://www.figma.com/design/IAbTjTmGgZV9xJoc3N3XxC/WiseFi-AI-Feedback-%E2%80%94-MVP-v0.1--UI---Design-System-?node-id=2-2)
- Student workspace: `ST-07 · Student Writing Workspace` (`71:445`)

> Historical plan snapshot: this document describes the codebase before Phase 4 was implemented. The final Phase 4 outcome is in `../phase-4/report.md`.

## Mục tiêu và phạm vi

Ghi nhận tín hiệu tab/camera có thể cần giáo viên rà soát. Tín hiệu không tự kết luận gian lận, trừ điểm hoặc kết thúc bài thi. Bài thi, editor, timer, câu trả lời và chấm điểm do teammate phụ trách; feature này chỉ gắn monitoring qua route/props.

## Hiện trạng trong repo

- Teacher giao đề qua `POST /api/teacher/exams/versions/{id}/assignments`; dialog hiện có cờ `monitorTab` và `recordingRequired` (UI đang dùng cờ sau làm yêu cầu camera).
- Student pre-exam lấy `cameraRequired` từ `recording_required`, kiểm tra quyền camera trước khi bắt đầu; app dừng track trước khi mở editor và yêu cầu học sinh bật camera lại ở editor.
- `useExamTabMonitoring` hiện luôn yêu cầu resume khi rời fullscreen trong mọi exam attempt; Phase 4 sẽ tách fullscreen theo cờ assignment riêng.
- MySQL đã có `attempts` và `proctor_events`; event schema hiện gồm `tab_hidden`, `tab_visible`, `share_granted`, `share_stopped`, `share_interrupted`.
- Chưa có proctor event API. FE tab/camera/face adapters hiện chỉ ghi cục bộ trong dev.
- Face Landmarker hiện chỉ phát face absent/multiple faces; output facial transformation matrix chưa bật, chưa có head-turn/gaze signals.
- Không có Cloudinary SDK/service config trong API.
- Figma link mở teacher page; frame student liên quan là ST-07. Monitoring UI không phụ thuộc editor implementation.

## Các phase

### Phase 1 — Tab visibility (đã code)

- Chỉ chạy trên exam editor có attempt `in_progress` và `attemptId` thật từ host flow.
- Ghi hidden/visible transition cục bộ trong dev, dedupe và cleanup listener khi rời route.
- Không theo dõi pre-exam, practice hoặc attempt giả.

### Phase 2 — Camera permission và camera state (đã code)

- Camera chỉ mở sau thao tác rõ ràng của học sinh; yêu cầu video, không yêu cầu audio.
- Hiển thị preview cục bộ, trạng thái permission/thiết bị và hướng dẫn lỗi.
- Theo dõi track `mute`, `unmute`, `ended`; cho phép tắt camera và ghi rõ thao tác tắt thủ công trong mock log.
- Dừng tracks khi attempt/route đổi hoặc unmount. Không ghi, upload hay stream video.

### Phase 3 — Face Landmarker signals

- Tích hợp riêng trong module proctoring, bật bằng `VITE_ENABLE_PROCTORING_FACE_SIGNALS=true` trong dev.
- Chỉ chạy sau khi camera đã bật và học sinh đồng ý riêng với kiểm tra khuôn mặt.
- Phân tích tối đa 2 khuôn mặt ở nhịp 2 frame/giây; ngưỡng mặc định 5 giây, có thể cấu hình từ 1–30 giây.
- Chỉ phát face absent/multiple faces sau threshold; ghi transition cục bộ, không log từng frame.
- Frame được xử lý trên thiết bị và không được ghi/upload. MediaPipe tải runtime/model bên ngoài và gửi metrics sử dụng/hiệu năng tới Google; consent UI nêu rõ điều này.
- Lỗi tải model/inference chuyển sang trạng thái kỹ thuật riêng, không bị ghi thành face absent.
- Cleanup animation frame, camera listeners và FaceLandmarker khi tắt consent, đổi attempt hoặc unmount.
- Pilot thiết bị/ánh sáng và đánh giá false positive; chưa làm gaze detection.

### Phase 4 — Assignment settings, event persistence và still evidence

- Thêm assignment-level `monitor_camera` và `monitor_fullscreen` trong dialog giao đề; migrate legacy `recording_required` camera setting sang `monitor_camera`, không dùng recording path cho video.
- Chỉ yêu cầu fullscreen nếu assignment bật; camera-required tiếp tục được xác nhận trong pre-exam và yêu cầu bật lại khi editor mở.
- Thêm API lưu event có owner/active-exam/config checks, idempotency và allowlist; lưu received/observed timestamp.
- Ghi camera, fullscreen, absent/multiple people, head-turn và gaze-away transition events. Dùng threshold/hysteresis, không kết luận gian lận.
- Khi nhiều người được xác nhận, chụp bounded still evidence và upload qua backend tới Cloudinary authenticated assets; chỉ lưu public ID/metadata. Không lưu hoặc upload video.
- Thêm env vars `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`; không commit secrets. Nếu chưa cấu hình, event logging tiếp tục nhưng evidence upload báo unavailable.
- Teacher assignment access is authorized at write time; event/image review UI and retention remain Phase 5.

### Phase 5 — Teacher review và rollout

- Event list theo assignment/attempt với type, timestamp, duration và context tối thiểu.
- Chốt retention, quyền xem, policy khi camera bị từ chối và rollout flags.
- Chỉ mở rộng face events sau pilot.

## Rủi ro chính

| Rủi ro | Mitigation |
|---|---|
| Browser đóng/mất mạng làm thiếu event | Ghi start sớm; API phase cần retry/idempotency; document giới hạn client. |
| Camera permission/device lỗi | Fallback message rõ ràng, user consent, không tự phạt. |
| Face false positive | Threshold, hysteresis, pilot và teacher review. |
| DB trigger chưa nhận event mới | Migration/trigger/entity/API cùng release. |
| UI teammate thay editor | Hook/service/notice độc lập, ghép qua props. |

# Phase 4 completion status (2026-12-25)

Phase 4 implementation is complete on `feature/exam-monitoring-stage-4` and the independent second-pass review approved it. See `../phase-4/report.md` for implementation files, acceptance criteria, and verification. Cloudinary runtime configuration and camera/lighting pilot remain follow-ups; teacher review and retention are tracked in Phase 5.
