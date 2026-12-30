# Phase 5 plan — Teacher review, evidence access, retention, and rollout

- **Feature:** Exam monitoring review
- **Branch base:** `feature/exam-monitoring-stage-4`
- **Status:** Partial; teacher review/access/audit are implemented and independently approved. Retention purge awaits product decision.
- **Report template:** `../templates/report-template.md`
- **Phase 4 report:** `../phase-4/report.md`

## Goal

Give teachers a safe, auditable way to review proctor events and still-image evidence for attempts belonging to assignments they are authorized to manage. Add a defined retention and deletion path for event records and Cloudinary assets, then provide a controlled rollout switch. Events remain review signals; the UI must not label them as proven misconduct or apply automatic penalties.

## Current baseline

- Phase 4 writes proctor events and private Cloudinary evidence references.
- Phase 4 exposes student write endpoints only; there is no teacher read/review endpoint or event review UI.
- Cloudinary assets use the `authenticated` delivery type. Any image viewing must go through a short-lived, server-authorized delivery URL or equivalent protected proxy; never return a permanent public URL.
- Teacher/class/assignment ownership checks and pagination must happen on the backend, not only in the UI.
- Retention duration has not been selected yet. Do not implement a purge period until the owner confirms the duration and anchor date.

## Proposed API surface

- `GET /api/teacher/assignments/{assignmentId}/proctor-events` — paginated timeline across attempts in the assignment with bounded filters for event type and server receipt time.
- `GET /api/teacher/assignments/{assignmentId}/proctor-events/{eventId}/evidence` — safe metadata for still evidence attached to an authorized event.
- `GET /api/teacher/assignments/{assignmentId}/proctor-events/{eventId}/evidence/{evidenceId}/access` — verify teacher authorization and return a short-lived authenticated Cloudinary private-download URL.
- Do not add a broad evidence-list endpoint that accepts only arbitrary IDs. Resolve assignment → attempt → event → evidence in one authorization path.

## Acceptance criteria (draft)

| # | Given / When / Then | Status | Notes |
|---|---|---|---|
| P5-1 | Given an authenticated teacher with access to an assignment, when they open monitoring review, then they can see only attempts and events under that assignment. | Draft | Verify teacher role and assignment/class ownership in the backend for every request. |
| P5-2 | Given an authorized attempt, when the teacher requests its events, then the API returns a stable chronological, paginated timeline with bounded filters. | Draft | Enforce page-size and time-range limits; no unbounded event reads. |
| P5-3 | Given an event has evidence, when an authorized teacher requests an image, then access is short-lived and scoped to that evidence; students and unrelated teachers cannot fetch it. | Draft | Keep Cloudinary `authenticated`; do not expose permanent URLs or credentials. |
| P5-4 | Given the teacher reviews signals, when the UI presents event types and metadata, then it describes observations and uncertainty without declaring misconduct or applying penalties. | Draft | Include capture time, event category, and evidence availability; avoid identity inference. |
| P5-5 | Given event/evidence access succeeds or is denied, when the action is handled, then access is auditable without logging tokens or image bytes. | Draft | Decide audit fields and actor identifiers during implementation. |
| P5-6 | Given the approved retention interval elapses, when the retention job runs, then expired DB event/evidence references and corresponding Cloudinary assets are deleted idempotently and failures can be retried. | Pending decision | Retention duration and anchor date require product owner decision. |
| P5-7 | Given rollout is disabled, when a teacher or student opens related functionality, then review access and new monitoring behavior follow the documented disabled-state policy. | Draft | Decide whether the flag gates only the teacher UI or also Phase 4 event collection. Avoid silently stopping in-progress attempts. |
| P5-8 | Given evidence storage or signed access is unavailable, when a teacher opens review, then the timeline remains available and the UI explains that evidence could not be loaded. | Draft | Do not fail the whole event timeline because one image is unavailable. |

## Implementation sequence

1. Confirm retention interval and anchor date; define rollout flag semantics.
2. Add teacher authorization queries and paginated event read DTO/service/controller.
3. Add short-lived authenticated image access with ownership checks across assignment, attempt, event, and evidence.
4. Build teacher review UI with filters, timeline, evidence viewer, unavailable states, and clear signal-only wording.
5. Add an idempotent retention scheduler/job for DB records and Cloudinary assets, including retry/error observability.
6. Add tests for role/ownership boundaries, pagination, signed URL expiry/access, and purge retries; then run code review and update the report using the copied template.

## Security and privacy constraints

- Teacher can access only assignments/classes they own or are explicitly assigned to.
- Do not use client-provided teacher IDs as authorization evidence.
- Cloudinary secret remains backend-only; signed access is short-lived and never logged.
- Never store or expose video. Evidence remains still images only.
- Retention must cover DB records and third-party Cloudinary assets, not merely hide expired rows.
- Keep an audit trail of who viewed evidence and when, without logging the image content or access token.

## Deferred / decision needed

- **Retention duration and anchor:** pending user selection.
- Rollout flag gates teacher review reads only; Phase 4 collection for active attempts continues, so disabling review does not disrupt an exam.
- Evidence is view-only in the app; no download/export control.
- Access is limited to the teacher who owns the classroom; no institution-wide role in this phase.
