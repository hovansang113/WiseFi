# Classroom details, roster, and invite QR

- Type: feature
- Scope: Full-stack
- Branch: `fix/classroom-roster-qr`
- Slug: `classroom-roster-qr`
- Date: 2026-12-23
- Status: Done

## 1. Requirement

Show a class join code and QR after creation and in class details. Remove rubric and submission-rule fields from the create-class form. Add a teacher-only class information tab with student name, email, and join date.

## 2. Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| 1 | Teacher class details show class information and join code, with copy and on-demand QR controls. | Done | The detail response omits QR data; **Tạo QR** calls an owner-checked endpoint. |
| 2 | Roster lists student name, email, and join date. | Done | Read from classroom membership and user records. |
| 3 | Empty roster has a clear empty state. | Done | Added empty state. |
| 4 | New class code remains available after reload. | Done | Persisted alongside the existing hash. |
| 5 | Legacy classes get a replacement code; teachers can generate its QR on demand. | Done | The code is generated on first class detail request; UI warns that the new code must be shared. |
| 6 | Only the owning teacher can retrieve details, roster, and invite information. | Done | Existing teacher role and ownership checks remain in place. |
| 7 | Create form omits rubric and submission-rule fields; API applies defaults. | Done | Form and request DTO updated; server uses existing `flexible` and `general` defaults. |
| 8 | Teacher dashboard API and overview omit enrolled-student counts and submission ratios. | Done | Removed from dashboard stats/class summaries/recent summaries; detail-page roster remains available. |

## 3. Implementation Summary

- Added nullable ciphertext, nonce, and key-version columns in migration V5. New and legacy codes are AES-256-GCM encrypted for retrieval; new lookup hashes use HMAC with a separately derived key. Student joins retain a SHA-256 fallback for existing codes. Legacy classes receive a new code on their first teacher detail request.
- Added `WISEFI_CLASSROOM_INVITE_ENCRYPTION_KEY` configuration, passed through Docker Compose and required in CI/staging. The key is not stored in the database or returned to the browser. A local development value was generated in the ignored `../../../.env` file.
- Added an explicit detail-load error and retry view so API failures do not appear as an empty roster.
- Added `Cache-Control: no-store` to create, class-detail, and QR responses containing the join capability and student PII.
- Removed enrolled-student totals from teacher dashboard stats and class summaries, and submission ratios from recent-assignment summaries. The class detail page still includes roster and submission tracking.
- Extended teacher class details with class metadata, invite URL, legacy-code replacement state, and a student roster projection. Added a separate owner-checked endpoint that generates QR data only when requested.
- Added the **Thông tin lớp** tab with metadata, a copy-code button, an on-demand QR button, and a responsive roster table.
- Removed rubric and submission-rule controls from the create-class form; the API supplies the existing defaults.

## 4. File Changes

