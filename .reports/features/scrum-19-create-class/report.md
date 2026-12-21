# SCRUM-19 — Tạo và quản lý lớp học

- **Type:** Feature
- **Scope:** Full-stack
- **Branch:** `feature/SCRUM-19-CreateClass`
- **Slug:** `scrum-19-create-class`
- **Date:** 2026-12-21
- **Status:** Done
- **Spec:** `spec/features/scrum-19-create-class.md`
- **Report path:** `.reports/features/scrum-19-create-class/report.md`

## Summary

Implemented the teacher class management screen from Figma, class creation with stored settings, per-class student counts, and a post-create class code/QR modal. Backend persistence uses Hibernate/JPA. Code review findings about the teacher reference lifecycle and the empty-class count query were fixed, and integration coverage was added for teacher creation and student authorization.

## Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| AC-1 | Teacher creates a non-empty class name up to 100 characters and receives a unique 6–8 character code. | Done | API validates the name and generates an 8-character code from an easy-to-type alphabet. Teacher creation is covered by an integration test. |
| AC-2 | Teacher sees only their classes with student count per class. | Done | Hibernate query scopes results by `teacherId`; integration test checks two teachers and member counts, including an empty class. |
| AC-3 | Student account cannot call create-class API. | Done | Controller returns 403 for student role; covered by MockMvc integration test. |
| AC-4 | Teacher can copy a class code or invite link with one click. | Done | Invite modal displays the class code and QR and supports one-click code copy. |

## Implementation status

- **Overall:** Done
- **FE production build:** Pass
- **BE tests:** Pass
- **Unimplemented / partial ACs:** None for the agreed scope.
- **Deviations / scope notes:** QR data encodes `/join?code=...`; the student join route is not implemented in this feature, consistent with the requested display-code-and-QR scope. CSV/Email invitation actions remain disabled because there is no backend invitation flow.

## File changes

| Status | File | Description |
|--------|------|-------------|
| A/M | `apps/api/src/main/java/com/wisefi/api/class_management/` | Controller, service, Hibernate entities/repository, DTO projection, QR generator. |
| A | `apps/api/src/main/resources/db/migration/V3__add_classroom_settings.sql` | Adds class subject, year, term, submission and rubric settings. |
| A/M | `apps/api/src/test/java/com/wisefi/api/class_management/` | Service and QR unit tests. |
| M | `apps/api/src/test/java/com/wisefi/api/WiseFiApiApplicationTests.java` | Integration checks for teacher creation, student 403, teacher scoping and member counts. |
| M | `apps/api/src/test/resources/auth-test-schema.sql` | Adds class and membership tables for Hibernate integration tests. |
| A/M | `apps/web-teacher/src/features/classes/` | Figma-based class page, create/invite modals, scoped styles and local SVG assets. |
| M | `apps/web-teacher/src/app/app.jsx`, `packages/auth/src/pages/dashboard-page.jsx`, `packages/auth/src/session/auth-provider.jsx` | Mounts the teacher screen and exposes the session token to the API client. |
| M | `../../../.agents/agent.md` | Records the requirement to complete Feature Development through review/report and wait for user review before push. |
| A | `spec/features/scrum-19-create-class.md`, `spec/INDEX.md` | Records the screen structure, API/data rules and feature specification index. |
| A | `.reports/features/scrum-19-create-class/acceptance-criteria.md` | Captures the BA acceptance criteria and non-goals. |

## Review results

- **Verdict:** Approve
- **AC satisfaction:** AC-1 Done, AC-2 Done, AC-3 Done, AC-4 Done.

### Findings

**Critical**

- None.

**High**

- None. Initial concern about a detached teacher reference was removed by persisting `teacherId` directly; the user foreign key remains enforced by the database.

**Medium**

- None. Initial summary-count query issue was fixed with a correlated JPQL member count and covered by the integration test.

**Low / Nitpicks**

- None reported.

## Testing results

### Unit/Build Tests

- Command: `./gradlew.bat test` (from `apps/api`)
- Result: Pass, including integration tests for class creation, teacher scoping/counts, and student 403.
- Command: `corepack.cmd pnpm --filter @wisefi/web-teacher build`
- Result: Pass.

### API Tests

| Endpoint | Method | Expected | Actual | Result |
|----------|--------|----------|--------|--------|
| `/api/classes` | POST as student | 403 Forbidden | 403 Forbidden | Pass |

## Open items / follow-ups

- Implement the student `/join` route and code redemption flow in a separate feature before expecting QR scans to add students to a class.
- Feature implementation commits are already on the remote branch. Review fixes and this report are currently local changes and have not been committed or pushed, per the review-before-push instruction.
