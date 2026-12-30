# Additional text word limit validation

- Type: bug
- Scope: BE
- Branch: `feature/Scrum-35-bulk-text-submissions-score-edits`
- Slug: `additional-text-word-limit-validation`
- Date: 2026-12-30
- Status: Partial

## 1. Requirement

Ensure additional text uploads cannot bypass configured word-count limits when the exam has multiple Essay questions or no Essay question.

## 2. Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| 1 | Use configured and prompt-derived limits from Essay questions. | Done | Applies to every Essay question. |
| 2 | Combine applicable limits with task instructions. | Done | Uses the common allowed range across all configured bounds. |
| 3 | Reject a submission when configured bounds conflict. | Done | Returns a clear per-item validation error. |
| 4 | Keep instruction-based validation for exams without Essay questions. | Done | Uses parsed task instructions. |

## 3. Implementation Summary

Word limits are now resolved across all Essay questions and assignment instructions. The validator uses the strongest configured minimum and maximum, preventing uploads from passing by bypassing limits on additional Essay questions. Conflicting bounds produce a validation error.

## 4. File Changes

| Status | File | Description |
|--------|------|-------------|
| Modified | `apps/api/src/main/java/com/wisefi/api/submission/service/AdditionalTextSubmissionService.java` | Resolves and applies combined word limits. |

## 5. Review Results

- Verdict: Approve
- Findings by severity: None.

## 6. Testing Results

### Unit/Build Tests

- Command: Not run
- Result: Not run in this pass; static review completed.

### API Tests

- Not run.

## 7. Open Issues / Follow-ups

- Add and run focused service tests in a test-enabled verification pass.
