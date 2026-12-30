# Report: Exam eye detection

- **Type:** Feature
- **Scope:** Full-stack
- **Branch:** `feature/exam-monitoring-stage-4`
- **Slug:** `exam-eye-detection`
- **Date:** 2026-12-28
- **Status:** Done
- **Spec:** `spec/features/exam-eye-detection.md`
- **Report path:** `.reports/features/exam-monitoring/related/eye-detection/report.md`

## Summary

Added eye contour analysis using the existing MediaPipe Face Landmarker output. Pre-check now samples up to five frames and requires a sample with both eyes open. During the exam, sustained closed eyes or unavailable eye contours are logged after five seconds, and recovery events are logged when detection returns. A normal blink is ignored. These events do not independently pause the exam. Eye landmarks are processed on-device; no eye image or video is uploaded.

## Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| AC1 | Pre-check verifies both eyes are open | Done | Uses both eye aspect ratios from face landmarks, up to five camera samples. |
| AC2 | Normal blink is ignored | Done | Continuous eye-closed threshold defaults to five seconds. |
| AC3 | Sustained eye state is logged with recovery | Done | Adds four event types: `eyes_closed`, `eyes_opened`, `eyes_not_detected`, `eyes_detected`. |
| AC4 | Teacher can review eye events per student | Done | Events use the existing attempt-linked API and appear in the current teacher filter/timeline. |
| AC5 | No eye image/video is uploaded | Done | Eye analysis uses in-memory camera frames; no eye evidence upload path was added. |

## Implementation status

- **Overall:** Done
- **FE checks:** 19 focused Node tests passed; student and teacher production builds passed.
- **BE checks:** `docker compose build api` passed, including `compileJava` and `bootJar`.
- **Unimplemented / partial ACs:** None in code. Real-device accuracy across lighting, camera angles, eyewear, and occlusion still needs pilot validation.
- **Deviations:** Sustained eye events are logged for teacher review but do not alone lock the attempt, so short and prolonged normal blinks do not unexpectedly halt exam work.

## File changes

| Status | File | Description |
|---|---|---|
| A | `apps/web-student/src/features/proctoring/face-eye-detection.js` | Computes eye aspect ratios from Face Landmarker landmarks. |
| A | `apps/web-student/src/features/proctoring/face-eye-detection.test.js` | Tests open, closed, and unavailable eye landmarks. |
| M | `apps/web-student/src/features/proctoring/verify-camera-face.js` | Requires an open-eye sample during pre-check. |
| M | `apps/web-student/src/features/proctoring/use-exam-face-monitoring.js` | Adds sustained eye-state detection and recovery event logging. |
| M | `apps/web-student/src/features/proctoring/face-signal-config.js` | Adds eye threshold and configurable duration. |
| M | `apps/web-student/src/features/proctoring/face-monitoring-readiness.js` | Exposes eye state to exam status. |
| M | `apps/web-student/src/features/proctoring/proctoring-face-adapter.js` | Adds eye event persistence calls. |
| M | `apps/web-student/src/features/proctoring/proctoring-face-signals.jsx` | Adds eye status and consent description. |
| M | `apps/web-student/src/features/pre-exam/pages/pre-exam-page.jsx` | Explains eye check and displays eye pre-check failure. |
| M | `apps/api/src/main/java/com/wisefi/api/proctor/service/ProctorEventService.java` | Allows eye events under camera monitoring. |
| M | `apps/api/src/main/java/com/wisefi/api/proctor/service/TeacherProctorReviewService.java` | Allows filtering by eye event type. |
| M | `apps/api/src/main/java/com/wisefi/api/proctor/repository/TeacherProctorReviewRepository.java` | Counts sustained eye anomalies per student. |
| M | `apps/web-teacher/src/features/proctoring/pages/teacher-proctor-review-page.jsx` | Labels eye monitoring events for teachers. |
| A | `apps/api/src/main/resources/db/migration/V19__add_exam_eye_monitoring_events.sql` | Adds allowed event types and assignment-gated trigger handling. |
| M | `apps/web-student/.env.example` | Documents the eye-closed duration threshold. |
| A/M | `spec/features/exam-eye-detection.md`, `spec/INDEX.md` | Adds feature behavior and limitations to the spec index. |

