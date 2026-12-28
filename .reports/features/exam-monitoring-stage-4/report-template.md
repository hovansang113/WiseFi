# Report: <Title>

- **Type:** Feature | Bug fix
- **Scope:** FE | BE | Full-stack
- **Branch:** `<feature|fix>/<slug>`
- **Slug:** <slug>
- **Date:** <YYYY-MM-DD>
- **Status:** Done | Partial | Blocked
- **Spec:** `spec/features/<slug>.md` (if applicable)
- **Report path:** `.reports/<features|bugs>/<slug>/report.md`

## Summary

One-paragraph summary of what was done and the outcome.

## Acceptance Criteria

| # | Acceptance Criterion | Status | Notes |
|---|---|---|---|
| AC-1 | ... | Done / Partial / Not done | ... |

## Implementation status

- **Overall:** Done / Partial / Blocked
- **FE checks (`npx tsc --noEmit`, build):** Pass / Fail / N/A
- **BE tests (`mvnw test` / targeted):** Pass / Fail / N/A
- **Unimplemented / partial ACs:** list with reasons
- **Deviations from plan:** list

## File changes

| Status | File | Description |
|--------|------|-------------|
| M/A/D | path/to/file | ... |

## Review results

- **Verdict:** Approve / Request changes
- **AC satisfaction:** AC-1 Done, AC-2 Partial, ...

### Findings

**Critical**
- `path/to/file:line` - issue - impact - suggested fix

**High**
- ...

**Medium**
- ...

**Low / Nitpicks**
- ...

## Testing results

### Unit/Build Tests
- Command: ...
- Result: ...

### API Tests (if applicable)
| Endpoint | Method | Expected | Actual | Result |
|----------|--------|----------|--------|--------|

## Open items / follow-ups

- Blocking open questions
- Deferred items
- User decisions needed
