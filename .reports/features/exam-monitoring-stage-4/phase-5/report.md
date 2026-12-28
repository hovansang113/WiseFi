# Report: Phase 5 — Teacher proctor review and evidence access

- **Type:** Feature
- **Scope:** Full-stack
- **Branch:** `feature/exam-monitoring-stage-4`
- **Slug:** `exam-monitoring-stage-5`
- **Date:** 2026-12-27
- **Status:** Partial
- **Spec:** `.reports/features/exam-monitoring-stage-4/phase-5/acceptance-criteria.md`
- **Report path:** `.reports/features/exam-monitoring-stage-4/phase-5/report.md`

## Summary

Added teacher-scoped, paginated proctor event review by assignment, event/time filters, safe evidence metadata, short-lived Cloudinary authenticated private-download access, access audit records, and a teacher UI reachable from class assignment details. The review feature has a server-side rollout switch that gates review reads only, leaving active Phase 4 monitoring unaffected. Automatic retention/purge is not implemented because the retention interval and anchor date remain unconfirmed.

## Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| P5-1 | A teacher sees monitoring data only for assignments in their classroom. | Done | Teacher role and classroom ownership are checked server-side for every request. |
| P5-2 | Timeline is paginated and supports bounded event/time filters with stable order. | Done | Max page size 100; event type allowlist; maximum two-sided range 31 days; ordered by receipt time and ID. |
| P5-3 | Teacher evidence access is short-lived and scoped to an authorized evidence item. | Done | Authenticated Cloudinary private-download URL, five-minute expiry, no-store access API response. |
| P5-4 | UI presents monitoring data as review signals, without misconduct verdicts or penalties. | Done | No automated judgment or penalty controls. |
| P5-5 | Evidence access outcomes are audited without storing image bytes or signed URLs. | Done | Audit stores actor/resource IDs, timestamp, and outcome, including denied lookups inside an owned assignment. |
| P5-6 | Expired DB evidence and Cloudinary assets are removed idempotently. | Pending decision | Retention interval and anchor date are not yet confirmed; purge code is deferred. |
| P5-7 | Disabling review rollout does not disrupt active monitoring attempts. | Done | `WISEFI_PROCTOR_REVIEW_ENABLED` gates teacher review reads only. |
| P5-8 | Cloudinary failure does not prevent event timeline review. | Done | Evidence access is separate and reports an unavailable state. |

## Implementation status

- **Overall:** Partial — review/access/audit delivered; retention purge remains blocked by policy decision.
- **Teacher frontend build:** Pass — `npm run build` in `apps/web-teacher`.
- **Backend tests:** Pass — full Gradle suite: 29 suites, 109 tests, 0 failures/errors.
- **Additional check:** `git diff --check` passed.
- **Unimplemented / partial ACs:** P5-6 only. No purge schedule or deletion path was enabled without a user-approved retention interval and anchor.
- **Decisions used for this slice:** In-app viewing only, no download/export control; assigned classroom teacher only; review rollout flag does not stop data collection for existing monitored attempts.

## File changes

| Status | File | Description |
|--------|------|-------------|
| M | `apps/api/src/main/java/com/wisefi/api/assignment/repository/AssignmentRepository.java` | Assignment ownership query through classroom owner. |
| A | `apps/api/src/main/java/com/wisefi/api/proctor/controller/TeacherProctorReviewController.java` | Teacher-only event timeline, evidence metadata, and short-lived access endpoints. |
| A | `apps/api/src/main/java/com/wisefi/api/proctor/service/TeacherProctorReviewService.java` | Authorization, filters, bounded pagination, evidence access, and auditing. |
| A | `apps/api/src/main/java/com/wisefi/api/proctor/repository/TeacherProctorReviewRepository.java`, review DTOs, audit entity/repository | Assignment-scoped read model and evidence access audit. |
| M | `apps/api/src/main/java/com/wisefi/api/proctor/service/CloudinaryEvidenceStorage.java`, `apps/api/src/main/resources/application.properties` | Five-minute authenticated private-download link generation and review feature flag. |
| A | `apps/api/src/main/resources/db/migration/V16__proctor_teacher_review_access_audit.sql` | Audit table for evidence access outcomes. |
| A | `apps/api/src/test/java/com/wisefi/api/proctor/service/TeacherProctorReviewServiceTests.java`, `controller/TeacherProctorReviewControllerTests.java` | Timeline, filters, ownership, access expiry, audit, and page-size tests. |
| A | `apps/web-teacher/src/features/proctoring/api/proctor-review-api.js`, `pages/teacher-proctor-review-page.jsx` | Timeline filters, pagination, signal display, and expiring evidence viewer. |
| M | `apps/web-teacher/src/app/app.jsx`, `apps/web-teacher/src/features/dashboard/api/dashboard-api.js`, `apps/web-teacher/src/features/dashboard/pages/class-detail-page.jsx` | Route integration and entry point from exam assignment details. |
| M | `.env.example`, `compose.yaml` | `WISEFI_PROCTOR_REVIEW_ENABLED` configuration. |

## Review results

