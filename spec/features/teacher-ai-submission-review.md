# Teacher AI Submission Review

## Scope

Teachers review submitted writing for an assigned class task. The teacher workflow includes a filtered submission list and a responsive split-view that keeps the original writing visible beside AI draft results. Teachers can adjust criterion scores, comment on individual sentences, resolve AI suggestions flagged for review, and mark a submission reviewed before release. Student results display the saved sentence comments. Score and comment changes are auditable.

The work is expected to extend the existing teacher submissions and exam review flows. The product is limited to the assignment types that contain writing and rubric criteria; supported modes and which writing field is canonical must be confirmed before implementation.

## Existing contract and gaps

- `GET /api/teacher/classes/{classId}/assignments/{assignmentId}/submissions?status=...` already returns student identity, `submittedAt`, `reviewStatus`, and `proctorAlert` data. It currently supports `all`, `ai_processing`, `pending_review`, `approved`, and `sent`; there is no `flagged_for_review` status or explicit alert count field.
- `GET /api/teacher/classes/{classId}/assignments/{assignmentId}/submissions/{attemptId}` returns `answers`, `writingCriteria`, `automaticResult`, `aiDraftScore`, and `teacherScore`. The essay case is represented as an answer string. `AutomaticResult.feedback` is topic-level (`topic`, `observation`, `recommendation`); it has no sentence anchors or teacher-review actions.
- `PUT .../{attemptId}/approval` accepts one total score in the range 0–10. The current schema stores `reviewed_at` but no criterion score rows, sentence comments, review actor, or explicit audit events.
- The student results contract exposes automatic feedback and a published score, but no teacher sentence comments.
- The current teacher route expands a review panel inside the submissions list. The Figma file includes a separate `TC-09 · ENG-10A · Split-view Chấm bài Hồ Văn Tiết` frame (node `84:774`). Figma metadata was readable, but the design-context/screenshot request was blocked by the Figma MCP plan call limit; the user subsequently supplied a 1440 × 960 PNG for visual review. See the design review linked below; exact Figma component/assets metadata remains unavailable.

## API and data contract work

The existing list/detail APIs should be extended where appropriate, and new mutation/read contracts should be added only after the blocking decisions below are resolved. Avoid treating these proposed fields as current API fields.

- Represent rubric criteria with stable identifiers, labels, maximum points, and AI/teacher scores so that the server can validate each criterion and calculate the total consistently.
- Represent feedback suggestions with stable identifiers, sentence anchors when applicable, review-required state, and accepted/edited/rejected resolution.
- Persist comments with attempt, sentence index (or another agreed stable anchor), author teacher ID, text, and timestamps; return them to the authorized student result view.
- Record an append-only audit event for each score/comment change with teacher ID, timestamp, target, and before/after values. Define whether suggestion resolution is also audited.
- Enforce assignment ownership and teacher role on teacher operations, student ownership on student result reads, and valid ranges on the server.

## Acceptance criteria

Detailed Given/When/Then cases are maintained in `.reports/features/scrum-28-teacher-ai-submission-review/acceptance-criteria.md`.

## Non-goals

- Changing AI model generation or re-running AI analysis as part of a teacher edit.
- Changing proctoring detection, evidence retention, or class monitoring policy.
- Publishing results automatically when a teacher marks a submission reviewed; release behavior remains governed by the confirmed review/release state mapping.
- Supporting arbitrary comments that are not anchored to a sentence in the submitted writing.

## Edge cases and risks

- A submission can be waiting for AI analysis or have no AI result yet; the teacher must not be shown fabricated scores or feedback.
- A score can be at the exact minimum or maximum, fractional precision, invalid precision, or exceed its criterion maximum. Server-side validation must be authoritative.
- Concurrent teacher edits can overwrite data unless updates use version checks or another conflict strategy.
- Sentence anchors can become invalid if source text changes. Submitted writing should be immutable for review, and the anchor format must be stable.
- A feedback item may not map to a sentence; it still needs a review action if flagged.
- List timing of <=2 seconds needs a defined measurement environment and dataset size.
- A split-view requires both panels at widths >=1024px; narrow viewports need a defined stacked or alternate navigation behavior.
- Status filters and counts must stay consistent when a review action changes status.

## Implementation order

1. Confirm the blocking domain decisions and define rubric, suggestion, comment, audit, and status contracts.
2. Add persistence and backend validation/authorization for criterion scores, comments, suggestion resolution, status transitions, and audit events.
3. Extend teacher list/detail APIs and student result APIs using existing contracts where they fit.
4. Build the submission list/filter flow and Figma-aligned split-view in `apps/web-teacher`, then wire score editing, comments, suggestion actions, and review completion.
5. Display teacher comments in the student result view and verify data ownership.
6. Verify acceptance criteria, responsive layout, relevant API/service behavior, and build.

## Blocking decisions before implementation

1. Does “Flagged for Review” mean a submission-level state, a feedback-item flag, a proctoring flag, or a filter that combines more than one? If submission-level, define how it is set and cleared. Current `reviewStatus` has no flagged value.
2. What is the rubric source and maximum score per criterion? Current exam writing criteria are strings and do not provide IDs or maximum points. Confirm total-score aggregation and decimal precision.
3. Should “Mark as Reviewed” map to existing `approved` (ready for release), or should the domain add `reviewed`? Existing state flow is `pending_review` → `approved` → `sent`.
4. Which assignment modes/writing submission types are in scope, and which submitted field is the canonical original text?
5. When a flagged suggestion is edited, should the edited text become the student-visible feedback? Should accept/edit/reject actions be included in the audit trail?

## Design reference

- Figma: [WiseFi AI Feedback — MVP v0.1 — UI & Design System](https://www.figma.com/design/IAbTjTmGgZV9xJoc3N3XxC/WiseFi-AI-Feedback-%E2%80%94-MVP-v0.1--UI---Design-System-?node-id=2-2)
- Relevant frame: `TC-09 · ENG-10A · Split-view Chấm bài Hồ Văn Tiết` (`84:774`).

## Screenshot review

See [design review](../../.reports/features/scrum-28-teacher-ai-submission-review/design-review.md) for the supplied PNG, observed layout, and differences from AC3, AC5, AC7, and AC9. Written acceptance criteria take precedence over conflicting screenshot controls.