## Review results

- **Verdict:** Focused code inspection and build checks found no blocking issue; an independent reviewer was not run for this follow-up.
- **AC satisfaction:** AC1 Done, AC2 Done, AC3 Done, AC4 Done, AC5 Done.

### Findings

**Critical / High / Medium / Low / Nitpicks**

- None identified by the focused implementation checks.

## Testing results

### Unit/Build Tests

- Command: `node --test src/features/proctoring/face-eye-detection.test.js src/features/proctoring/face-monitoring-readiness.test.js src/features/pre-exam/lib/pre-exam-readiness.test.js src/features/proctoring/*.test.js`
- Result: Pass — 19 tests.
- Command: `apps/web-student/node_modules/.bin/vite.cmd build`
- Result: Pass.
- Command: `apps/web-teacher/node_modules/.bin/vite.cmd build`
- Result: Pass.
- Command: `docker compose build api`
- Result: Pass — API `compileJava`, `bootJar`, and image build.

### API Tests

| Endpoint | Method | Expected | Actual | Result |
|---|---|---|---|---|
| `/api/student/attempts/{attemptId}/proctor-events` | POST | Accept camera-enabled eye events and link them to the active attempt | Code compiled; runtime/API test not run | Build verified |
| `/api/teacher/assignments/{assignmentId}/proctor-events?studentId=...` | GET | Show eye events for selected student | Existing timeline accepts and labels new types | Build verified |

## Open items / follow-ups

- Apply `V19__add_exam_eye_monitoring_events.sql` through the normal Flyway path.
- Pilot on varied cameras, lighting, glasses, and face angles; adjust `eyeOpenRatio` and duration threshold if false positives are frequent.
- Eye events remain signals for teacher review and do not automatically establish intent.

---

# Báo cáo: Phát hiện mắt trong bài thi

- **Loại:** Tính năng
- **Phạm vi:** Full-stack
- **Nhánh:** `feature/exam-monitoring-stage-4`
- **Ngày:** 2026-12-28
- **Trạng thái:** Hoàn tất

## Tổng kết

Đã dùng landmarks quanh mắt từ MediaPipe để kiểm tra hai mắt trong pre-check. Hệ thống thử tối đa năm mẫu và yêu cầu có một mẫu nhận diện rõ cả hai mắt mở trước khi vào bài. Trong lúc thi, nhắm mắt liên tục hoặc không nhận diện được landmarks mắt quá 5 giây sẽ tạo event; khi nhận diện lại sẽ có event khôi phục. Chớp mắt bình thường không tạo log. Các tín hiệu mắt chỉ gửi log để giáo viên xem xét, không tự dừng bài thi.

## Kiểm thử

- 19 test frontend pass; build cả web-student và web-teacher pass.
- `docker compose build api` pass, gồm compile Java và đóng gói `bootJar`.
- Đã thêm migration `V19`; cần áp dụng qua Flyway khi triển khai.
- Cần chạy pilot với nhiều loại camera/ánh sáng/kính để kiểm tra false positive.


## Follow-up: face absence and evidence behavior

- Default continuous face-absence threshold is now 2 seconds (`VITE_PROCTOR_FACE_ABSENCE_MS` can override it; no override is set in the checked local env files). Inference runs about twice per second, so the signal is emitted at the first inference after the threshold.
- Multiple-face evidence remains at its existing 5-second threshold and captures/uploads three JPEG stills, about 450 ms apart, after the event is persisted. It does not record video.
- `head_turned_away` and `head_returned` remain event logs and do not invoke evidence capture.
- Student frontend build passed; 8 pre-exam/preflight tests passed. Real camera and Cloudinary upload were not run as part of this check.
