# Phase 4 — Assignment settings and persisted exam monitoring

- **Type:** Feature
- **Scope:** Full-stack (teacher settings, student monitoring, backend persistence)
- **Branch:** `feature/exam-monitoring-stage-4`
- **Slug:** `exam-monitoring-stage-4`
- **Date:** 2026-12-25
- **Status:** In progress

## Codebase findings

- Teacher assignments are created from `AssignExamDialog` in `apps/web-teacher/src/features/exams/pages/teacher-exam-page.jsx` and posted to `POST /api/teacher/exams/versions/{id}/assignments`.
- The assignment request currently has `monitorTab` and `recordingRequired`; the dialog labels `recordingRequired` as “Yêu cầu camera”. The DB trigger separately uses `recording_required` to gate legacy `share_*` events and a legacy `screen_recordings` table exists.
- Student pre-exam maps `recording_required` to `cameraRequired`, checks camera access, and stops the temporary stream. The editor camera hook opens it again after an explicit click.
- `useExamTabMonitoring` also requests fullscreen resume even when tab monitoring is off. Fullscreen enforcement must become its own assignment option.
- There is no proctor event API or Cloudinary integration. Existing event adapters are local dev storage.
- Face Landmarker currently checks face count only at a bounded cadence; facial transformation matrices are disabled and head-turn/gaze signals do not exist.

## Requirement

Teachers choose camera and fullscreen requirements per exam assignment. During a monitored active attempt, keep the camera on, require fullscreen, log camera/fullscreen transitions and thresholded face absence, head-turn, gaze-away and multiple-person signals. Face analysis keeps the existing separate per-attempt student opt-in and privacy disclosure. On multiple-person detection, capture bounded still evidence only and upload through Cloudinary authenticated assets. Do not store or send video. Pause/block the student from continuing until required camera/fullscreen is restored. Events are review signals, not automatic misconduct decisions.

## Acceptance criteria

| # | Given / When / Then | Status | Notes |
|---|---|---|---|
| AC-1 | Given a teacher assigns an exam, when they select camera/fullscreen options, then those options are persisted independently and returned in assignment/student data. | Done | Added independent `monitor_camera` and `monitor_fullscreen` fields; legacy `recording_required=true` migrates to camera monitoring. |
| AC-2 | Given a student starts an exam with camera required, when pre-exam readiness is checked and editor opens, then camera permission is required and monitoring starts only for the real `in_progress` attempt. | Done | Pre-exam readiness checks camera and flags; editor camera starts via user gesture and is scoped to the active exam attempt. |
| AC-3 | Given an assignment requires fullscreen, when an active attempt starts or exits fullscreen, then the student must enter/resume fullscreen before continuing and fullscreen enter/exit transitions are logged. | Done | Fullscreen is assignment-gated and transitions are sent to the event API. |
| AC-4 | Given camera is required, when it is denied, stopped, muted, lost or restored, then the student cannot continue until camera is active and every transition is recorded. | Done | Resume modal blocks the attempt until active; camera start/stop/interruption/recovery events are persisted. Event delivery retries three times and reports failure to the student. |
| AC-5 | Given the student separately opts in to face analysis and the active camera monitor observes a signal continuously past its configured threshold, when face absence, head-turn, gaze-away or multiple people begins/recovers, then it emits one event for each transition with bounded signal metadata. | Done | 5-second defaults, configurable per signal, transition-based logging. Face analysis remains opt-in; thresholds need varied-device/lighting pilot review. |
| AC-6 | Given an authenticated student submits an event for their own active exam attempt and enabled monitor type, when it passes validation, then the backend stores event type, observed time, received time and idempotency key. | Done | JWT student identity, attempt ownership/status/mode, monitor config and request bounds are validated. |
| AC-7 | Given an attempt belongs to another student, is not `in_progress`, is practice, or the corresponding assignment monitor is disabled, when an event is submitted, then it is rejected with no persisted event. | Done | Ownership mismatch and invalid attempt are returned as not found; disabled event kind is rejected. |
| AC-8 | Given a client retries an event after a network error, when it resubmits the same client event ID, then backend returns the existing result and does not create a duplicate. | Done | Unique `(attempt_id, client_event_id)` and stable client ID per bounded retry sequence. |
| AC-9 | Given multiple people remain detected past threshold, when the client captures evidence, then at most three JPEG/PNG stills of no more than 5 MB each per detection interval are uploaded as Cloudinary `authenticated` assets; video uploads are rejected. | Done | Implemented private authenticated image upload, image validation and max three evidence images per event. Cloudinary credentials are not configured here; events still persist and evidence requests report unavailable until env vars are supplied. |
| AC-10 | Given the event or evidence APIs are called, when authorization is checked, then only the owning student can append records to their active attempt; no student can read another student's evidence. | Done | Upload is scoped to the authenticated owner and active attempt; no student read endpoint is exposed. Teacher review is deferred. |

## API contracts (draft)

- `POST /api/student/attempts/{attemptId}/proctor-events`
- Event body: `{ "clientEventId": "<uuid>", "eventType": "camera_interrupted", "observedAt": "<ISO-8601>", "durationMs": 1200, "signal": { ...bounded values... } }`.
- Evidence body: multipart image upload associated with an accepted `multiple_faces` event; only JPEG/PNG, <=5 MB, <=3 images per detection interval.
- Cloudinary environment variables: `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`. Secrets stay out of source control.

## Database and compatibility implications

- Add a forward Flyway migration after V10. Add assignment flags and update practice constraints.
- Copy current `recording_required` values to `monitor_camera` so assignments created by the existing UI retain camera behavior. Keep `recording_required` for legacy schema/recording semantics; do not persist new video.
- Expand `proctor_events` check constraint and trigger: tab events use `monitor_tab`, camera/face/evidence events use `monitor_camera`, fullscreen events use `monitor_fullscreen`, and legacy share events keep their existing gate.
- Add idempotency key, optional duration/signal metadata, observed/received time mapping and an evidence-reference table containing Cloudinary public ID and safe image metadata only.
- Store no image bytes or video bytes in MySQL.

## Implementation order

1. Add migration/entity/DTO fields for assignment monitor options and event/evidence persistence.
2. Add teacher assignment toggles and expose flags through student dashboard and pre-exam APIs.
3. Separate fullscreen enforcement from tab logging and enforce camera/fullscreen resume gates in the student attempt.
4. Add backend event and authenticated evidence upload APIs with ownership, status, type, size, count, idempotency and rate validation.
5. Add transition-based head/gaze signals and persist them through the event adapter/API.
6. Review changes and produce the final report using `report-template.md` in this folder.

## Deferred

- Teacher review UI and evidence viewing/signed access.
- Retention, purge schedule and rollout beyond development.
- Cross-device/lighting pilot and final calibration of head-turn/gaze thresholds.
