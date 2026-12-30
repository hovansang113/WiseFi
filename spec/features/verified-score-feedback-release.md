# Verified Score and Feedback Release

## Scope

Teachers can release a submitted exam result only after every score component has a valid score that the teacher explicitly confirms, every AI feedback suggestion has a final decision, and every AI feedback review flag is resolved. When there are no AI feedback suggestions, the teacher explicitly confirms that the feedback section is empty. Proctoring alerts do not block release.

For an individual submission, **Approve & Release** checks the workspace on the server. If verification fails, the teacher sees a message for the first incomplete item and the review screen focuses and scrolls to it. If verification succeeds, the result becomes visible to the owning student immediately.

**Release All Reviewed** applies the same server-side gate to each submitted attempt. It releases only verified submissions, leaves incomplete submissions pending (or processing if grading is unfinished), and reports released and skipped counts. Already released results remain released and are not counted as newly released.

The stored/API released state remains `sent` for compatibility; teacher-facing UI labels it **Released**. The normal review workflow cannot un-release a result. An authorized teacher can use the post-release correction flow to update a score or student-visible feedback; corrections are audited and the result stays visible with status `sent`.

## API and data contract

- Review workspace components expose `score`, `maxScore`, `editable`, and `confirmed`.
- Review workspace exposes `feedbackConfirmed` for explicit confirmation when the suggestions list is empty.
- Release verification requires a non-empty set of components, valid scores within each maximum, explicit confirmation for every component, no pending or invalid edited suggestions, and empty-section confirmation when there are no suggestions.
- The first incomplete item is returned as a stable identifier and message so the UI can focus its corresponding control.
- Batch release returns `releasedCount` and `skippedCount`. Missing results, AI-processing submissions, and unverified work are skipped; already released submissions are left unchanged.
- Teacher operations require assignment ownership and teacher role. Student result reads remain scoped to the owning student.
- Review workspace and audit data use the existing JSON workspace and audit table. No database migration is needed for the confirmation fields.
- Post-release correction uses a distinct teacher endpoint, requires complete valid component scores, audits workspace changes, and preserves `sent`.

## Mock data and tests

Automated tests use deterministic synthetic fixtures only. The fixture set covers missing and unconfirmed scores, pending AI feedback, an unconfirmed empty-feedback section, a fully verified submission with a proctoring alert, mixed batch states including missing results and AI processing, and already released submissions. No production seed data or UI-visible mock submissions are added.

## Non-goals

- Changing AI generation or re-running grading during release.
- Making proctoring alerts block release.
- Changing automatic publication behavior for practice assignments.
- Returning released results to an unreleased state.

## Verification and review

- API suite: `apps/api` `gradlew.bat test` — 188 tests passed.
- Teacher UI production build: `npm run build` from `apps/web-teacher` — passed; Vite reports the existing large-chunk warning.
- `git diff --check` — passed.
- Code review approved after fixing the incomplete-score post-release correction case.

See [acceptance criteria](../../.reports/features/verified-score-feedback-release/acceptance-criteria.md) and the canonical [branch delivery report](../../.reports/features/verified-score-feedback-release/report.md).