- **Verdict:** Approve
- **AC satisfaction:** P5-1 through P5-5 and P5-7 through P5-8 Done; P5-6 Pending decision.
- **Findings:** No actionable findings from independent static review.

## Testing results

### Unit/Build Tests

- Command: `npm run build` (from `apps/web-teacher`) — Pass.
- Command: `.\gradlew.bat test` (from `apps/api`) — Pass; 29 suites, 109 tests, no failures/errors.
- Command: `git diff --check` — Pass.

### API Tests

| Endpoint | Method | Expected | Actual | Result |
|----------|--------|----------|--------|--------|
| `/api/teacher/assignments/{assignmentId}/proctor-events` | GET | Enforce teacher/classroom ownership, validate filters, return bounded stable pages | Controller and service tests cover role, page-size, ownership, filters, and timeline mapping | Pass |
| `/api/teacher/assignments/{assignmentId}/proctor-events/{eventId}/evidence` | GET | Return safe metadata only for events under the owned assignment | Ownership and event-to-assignment scope are checked | Pass |
| `/api/teacher/assignments/{assignmentId}/proctor-events/{eventId}/evidence/{evidenceId}/access` | GET | Audit access outcome and return a five-minute authenticated link only for authorized evidence | Service tests cover signed access window, unavailable Cloudinary, and denied evidence lookup | Pass; no live Cloudinary credentials available for external upload/delivery test |

## Open items / follow-ups

- Confirm retention interval and its anchor date. Then implement a retry-safe purge for event/evidence rows and Cloudinary assets, including the audit data retention rule.
- No live Cloudinary account was configured, so end-to-end delivery was not exercised; SDK URL generation is unit-tested.
- Existing Phase 4 false-positive pilot and rollout beyond the current setting remain follow-ups.

---

# Báo cáo: Phase 5 — Giáo viên xem sự kiện giám sát và ảnh bằng chứng

- **Loại:** Tính năng
- **Phạm vi:** Full-stack
- **Nhánh:** `feature/exam-monitoring-stage-4`
- **Mã phase:** `exam-monitoring-stage-5`
- **Ngày:** 2026-12-27
- **Trạng thái:** Một phần
- **Tiêu chí chấp nhận:** `.reports/features/exam-monitoring-stage-4/phase-5/acceptance-criteria.md`
- **Đường dẫn báo cáo:** `.reports/features/exam-monitoring-stage-4/phase-5/report.md`

## Tóm tắt

Đã thêm API để giáo viên xem timeline sự kiện theo bài giao với phân trang và lọc theo loại/thời gian, metadata ảnh bằng chứng, quyền truy cập Cloudinary có thời hạn, audit truy cập và giao diện giáo viên mở từ chi tiết lớp. Cờ rollout phía server chỉ khóa các API xem của giáo viên; không làm gián đoạn giám sát Phase 4 đang hoạt động. Chưa triển khai xóa tự động vì thời hạn retention và mốc bắt đầu tính chưa được xác nhận.

## Tiêu chí chấp nhận

| # | Tiêu chí | Trạng thái | Ghi chú |
|---|---|---|---|
| P5-1 | Giáo viên chỉ xem được dữ liệu giám sát của bài giao thuộc lớp mình phụ trách. | Hoàn tất | Backend kiểm tra role giáo viên và quyền sở hữu lớp ở mọi request. |
| P5-2 | Timeline có phân trang, lọc loại/thời gian giới hạn và thứ tự ổn định. | Hoàn tất | Tối đa 100 mục/trang; event type theo allowlist; khoảng hai đầu tối đa 31 ngày; sắp theo thời điểm nhận và ID. |
| P5-3 | Quyền xem ảnh có thời hạn ngắn và chỉ áp dụng cho ảnh được phân quyền. | Hoàn tất | URL Cloudinary authenticated private-download hết hạn sau 5 phút; API trả no-store. |
| P5-4 | UI trình bày sự kiện như tín hiệu cần xem xét, không tự kết luận vi phạm hoặc áp dụng hình phạt. | Hoàn tất | Không có đánh giá tự động hay nút áp dụng hình phạt. |
| P5-5 | Kết quả truy cập ảnh được audit mà không lưu bytes ảnh hoặc signed URL. | Hoàn tất | Lưu actor/resource IDs, thời gian và outcome; gồm cả lookup bị từ chối bên trong assignment giáo viên sở hữu. |
| P5-6 | Khi hết retention, dữ liệu DB và asset Cloudinary được xóa an toàn, có thể retry. | Chờ quyết định | Chưa chốt thời hạn và mốc bắt đầu; chưa triển khai purge. |
| P5-7 | Tắt rollout phần review không làm gián đoạn lượt thi đang chạy. | Hoàn tất | `WISEFI_PROCTOR_REVIEW_ENABLED` chỉ tắt API xem của giáo viên. |
| P5-8 | Cloudinary lỗi không làm mất timeline sự kiện. | Hoàn tất | Tải ảnh là request riêng, lỗi ảnh được hiển thị độc lập. |

## Trạng thái triển khai

