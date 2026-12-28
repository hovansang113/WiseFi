# Phase 1 — Theo dõi chuyển tab

- Type: Feature
- Scope: FE student portal
- Branch: `feature/proctoring-tab-monitor`
- Status: Done for Phase 1; backend persistence deferred

## Implementation

- Added tab event adapter with dev-only session/memory storage and transition dedupe.
- Added `useExamTabMonitoring`, scoped to exam/editor/in-progress attempts with a real attempt ID.
- Added a student notice that clarifies events are local and are not server records.

## Review

- Verdict: Approve
- Findings: No blocking findings after gating monitoring to an active attempt.

## Verification

- Build/tests not run.
- No backend event endpoint exists in this stage.

