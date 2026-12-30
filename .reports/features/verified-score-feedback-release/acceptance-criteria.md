# SCRUM-29 — Verified Score and Feedback Release Acceptance Criteria

## AC1 — Block an individually incomplete submission

**Given** a teacher is reviewing a submitted exam and at least one required component score is unconfirmed or invalid, an AI feedback suggestion remains unresolved, or an AI feedback “Needs Review” flag remains active
**When** the teacher selects **Approve & Release**
**Then** the server rejects release and the submission remains pending review
**And** the teacher sees a clear message naming the first incomplete item
**And** the review screen scrolls to and focuses that item so the teacher can complete it.

## AC2 — Release a fully verified submission

**Given** every required component score is valid and explicitly confirmed (even if unchanged from its AI draft), every AI feedback item has a final review decision, the teacher explicitly confirms the feedback section when it contains no suggestions, and no AI feedback “Needs Review” flags remain
**When** the teacher selects **Approve & Release**
**Then** the submission transitions directly to the released state (`sent` in the API, displayed as **Released** to teachers)
**And** the result becomes available to its owning student immediately, without a separate approval step or delay
**And** a repeated release request does not make the result unavailable or transition it to another state.

## AC3 — Release all verified submissions

**Given** a teacher requests **Release All Reviewed** for an assignment containing a mix of verified, incomplete, AI-processing, and already released submissions
**When** the batch release runs
**Then** only submissions that pass the same 100% verification gate as AC2 are released
**And** unfinished submissions remain in **Pending Review** (or retain their current AI-processing state when AI has not completed)
**And** the response/UI reports how many submissions were released and how many were skipped for incomplete verification
**And** an already released submission is not released a second time.

## AC4 — Keep a released result visible immediately

**Given** an individual or batch release succeeds
**When** the release response completes
**Then** the student’s authorized result view can return the published score and approved student-visible feedback immediately
**And** the system does not wait for another teacher approval action.

## AC5 — Do not un-release results

**Given** a submission is released
**When** a teacher or client attempts to return it to pending review, approved, or another unreleased state through review or release operations
**Then** the system rejects the transition and keeps the result released and visible.

## AC6 — Correct a result after release

**Given** a released result has an incorrect score or student-visible feedback
**When** its authorized teacher submits a correction
**Then** the correction is audited and the student-visible result updates immediately
**And** the submission remains Released and visible throughout.

## AC7 — Use synthetic fixtures for verification tests

**Given** automated tests exercise single and batch release
**When** the test fixtures are seeded
**Then** they include synthetic cases for unconfirmed/missing scores, pending feedback, unresolved flags, fully verified submissions, mixed batch outcomes, and already released submissions
**And** test-only fixtures do not create production records or appear as real student submissions.

## Cross-cutting cases

- A teacher who does not own the class/assignment cannot release its submissions.
- A student cannot read another student’s released result.
- Server-side verification is authoritative even if the browser UI is modified or bypassed.
- A concurrent save or release cannot bypass the verification gate; stale versions return a conflict and require reload.
- A failed release leaves visibility and status unchanged.
- The verification response identifies the first incomplete item in deterministic review order.

## Confirmed decisions

- Each score requires explicit teacher confirmation, including unchanged AI values.
- Only unresolved AI feedback flags block release; proctoring alerts do not.
- An empty feedback section requires explicit teacher confirmation.
- Post-release corrections are in scope for score and student-visible feedback; they keep the result Released and are audited.
- Persist/API status remains `sent`; teacher-facing status is **Released**.
