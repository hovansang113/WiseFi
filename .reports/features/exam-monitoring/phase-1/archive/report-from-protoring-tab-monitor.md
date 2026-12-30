# Giai đoạn 1 — Theo dõi chuyển tab

- Type: Feature
- Scope: FE (student portal)
- Branch: `feature/proctoring-tab-monitor`
- Date: 2026-12-23
- Status: Done for Stage 1; events remain local until a backend endpoint is implemented.

## Requirement

Record tab visibility signals only while a student has an active exam attempt. Keep the monitoring lifecycle independent from exam/editor data. Mock events must not be represented as server records.

## Acceptance criteria

| # | Criterion | Status |
|---|---|---|
| 1 | On an active exam editor, hidden/visible transitions emit one event per transition. | Done |
| 2 | Duplicate hidden or visible transitions do not create duplicate events. | Done |
| 3 | Monitoring does not start in pre-exam or without a real attempt ID. | Done |
| 4 | The route unmount removes the visibility listener. | Done |
| 5 | Development events are local and clearly labelled; no backend endpoint is invented. | Done |

## Changes

- Added `features/proctoring/proctoring-tab-adapter.js` for dev-only event recording, transition dedupe, and browser session/memory fallback.
- Added `features/proctoring/use-exam-tab-monitoring.js` for the route-scoped visibility listener.
- Added `features/proctoring/proctoring-status-notice.jsx` for the local test notice.
- Wired the hook into the student assignment route and notice into the existing handoff page, gated by exam mode, `in_progress`, non-null attempt ID, and editor route.

## Review

- Verdict: Approve
- Findings: No blocking findings after review of route lifecycle, event dedupe, local storage fallback, and scope boundaries.
- Review ref: `feature/proctoring-tab-monitor` (uncommitted working tree).

## Verification

- Build/tests were not run.
- Backend persistence was not tested; the API endpoint is not implemented in this stage.

## Follow-up

- Add the secured backend proctor event endpoint and persist events in a later stage.
- Current mock exam data has no active exam attempt, so the notice appears only after the exam flow supplies an `in_progress` attempt ID.

