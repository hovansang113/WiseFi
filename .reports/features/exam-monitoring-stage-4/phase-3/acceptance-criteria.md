# Phase 3 — Face Landmarker signals

1. Face Landmarker initializes only when the local-dev feature flag is enabled, an active exam attempt has camera permission/stream, and the student opts in to the face signals and disclosed MediaPipe metrics.
2. Inference runs only on new video frames and at a bounded cadence of 2 frames per second by default.
3. `face_not_detected` is recorded once after continuous absence reaches the configured threshold; a face return resolves the local signal.
4. `multiple_faces` is recorded once after more than one face is continuously detected for the configured threshold; returning to one or zero faces resolves that signal.
5. Model loading and inference failures produce a technical error state and never become a face absence event.
6. Frames and video are not recorded or uploaded. Face events stay in the local dev adapter; no API or database contract is added.
7. Consent withdrawal, camera stop/interruption, attempt changes, and unmount cancel the animation loop, remove listeners, and close the landmarker.

## Out of scope

- Gaze, identity recognition, automated misconduct decisions, penalties, backend persistence, and teacher review UI.
