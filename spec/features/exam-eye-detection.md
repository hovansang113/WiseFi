# Exam eye detection

## Scope

Use Face Landmarker eye contour landmarks to verify both eyes during camera pre-check and log sustained eye-closed or unavailable-eye signals during a camera-required exam.

## Behavior

- Pre-check samples the camera several times. Admission requires one sample with both eye aspect ratios above the open threshold.
- A short blink does not create an event. Sustained closed eyes or missing eye contour landmarks are recorded after `VITE_PROCTOR_EYES_CLOSED_MS` (default 5 seconds).
- Recovery events are emitted when eyes reopen or eye contours become detectable again.
- Eye events are review signals and do not independently pause the attempt. Existing camera/face/fullscreen gates continue to apply.
- Eye events are stored through the existing attempt-linked proctor event API. No separate eye image or video is uploaded.

## Limits

Eye aspect ratio is an estimate from browser-side landmarks. Lighting, camera angle, eyewear, occlusion, and landmark quality can affect classification. Review signals are not proof of intent.
