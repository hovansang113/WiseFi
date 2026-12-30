# Exam Monitoring Pre-check — Acceptance Criteria

## Scope

For every assignment in Exam mode, the student must complete a monitoring readiness check before the writing attempt starts. Practice assignments are unchanged.

## Acceptance Criteria

| ID | Given | When | Then |
|---|---|---|---|
| AC-1 | A student is on the pre-exam page for an Exam assignment | They try to enter the test without acknowledging face-signal processing | Entry is blocked with a clear explanation of camera use, locally processed face signals, event delivery, still-image evidence, and external model/runtime loading |
| AC-2 | The student has acknowledged the notice and the browser supports camera and fullscreen | They press the pre-check/start button | The app requests fullscreen and camera permission from that user action, verifies a live camera stream, and confirms at least one face can be detected before opening the editor |
| AC-3 | Camera permission is denied/unavailable, fullscreen is refused/unavailable, or no face is detected | The pre-check fails | No writing attempt/editor is opened; any stream acquired for the failed pre-check is stopped and a recovery message is shown |
| AC-4 | Camera and face checks pass and fullscreen is active | The app opens the editor and starts an attempt | The same camera stream remains active, the face-signal consent applies to the attempt, and camera/fullscreen monitoring is required during the Exam |
| AC-5 | The assignment is Practice mode | The student starts it | The camera/fullscreen pre-check is not requested |
| AC-6 | The student is on the assignment information screen | They select “Kiểm tra trước khi làm” | A dedicated pre-check screen opens with a live camera preview on the left and per-condition readiness on the right; entry remains blocked until required checks pass |
| AC-7 | The student leaves the pre-check or the pre-check fails | They return or retry | The UI explains the failing condition, allows another check, and stops any camera stream that is not handed to the active attempt |

## Notes

- This change makes camera and fullscreen mandatory for all Exam assignments, even when the assignment flags were previously false. Teacher-level per-assignment settings need to be reconciled if they should remain authoritative.
- Face landmarks are processed in the browser. The existing runtime/model are downloaded from external hosts; the existing consent notice also discloses usage/performance telemetry to Google. Proctor signals are sent to the backend, and the existing evidence flow uploads still images only for multiple-face events.
- This is a technical readiness check, not an identity verification or automatic misconduct decision.