| Status | File | Description |
|--------|------|-------------|
| Modified | `../../../apps/api/src/main/java/com/wisefi/api/class_management/controller/ClassroomController.java` | Applies server defaults for removed form settings. |
| Modified | `../../../apps/api/src/main/java/com/wisefi/api/class_management/dto/request/CreateClassRequest.java` | Removes submission-rule and rubric fields. |
| Modified | `../../../apps/api/src/main/java/com/wisefi/api/class_management/entity/ClassroomEntity.java` | Persists the invite code with its hash. |
| Modified | `../../../apps/api/src/main/java/com/wisefi/api/class_management/entity/ClassroomMemberEntity.java` | Maps membership join time. |
| Modified | `../../../apps/api/src/main/java/com/wisefi/api/class_management/repository/ClassroomRepository.java` | Adds locked owned-class lookup and code uniqueness lookup. |
| Modified | `../../../apps/api/src/main/java/com/wisefi/api/class_management/service/ClassroomService.java` | Creates and returns durable invite details. |
| Added | `../../../apps/api/src/main/resources/db/migration/V5__encrypt_persisted_class_join_code.sql` | Adds encrypted code, nonce, and key-version columns with an all-or-none constraint. |
| Modified | `../../../apps/api/src/main/java/com/wisefi/api/dashboard/dto/response/ClassDetailResponse.java` | Includes class info and roster. |
| Added | `../../../apps/api/src/main/java/com/wisefi/api/dashboard/dto/response/TeacherDashboardClassSummary.java` | Dashboard class summary without student counts. |
| Modified | `../../../apps/api/src/main/java/com/wisefi/api/dashboard/dto/response/QuickStats.java`, `TeacherDashboardResponse.java`, `RecentAssignment.java` | Removes student counts and ratios from dashboard payload. |
| Added | `../../../apps/api/src/main/java/com/wisefi/api/dashboard/dto/response/ClassroomInfo.java` | Defines class and invite detail response. |
| Added | `../../../apps/api/src/main/java/com/wisefi/api/dashboard/dto/response/ClassroomStudent.java` | Defines roster row response. |
| Modified | `../../../apps/api/src/main/java/com/wisefi/api/dashboard/repository/TeacherDashboardRepository.java` | Reads roster name, email, and joined date. |
| Modified | `../../../apps/api/src/main/java/com/wisefi/api/dashboard/service/TeacherDashboardService.java` | Adds invite and roster data to owned class details. |
| Modified | `../../../apps/api/src/main/java/com/wisefi/api/dashboard/controller/TeacherDashboardController.java` | Adds an owner-checked, no-store QR generation endpoint. |
| Added | `../../../apps/api/src/main/java/com/wisefi/api/dashboard/dto/response/InviteQrResponse.java` | Defines on-demand QR response. |
| Added | `../../../apps/api/src/main/java/com/wisefi/api/class_management/service/JoinCodeCipher.java` | AES-256-GCM encryption/decryption for invite codes. |
| Modified | `../../../apps/api/src/main/resources/application.properties` | Reads the encryption key from the environment. |
| Modified | `../../../compose.yaml`, `.env.example`, `.github/workflows/ci.yml`, `.github/workflows/deploy.yml` | Configures local, CI, and staging secret delivery. |
| Modified | `../../../apps/api/src/test/java/com/wisefi/api/class_management/service/ClassroomServiceTests.java` and test schema resources | Updates fixture schemas and checks encrypted code round trip. |
| Modified | `../../../apps/web-teacher/src/app/app.jsx` | Passes class info and roster to the detail page. |
| Modified | `../../../apps/web-teacher/src/features/dashboard/components/create-class-modal.jsx` | Removes rubric and submission-rule controls. |
| Modified | `../../../apps/web-teacher/src/features/dashboard/pages/class-detail-page.jsx` | Adds class information and student roster tab. |
| Modified | `../../../apps/web-teacher/src/features/dashboard/pages/teacher-dashboard-page.jsx` | Removes student totals and submission ratios from dashboard UI. |
| Added | `../../../spec/INDEX.md` | Links the feature spec. |
| Added | `../../../spec/features/classroom-roster-qr.md` | Records scope, criteria, and API contract. |

## 5. Review Results

- Verdict: Approve
- Findings: Resolved — detail API failures now show an error/retry state; Resolved — join codes are encrypted at rest and new lookup hashes use HMAC to prevent offline enumeration. See [code-review.md](code-review.md).

## 6. Testing Results

Evidence for the PR is recorded in [evidence.md](evidence.md).

### Unit/Build Tests

- Command: `gradlew.bat test` with targeted filters for `TeacherDashboardControllerTests`, `TeacherDashboardRepositoryTests`, `StudentJoinClassIntegrationTests`, `ClassroomServiceTests`, `ClassroomJoinServiceTests`, and `WiseFiApiApplicationTests`.
- Result: Passed — 30 tests, 0 failures.
- Command: `node_modules/.bin/vite.cmd build` (from `../../../apps/web-teacher`).
- Result: Passed.
- `git diff --check`: clean.

### API Tests

- Covered by the targeted API test run above.

## 7. Open Issues / Follow-ups

- Legacy invite codes are replaced when the teacher first loads class details; students who have not joined must use the new code. The UI shows a notice.
- The deployment secret `WISEFI_CLASSROOM_INVITE_ENCRYPTION_KEY` must be set in the staging environment, remain stable, and be backed up. Replacing it without re-encrypting stored values makes class QR codes unavailable.
- Legacy classes retain their old SHA-256 lookup hash until the teacher opens class details and receives a replacement code.
- No browser-based visual check was run; the user will review the UI in their browser.
