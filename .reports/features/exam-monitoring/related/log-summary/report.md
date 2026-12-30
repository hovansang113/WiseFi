# Report: Exam monitoring log summary and details

- **Type:** Feature
- **Scope:** Full-stack
- **Branch:** `feature/exam-monitoring-stage-4`
- **Slug:** `exam-monitoring-log-summary`
- **Date:** 2026-12-28
- **Status:** Done
- **Spec:** `.reports/features/exam-monitoring/related/log-summary/acceptance-criteria.md`
- **Report path:** `.reports/features/exam-monitoring/related/log-summary/report.md`

## Summary

Teacher review now starts with backend-aggregated event and evidence counts instead of loading and showing the entire event timeline. It groups existing signals into tab/window, fullscreen, camera, face/eyes/gaze, screen-sharing, and a separate image-evidence section. A teacher can expand a group, select an event type, and open its paginated timeline; image details use a filter that returns only events with stored evidence. Counts can be scoped to one student or the whole assignment. No detection/model behavior or media storage was added in this change. The existing Face Landmarker signals use face landmarks from image/video inputs; the vendor documentation describes 478 landmarks and face blendshape outputs: [MediaPipe Face Landmarker](https://developers.google.com/edge/mediapipe/solutions/vision/face_landmarker).

## Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| AC1 | Aggregate counts across all matching logs | Done | New summary query is scoped by assignment and optional student. |
| AC2 | Separate event groups and counts | Done | Tab/window, fullscreen, camera, face/eyes/gaze, and screen-sharing. |
| AC3 | Details are hidden until requested | Done | Group expands to event-type counts; selection opens paginated timeline. |
| AC4 | Image logs are separate | Done | Evidence count is distinct; the details query only returns events with evidence. |
| AC5 | Student scoping is preserved | Done | Summary and timeline share the selected student ID. |
| AC6 | Existing anti-cheat signals are reused | Done | No model, detection, or media capture behavior changed. |

## Implementation status

- **Overall:** Done
- **FE checks:** Teacher Vite production build passed.
- **BE tests:** Focused `TeacherProctorReviewServiceTests` and `TeacherProctorReviewControllerTests` passed in the Docker build image.
- **Unimplemented / partial ACs:** None in the requested summary and grouping behavior.
- **Deviations:** The summary includes all recorded event types, including recovery events; each category count represents total recorded events. The separate image count counts evidence objects, not `multiple_faces` events. Summary totals are all-time; the date filter applies to the expanded detail timeline only, and the UI labels this scope.

## File changes

| Status | File | Description |
|---|---|---|
| M | `apps/web-teacher/src/features/proctoring/api/proctor-review-api.js` | Adds summary request and evidence-only timeline query. |
| M | `apps/web-teacher/src/features/proctoring/pages/teacher-proctor-review-page.jsx` | Adds collapsed category totals, event-type details, separate image section, and deferred timeline loading. |
| A | `apps/api/src/main/java/com/wisefi/api/proctor/dto/TeacherProctorEventCount.java` | Event type count DTO. |
| A | `apps/api/src/main/java/com/wisefi/api/proctor/dto/TeacherProctorEventCountRow.java` | Repository projection for aggregate counts. |
| A | `apps/api/src/main/java/com/wisefi/api/proctor/dto/TeacherProctorEventSummary.java` | Summary response DTO. |
| M | `apps/api/src/main/java/com/wisefi/api/proctor/repository/TeacherProctorReviewRepository.java` | Aggregates counts per event type and adds evidence-only filtering. |
| M | `apps/api/src/main/java/com/wisefi/api/proctor/service/TeacherProctorReviewService.java` | Ownership-checked summary service and timeline filter wiring. |
| M | `apps/api/src/main/java/com/wisefi/api/proctor/controller/TeacherProctorReviewController.java` | Adds `GET /proctoring/summary` and `hasEvidence` query. |
| M | `apps/api/src/test/java/com/wisefi/api/proctor/service/TeacherProctorReviewServiceTests.java` | Tests per-student aggregate totals and updated timeline filter. |
| M | `apps/api/src/test/java/com/wisefi/api/proctor/controller/TeacherProctorReviewControllerTests.java` | Tests summary endpoint response and no-store behavior. |

## Review results

- **Verdict:** Approve — focused independent review found no blocker; the all-time summary/date-filter distinction is labeled in the UI.
- **AC satisfaction:** AC1 Done, AC2 Done, AC3 Done, AC4 Done, AC5 Done, AC6 Done.

### Findings

**Critical / High / Medium / Low / Nitpicks**

- No blocking findings.

## Testing results

### Unit/Build Tests

- Command: `apps/web-teacher/node_modules/.bin/vite.cmd build`
- Result: Pass.
- Command: `docker build --target build -t wisefi-api-build apps/api`
- Result: Pass — production Java compile and bootJar.
- Command: `docker run --rm --mount type=bind,source=D:\WiseFi\apps\api\src,target=/app/src,readonly wisefi-api-build ./gradlew --no-daemon test --tests com.wisefi.api.proctor.service.TeacherProctorReviewServiceTests --tests com.wisefi.api.proctor.controller.TeacherProctorReviewControllerTests`
- Result: Pass.
- Command: `git diff --check`
- Result: Pass; Git printed only existing line-ending/config access warnings.

### API Tests

| Endpoint | Method | Expected | Actual | Result |
|---|---|---|---|---|
| `/api/teacher/assignments/{assignmentId}/proctoring/summary?studentId=...` | GET | Owned teacher receives aggregate event/evidence counts scoped to selected student | Focused controller test passed | Pass |
| `/api/teacher/assignments/{assignmentId}/proctor-events?eventType=multiple_faces&hasEvidence=true` | GET | Paginated events with stored evidence only | Repository/service wiring compiled; focused tests passed | Pass |

## Open items / follow-ups

- None for the requested log grouping and detail behavior.
- Continue review of browser signals and evidence retention under the existing privacy requirements.

---

# Báo cáo: Tổng hợp và xem chi tiết nhật ký giám sát

- **Loại:** Tính năng
- **Phạm vi:** Full-stack
- **Nhánh:** `feature/exam-monitoring-stage-4`
- **Ngày:** 2026-12-28
- **Trạng thái:** Hoàn tất

## Tổng kết

Trang giáo viên hiện mở đầu bằng số lần tổng hợp theo học sinh hoặc toàn assignment; chưa tải timeline cho đến khi giáo viên chọn chi tiết. Các event được chia nhóm tab/cửa sổ, fullscreen, camera, khuôn mặt/mắt/hướng nhìn và chia sẻ màn hình. Ảnh bằng chứng có mục riêng, đếm số ảnh và chỉ tải các event thực sự có ảnh. Phần nhận diện MediaPipe và cách lưu media không thay đổi.

## Kiểm thử

- Build web-teacher pass.
- API `bootJar` pass.
- Hai bộ test service/controller tập trung pass.
- Review độc lập: không phát hiện lỗi chặn; summary hiện ghi rõ là toàn thời gian, filter ngày chỉ áp dụng cho timeline chi tiết.
