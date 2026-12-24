# Phase 2 — Camera permission và camera state

- Type: Feature
- Scope: FE student portal
- Branch: `feature/proctoring-tab-monitor`
- Date: 2026-12-23
- Status: Done for Phase 2; events are local dev mocks and no video is stored or transmitted.

## Implementation

- Added explicit user-triggered `getUserMedia({ video: true, audio: false })` flow with permission/device error messages.
- Added muted inline camera preview, active/interrupted/stopped status, retry and manual stop control.
- Tracks `mute`, `unmute` and `ended`; manual stop has its own local event type instead of being mislabeled as interruption.
- Stops all tracks and invalidates pending permission requests when attempt identity/monitoring state changes or the route unmounts.
- Camera control is shown only for the dev monitoring adapter and an active exam attempt.

## Review

- Verdict: Approve after fixing the pending-request cleanup race.
- Findings: No remaining blocking findings. Review covered permission flow, retry lifecycle, track cleanup and local-only behavior.

## Verification

- Build/tests not run.
- No camera API or backend persistence test was performed.

## References

- [MDN: `getUserMedia()`](https://developer.mozilla.org/en-US/docs/Web/API/MediaDevices/getUserMedia)
- [MDN: `MediaStreamTrack` mute event](https://developer.mozilla.org/en-US/docs/Web/API/MediaStreamTrack/mute_event)
- [MDN: `MediaStreamTrack` unmute event](https://developer.mozilla.org/en-US/docs/Web/API/MediaStreamTrack/unmute_event)
- [MDN: `MediaStreamTrack` ended event](https://developer.mozilla.org/en-US/docs/Web/API/MediaStreamTrack/ended_event)