- **Tổng thể:** Một phần — review/quyền ảnh/audit đã xong; purge retention đang chờ quyết định chính sách.
- **Build giao diện giáo viên:** Đạt — `npm run build` trong `apps/web-teacher`.
- **Test backend:** Đạt — 29 suite, 109 test, không lỗi/không thất bại.
- **Kiểm tra bổ sung:** `git diff --check` đạt.
- **AC chưa triển khai:** Chỉ còn P5-6. Chưa bật job xóa dữ liệu khi chưa có thời hạn và mốc retention do người dùng duyệt.
- **Quyết định dùng cho phần đã làm:** Chỉ xem ảnh trong ứng dụng, không có nút tải/xuất; chỉ giáo viên phụ trách lớp; tắt cờ review không dừng việc thu thập sự kiện ở lượt thi đã bật giám sát.

## File đã thay đổi

| Trạng thái | File | Mô tả |
|---|---|---|
| M | `apps/api/src/main/java/com/wisefi/api/assignment/repository/AssignmentRepository.java` | Truy vấn xác định assignment thuộc giáo viên phụ trách lớp. |
| A | `apps/api/src/main/java/com/wisefi/api/proctor/controller/TeacherProctorReviewController.java` | API timeline, metadata ảnh và link truy cập có thời hạn cho giáo viên. |
| A | `apps/api/src/main/java/com/wisefi/api/proctor/service/TeacherProctorReviewService.java` | Phân quyền, lọc, phân trang giới hạn, cấp quyền ảnh và audit. |
| A | `apps/api/src/main/java/com/wisefi/api/proctor/repository/TeacherProctorReviewRepository.java`, DTO và audit entity/repository | Read model theo assignment và bảng audit truy cập ảnh. |
| M | `apps/api/src/main/java/com/wisefi/api/proctor/service/CloudinaryEvidenceStorage.java`, `apps/api/src/main/resources/application.properties` | Tạo private-download link authenticated hết hạn sau 5 phút và cờ bật/tắt review. |
| A | `apps/api/src/main/resources/db/migration/V16__proctor_teacher_review_access_audit.sql` | Bảng audit kết quả truy cập ảnh. |
| A | Test service/controller `TeacherProctorReview*Tests.java` | Kiểm tra timeline, filters, ownership, hạn link, audit và giới hạn trang. |
| A | `apps/web-teacher/src/features/proctoring/api/proctor-review-api.js`, `pages/teacher-proctor-review-page.jsx` | Bộ lọc, phân trang, hiển thị tín hiệu và trình xem ảnh link hết hạn. |
| M | `apps/web-teacher/src/app/app.jsx`, `apps/web-teacher/src/features/dashboard/api/dashboard-api.js`, `apps/web-teacher/src/features/dashboard/pages/class-detail-page.jsx` | Route và nút vào màn hình review từ chi tiết bài thi/lớp. |
| M | `.env.example`, `compose.yaml` | Cấu hình biến `WISEFI_PROCTOR_REVIEW_ENABLED`. |

## Kết quả review

- **Kết luận:** Đạt.
- **Đáp ứng AC:** P5-1 đến P5-5 và P5-7 đến P5-8 hoàn tất; P5-6 chờ quyết định.
- **Finding:** Review độc lập không có finding cần xử lý.

## Kết quả kiểm thử

### Unit test và build

- Lệnh: `npm run build` (trong `apps/web-teacher`) — Đạt.
- Lệnh: `.\gradlew.bat test` (trong `apps/api`) — Đạt; 29 suite, 109 test, không thất bại hoặc lỗi.
- Lệnh: `git diff --check` — Đạt.

### Kiểm thử API

| Endpoint | Phương thức | Kỳ vọng | Kết quả thực tế | Trạng thái |
|---|---|---|---|---|
| `/api/teacher/assignments/{assignmentId}/proctor-events` | GET | Kiểm tra giáo viên/quyền sở hữu lớp, validate filter và trả trang ổn định, có giới hạn. | Test controller/service bao phủ role, giới hạn trang, ownership, filters và mapping timeline. | Đạt |
| `/api/teacher/assignments/{assignmentId}/proctor-events/{eventId}/evidence` | GET | Chỉ trả metadata an toàn của event thuộc assignment được phép. | Backend xác nhận ownership và quan hệ event-assignment. | Đạt |
| `/api/teacher/assignments/{assignmentId}/proctor-events/{eventId}/evidence/{evidenceId}/access` | GET | Audit outcome và chỉ trả link authenticated hết hạn cho evidence hợp lệ. | Test bao phủ hạn link, Cloudinary chưa cấu hình và lookup evidence bị từ chối. | Đạt; chưa có credentials Cloudinary để test delivery thật |

## Việc cần tiếp tục

- Chốt thời hạn retention và mốc bắt đầu tính. Sau đó triển khai purge có thể retry cho event/evidence trong DB và asset Cloudinary, bao gồm quy tắc retention của audit.
- Chưa có Cloudinary account cấu hình nên chưa chạy end-to-end delivery; việc tạo URL qua SDK đã được kiểm tra trong unit test.
- Pilot false-positive Phase 4 và rollout ngoài cấu hình hiện tại vẫn là follow-up.
