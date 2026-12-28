# Phase 3 — Face Landmarker signals

- Type: Feature
- Scope: FE student portal
- Branch: `feature/proctoring-tab-monitor`
- Date: 2026-12-24
- Status: Partial — local-dev implementation; device/lighting pilot pending

## Requirement

Add thresholded face-absence and multiple-face signals to the active exam monitoring flow. Keep video local, make face checks opt-in, and never infer cheating or penalties.

## Acceptance criteria

| # | Acceptance criterion | Status | Notes |
|---|---|---|---|
| 1 | Local-dev feature flag, active attempt, active camera, and separate student opt-in are all required. | Done | Flag: `VITE_ENABLE_PROCTORING_FACE_SIGNALS=true`; consent resets when the component/attempt changes. |
| 2 | Inference cadence is bounded and duplicate video timestamps are skipped. | Done | At most 2 inferences per second; continuity resets across long frame gaps or hidden tabs. |
| 3 | Absence and multiple-face events emit once per thresholded interval and resolve on recovery. | Done | Default thresholds: 5 seconds, configurable from 1–30 seconds. Events are transition-only. |
| 4 | Model and inference failures are technical states, not absence events. | Done | Invalid result shape also enters the technical error path. |
| 5 | Camera frames are not recorded/uploaded; events remain local in dev. | Done | The consent notice discloses MediaPipe runtime/model downloads and Google usage/performance metrics. |
| 6 | Stop, attempt change, consent withdrawal, and unmount clean up inference resources. | Done | Cancels animation frame, removes track listeners, and closes the landmarker. |
| 7 | Device/lighting pilot and independent review pass. | Partial | Reviewer approved; device/lighting pilot remains pending. |

## Implementation summary

- Added a lazy MediaPipe Face Landmarker hook using video mode and a maximum of two faces.
- Added a dev-only local face event adapter with absence and multiple-face transition events.
- Added explicit face-signal opt-in and disclosure that frames stay on device while MediaPipe sends usage/performance metrics to Google.
- Added `../../../.env.example` defaults; face signals remain disabled unless explicitly enabled.

## Review and verification

- `git diff --check`: passed.
- Tests/build: not run.
- Independent review: Approve; no actionable findings.
- Device/lighting pilot: pending.

## References

- [MediaPipe Face Landmarker package](https://www.npmjs.com/package/%40mediapipe/tasks-vision)
- [MediaPipe Tasks Privacy Notice](https://developers.google.com/edge/mediapipe/solutions/privacy)
