# Scrum-28 — Phase 2 implementation decisions

Status: implementation in progress. This document records the decisions used after the user authorized Phase 2.

## Workflow and scope

- Reviewed maps to existing `approved`; publishing remains the separate transition to `sent`.
- Flagged for Review filters submissions with unresolved AI suggestions. Proctoring alerts remain independent and do not change scores.
- Extend the existing exam submission flow and preserve behavior of practice results. Any unsupported mode must be reported explicitly.
- Use the supplied TC-09b PNG for visual layout. Number every sentence and add sentence comment editing to satisfy AC3 and AC5, even though the screenshot only shows annotation numbering and general feedback.

## Data integrity

- Preserve actual AI criterion scores currently discarded after aggregation. Legacy results without component scores show unavailable values and require teacher input; do not infer AI criterion scores from a total.
- Derive component maxima from question weights and configured writing criteria, with the aggregation documented in the final API contract. Preserve objective-question contribution as read-only.
- Store stable sentence snapshots and comment anchors so a subsequent draft change cannot move feedback to a different sentence.
- Save workspace mutations with a version check and a transactional append-only audit containing actor, timestamp, target and before/after state.
- Student result reads must respect ownership and release state; rejected suggestions must not leak back into the student-visible AI feedback.

## Verification and reporting

- Build both frontends and run meaningful targeted backend tests for mutation validation, authorization, audit persistence, stale versions and publication visibility.
- Inspect responsive layout at 1024px where the available environment permits.
- Report AC1's two-second target as unmeasured unless a reproducible timing check is actually completed; a successful build is not latency evidence.
- Preserve unrelated existing changes in `.env.example`, `ExamAssignmentService.java`, and the exam-monitoring report folder.
- Update `report.md` with actual changed files, checks, and remaining limitations after implementation.
