# Phase 5 acceptance criteria — Teacher review and evidence lifecycle

- **Feature:** Exam monitoring review
- **Phase:** 5
- **Status:** In progress; retention decision pending
- **Source:** `.reports/features/exam-monitoring-stage-4/phase-5/plan.md`

## Functional criteria

| # | Given / When / Then | Status | Notes |
|---|---|---|---|
| P5-1 | Given an authenticated teacher who owns the assignment's classroom, when they open monitoring review, then they can see only attempts and events under that assignment. | Done | Backend checks teacher role and classroom ownership for every review request; unrelated IDs return not found. |
| P5-2 | Given an authorized assignment, when the teacher requests event history, then the API returns chronological pages with bounded event-type and server-received-time filters. | Done | Page size is capped at 100, ordering is stable, unsupported event types are rejected, and a two-sided date range is capped at 31 days. |
| P5-3 | Given an event has still-image evidence, when the authorized teacher requests it, then image access is short-lived and scoped to that evidence. | Done | Authenticated Cloudinary private-download URL expires after five minutes and access response is no-store. |
| P5-4 | Given events appear in the UI, when the teacher reviews them, then wording identifies observations as signals and does not assert misconduct or apply penalties. | Done | UI describes signals for teacher review and exposes no automated judgment or penalty control. |
| P5-5 | Given an evidence read is allowed or denied, when the server handles it, then actor and access time are auditable without recording image bytes, tokens, or secrets. | Done | Audit stores teacher/assignment/evidence IDs, time and outcome; it never stores the signed URL. Denied evidence lookups within an owned assignment are also audited. |
| P5-6 | Given the configured retention interval expires, when purge runs, then expired events, DB references, and Cloudinary assets are removed idempotently with retryable failures. | Pending decision | Confirm both interval and whether the clock starts at attempt completion or upload time. |
| P5-7 | Given teacher review rollout is disabled, when the teacher opens review, then review reads are unavailable while Phase 4 collection and in-progress exams continue unaffected. | Done | `WISEFI_PROCTOR_REVIEW_ENABLED` gates teacher review only; active monitoring collection is unaffected. |
| P5-8 | Given Cloudinary access fails, when the teacher reviews an attempt, then the event timeline still renders and the evidence failure is explained locally. | Done | Timeline and evidence access are separate requests; image access reports unavailable without removing the event. |

## Non-functional criteria

- All event list reads are paginated and capped.
- Every endpoint enforces teacher role and assignment ownership; guessed IDs cannot disclose another class's data.
- Evidence access uses short-lived signed access or a protected server stream and is never cached as public content.
- Retention deletes Cloudinary objects as well as database references and can safely retry partial failures.
- Tests cover unauthorized teacher, unrelated assignment, guessed attempt/event/evidence IDs, pagination limits, expired access, and purge retries.
- No video is captured, stored, or exposed; monitoring signals never trigger automatic student penalties.

## Open decisions

1. Retention interval and anchor date (asked separately; waiting for user selection).
2. Rollout flag is scoped to teacher review only; active monitoring continues.
3. Evidence is view-only in-app; no download/export.
4. Assigned classroom teacher only; no broader role access in this phase.
