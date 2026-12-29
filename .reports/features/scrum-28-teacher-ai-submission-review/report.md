# Teacher AI Submission Review

- Type: feature
- Scope: Full-stack
- Branch: `feature/Scrum-28-Teacher-ai-submission-review`
- Slug: `scrum-28-teacher-ai-submission-review`
- Date: 2026-12-28
- Status: Partial — Phase 2 implemented; latest backend verification blocked by unavailable Gradle plugin resolution

## 1. Requirement

As a teacher, view the original submission beside AI results in a split-view, edit component scores, add comments per sentence, resolve AI suggestions marked “Needs Teacher Review”, and mark submissions reviewed. The submissions list must support pending and flagged review filters, show student/time/proctoring/status data, and load within the agreed 2-second target. Score and comment changes require an audit trail. The split-view must work at widths of at least 1024px.

## 2. Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| AC1 | Load a task submission list with name, time, alert count, and review status within 2 seconds | Defined | Measurement environment/dataset needs agreement |
| AC2 | Filter pending and flagged submissions | Implemented | Flagged filter maps to unresolved AI suggestions; proctor alerts remain separate |
| AC3 | Show original writing and AI review in responsive split-view | Defined | User-supplied PNG reviewed; see design-review.md for AC/design differences |
| AC4 | Edit criterion scores within each maximum and recalculate total | Implemented | Component maxima derive from question weights and configured criteria; latest backend changes need rerun |
| AC5 | Save sentence-linked teacher comments and show them in student results | Defined | Requires persistence and student results contract extension |
| AC6 | Accept/edit/reject flagged suggestions and clear review flag | Implemented | Suggestion resolution is persisted and audited; latest backend changes need rerun |
| AC7 | Mark reviewed and make ready for release | Implemented | Uses `approved`; result release stays separate; latest backend changes need rerun |
| AC8 | Audit score/comment edits with teacher ID and timestamp | Defined | Existing review timestamp does not capture actor or edit history |
| AC9 | Keep both panels usable at widths >=1024px | Defined | 1440px PNG reviewed; 1024px behavior still requires implementation verification |

## 3. Implementation Summary

No product code was changed. BA artifacts were prepared in the feature spec and this report folder. Existing teacher submission APIs already support a status-filtered list and review detail, but the current review model contains a total score, string writing criteria, and topic-level AI feedback. Criterion scores, sentence comments, suggestion actions, and detailed audit events are not present in the inspected contracts.

## 4. File Changes

| Status | File | Description |
|--------|------|-------------|
| Added | `spec/features/teacher-ai-submission-review.md` | Feature scope, contract map, gaps, risks, implementation order, and decisions |
| Updated | `spec/INDEX.md` | Added the new feature specification to the index |
| Added | `.reports/features/scrum-28-teacher-ai-submission-review/acceptance-criteria.md` | Testable ACs and cross-cutting cases |
| Added | `.reports/features/scrum-28-teacher-ai-submission-review/report.md` | Phase 1 report; future implementation phases remain pending |

## 5. Review Results

- Verdict: Pending review
- Findings by severity: No code review performed in Phase 1.

## 6. Testing Results

### Unit/Build Tests

- Not run; Phase 1 is requirements and contract analysis only.

### API Tests

- Not run; Phase 1 is requirements and contract analysis only.

## 7. Open Issues / Follow-ups

- Decide the meaning and lifecycle of “Flagged for Review”.
- Define rubric criterion IDs, per-criterion maxima, total calculation, and precision.
- Decide whether the reviewed state maps to `approved` or is a new workflow state.
- Confirm which assignment modes and source fields are in scope for writing review.
- Define how resolved AI suggestions appear to students and whether suggestion actions are audited.
- Define the 2-second list performance measurement environment and expected data volume.
- Figma metadata identified split-view frame `84:774`, but the MCP tool call limit prevented retrieving its screenshot/design context.

## 8. User-supplied screenshot review

Added [design-review.md](design-review.md) after reviewing the supplied TC-09b PNG. Updated the feature spec with this evidence. The screenshot supplies visual layout despite the MCP call limit. It does not establish production rubric configuration or list-filter semantics. Review completion will follow AC7, which separates readiness for release from publication. No product code or tests changed.

## 9. Phase 2 implementation and review

- Teacher and student apps build successfully with local Vite binaries after the latest frontend edits. Both builds warn that the main JavaScript bundle exceeds 500 kB.
- Reviewer static re-review found no unresolved Critical/High issues. Two Medium findings were addressed: legacy teacher totals are displayed separately from inferred component values, and router navigation warns about unsaved edits.
- A prior backend run passed compileJava and 27 targeted tests. Later changes (workspace integration, event counts, suggestion filtering, and legacy score display) were not covered by that pass.
- Final backend rerun using cached Gradle 9.9.4 failed during settings plugin resolution: org.gradle.toolchains.foojay-resolver-convention:1.0.0 could not be resolved from the Gradle Plugin Repository in this network-restricted environment. Backend compilation/tests for the latest tree remain unverified.
- git diff --check completed without whitespace errors (Git reported only a line-ending normalization warning).
- AC1's <=2 second performance target has not been measured under an agreed dataset and environment. 1024px visual behavior has not been manually inspected in a browser.

## 10. Migration numbering correction

After `origin/main` added migrations V21–V23, the Scrum-28 migrations were renumbered consecutively to V24–V26 to prevent Flyway duplicate-version startup failure. The current migration directory has one migration for each version through V26. Database migration execution has not been verified in this environment.

## 11. Recovery for databases that ran the first Scrum-28 migrations

Added [flyway-recovery.md](flyway-recovery.md) for databases with the original Scrum-28 V21–V23 checksums. It instructs operators to back up, verify exact history checksums, remove only those three successful history rows, then allow the current upstream V21–V23 and feature V24–V26 to run. V24 now uses idempotent table creation so workspace tables from the first feature build are preserved. No database history or schema was changed by this code edit.
## 12. Student Dashboard Assignment Visibility

- Requirement: show students only teacher-approved exam versions that are currently assigned to their class.
- Updated both student dashboard and class detail queries to require `AssignmentEntity.active = true` and `ExamVersionEntity.approvedAt IS NOT NULL`.
- Added `StudentDashboardRepositoryTests` covering approved/active visibility, unapproved versions, and inactive assignments with an existing started attempt.
- Verification: `git diff --check` passed. Targeted Gradle test could not start because the wrapper distribution download was blocked by the environment (`Permission denied: getsockopt` for `services.gradle.org`).
