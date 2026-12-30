# Exam monitoring camera snapshot fix

- Type: Bug fix
- Scope: FE student portal
- Branch: `feature/proctoring-tab-monitor`
- Date: 2026-12-23
- Status: Done

## Requirement

Refresh the camera monitoring snapshot when the assignment, attempt, or monitoring-enabled state changes. This fixes direct editor navigation where dashboard data arrives after the hook first renders and the camera control remains hidden.

## Acceptance criteria

| # | Acceptance criterion | Status | Notes |
|---|---|---|---|
| 1 | Snapshot is recalculated for the current assignment and attempt when hook dependencies change. | Done | Dependency effect reads the adapter snapshot. |
| 2 | The camera control can become enabled after dashboard data supplies an active attempt. | Done | `enabled` now reflects the resolved attempt snapshot. |
| 3 | Existing stream cleanup and pending-request invalidation remain intact. | Done | Confirmed in independent review. |

## Implementation

- Updated `useExamCameraMonitoring` to refresh its adapter snapshot in the effect keyed by `assignmentId`, `attemptId`, and `enabled`.
- No UI, backend, event-schema, or tab-monitor changes.

## Review results

- Verdict: Approve
- Findings: None after the fix.
- Reviewer confirmed that the refreshed snapshot enables the control after direct navigation and that camera lifecycle cleanup remains intact.

## Verification

- `git diff --check`: passed.
- Tests/build: not run.

## Follow-up

- None for this fix.
