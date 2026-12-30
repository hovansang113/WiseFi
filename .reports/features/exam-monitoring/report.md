# Exam Monitoring — Consolidated Feature Report

- Type: Feature
- Scope: Full-stack
- Source branch: `feature/exam-monitoring-stage-4`
- Slug: `exam-monitoring`
- Date: 2026-12-30
- Status: Partial

This is the umbrella report for the exam-monitoring workstream. The former `.reports/features/exam-monitoring-stage-4` folder and related report folders have been consolidated under `.reports/features/exam-monitoring`. Phase-level reports remain the detailed source of implementation and verification evidence.

## Summary

The workstream covers assignment monitoring settings, student pre-check and in-attempt camera/fullscreen/tab/face signals, backend event persistence, teacher review and evidence access, student dashboards, submission coordination, eye detection, and log summaries. Monitoring signals are review evidence; the system does not make automatic misconduct decisions or apply score penalties.

Phase 4 assignment settings and persisted monitoring are reported complete. Phase 5 teacher review and evidence access are implemented, but the overall workstream remains partial because retention purge policy is pending. Device and lighting validation and runtime Cloudinary configuration are also recorded as follow-ups in the detailed reports.

## Phase status

| Phase | Topic | Status | Detailed report |
|---|---|---|---|
| 1 | Tab visibility and local event signals | Done for phase scope; backend persistence came later | [Phase 1 report](phase-1/report.md) |
| 2 | Camera permission and camera state | Done for phase scope | [Phase 2 report](phase-2/report.md) |
| 3 | Face Landmarker signals | Partial; device/lighting pilot remains | [Phase 3 report](phase-3/report.md) |
| 4 | Assignment settings and persisted exam monitoring | Done | [Phase 4 report](phase-4/report.md) |
| 5 | Teacher review, evidence access, retention, and rollout | Partial; retention policy/purge remains | [Phase 5 report](phase-5/report.md) |

## Related reports

- [Current system baseline](related/current-system/report.md)
- [Student pre-check and admission gate](related/precheck/report.md)
- [Student dashboard and per-student review](related/student-dashboard/report.md)
- [Monitoring log summary](related/log-summary/report.md)
- [Submission log](related/submission-log/report.md)
- [Eye detection](related/eye-detection/report.md)
- [Teacher assignment management](related/teacher-assignment-management/report.md)
- [QR and exam monitoring overview](related/overview.md)

## Remaining follow-ups

- Select a retention duration and anchor date before implementing event/evidence purge.
- Run a varied-device and lighting pilot for face and eye signals.
- Set Cloudinary runtime credentials to enable private still-evidence uploads in deployed environments.

For folder navigation, see [README.md](README.md). For phase-level criteria, use each phase's `acceptance-criteria.md` file.
