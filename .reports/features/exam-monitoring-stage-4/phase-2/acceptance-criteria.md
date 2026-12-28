# Acceptance criteria — Phase 2: camera permission và camera state

1. Camera access is requested only after the student activates the camera control; no audio permission is requested.
2. Permission denial, missing camera, unsupported/insecure browser context, busy camera, and generic device errors show understandable Vietnamese feedback and allow retry.
3. When access succeeds, a muted, inline local preview is shown; no video is recorded, uploaded, or streamed.
4. `mute` marks the camera interrupted; `unmute` marks it recovered; `ended` marks interruption and removes the stale preview.
5. Student can stop an active camera; this is logged separately as a manual stop and does not automatically end the exam.
6. Track listeners and all stream tracks are cleaned up on route/attempt change and unmount, including a permission prompt that resolves after leaving the route.
7. Camera monitoring only runs for an active exam attempt in dev mock mode; no fake attempt IDs or backend endpoint are used.
8. Camera status and local event counts remain independent from editor/question state.

