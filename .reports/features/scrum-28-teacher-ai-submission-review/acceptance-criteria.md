# Scrum-28 — Teacher AI Submission Review Acceptance Criteria

## AC1 — Load the assigned task submission list

**Given** a teacher is authorized for a class and has selected an assigned task  
**When** the teacher opens that task’s submissions page  
**Then** the list shows each submitted student’s name, submission time, proctoring alert count (zero when none), and review status  
**And** the list is available within 2 seconds under the agreed test environment and dataset size.

## AC2 — Filter submissions by review status

**Given** the submission list is open  
**When** the teacher applies the “Pending Review” filter  
**Then** only submissions in the pending-review state are shown.  
**Given** the submission list is open  
**When** the teacher applies the “Flagged for Review” filter  
**Then** only submissions matching the agreed flagged-state definition are shown.

## AC3 — Open the split-view review screen

**Given** a teacher is viewing the assigned task’s submission list  
**When** the teacher opens a writing submission  
**Then** the review screen shows the original submitted writing with stable sentence numbers in one panel  
**And** the other panel shows AI draft scores by rubric component, inline feedback annotations, and topic analysis  
**And** the view follows the referenced Figma split-view design at viewport widths of at least 1024px.

## AC4 — Edit criterion scores and recalculate total

**Given** a submission has rubric criteria with configured maximum scores  
**When** the teacher changes a criterion score to a valid value from 0 through that criterion’s maximum  
**Then** the score is saved  
**And** the total is recalculated from all current component scores.  
**When** the teacher enters a value below 0, above the criterion maximum, or with unsupported precision  
**Then** the change is rejected with an actionable validation message and existing saved scores remain intact.

## AC5 — Add a comment to a sentence

**Given** the original submission is displayed with sentence numbers  
**When** the teacher selects a sentence, enters a comment, and saves it  
**Then** the comment is persisted with that submission and sentence anchor  
**And** the same comment is visible beside the matching sentence in the student’s result view after results are released.

## AC6 — Resolve a flagged AI feedback suggestion

**Given** an AI feedback suggestion is marked as requiring teacher review  
**When** the teacher accepts, edits and saves, or rejects the suggestion  
**Then** the chosen resolution is persisted  
**And** the “Needs Teacher Review” flag is cleared for that suggestion  
**And** any student-visible feedback follows the agreed behavior for each resolution.

## AC7 — Mark a submission reviewed

**Given** a teacher has completed review of a submission and all required review flags are resolved  
**When** the teacher selects “Mark as Reviewed”  
**Then** the submission moves from pending review to the agreed reviewed/ready-for-release state  
**And** the updated state appears in the submission list  
**And** the result is not visible to the student until the existing release action succeeds.

## AC8 — Audit score and comment changes

**Given** an authorized teacher changes a criterion score or adds/edits/deletes a sentence comment  
**When** the change is persisted  
**Then** an audit entry records teacher ID, timestamp, target submission/criterion/sentence, and the before/after values (or created/deleted state).  
**And** audit data is not editable through the teacher review interface.

## AC9 — Responsive split-view

**Given** the teacher opens the split-view at a viewport width of 1024px or greater  
**When** the review screen is rendered  
**Then** both the original submission and AI review panels are visible together without horizontal page overflow  
**And** score, comment, feedback-resolution, and review-completion controls remain usable.

## Cross-cutting access and consistency cases

- A teacher who does not own the class/assignment cannot list, open, change, or review its submissions.
- A student cannot read another student’s sentence comments or unpublished results.
- While AI analysis is processing or absent, the UI shows the actual pending state and does not invent scores or feedback.
- When a review action changes a status, list rows and filter counts update consistently.
- Concurrent updates must not silently discard another teacher’s saved edit; use a defined conflict response or version strategy.

## Decisions required before implementation

1. Define whether “Flagged for Review” is a submission status, a suggestion-level flag, a proctoring flag, or a combined filter, and how it is cleared.
2. Define the rubric contract: stable criterion ID, maximum points, aggregation rule, and decimal precision.
3. Confirm whether “Reviewed” maps to existing `approved` or requires a distinct state. The current release flow is `pending_review` → `approved` → `sent`.
4. Confirm supported assignment modes and the canonical source field for original writing.
5. Define the student-visible result of accepted, edited, and rejected suggestions, and whether those resolutions are audited.
6. Define the performance measurement setup for the 2-second list target.
