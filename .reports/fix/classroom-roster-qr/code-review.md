# Code review: classroom roster and QR

- Reviewed branch: `fix/classroom-roster-qr`
- Base HEAD: `745bb4ed2429ba4fbab5540a26165906a36e9fbc`
- Scope: feature diff for class info, join code/QR, and student roster
- Verification: `git diff --check` clean; tests/build not run
- Verdict: Approve with verification pending

## Findings

### Resolved — distinguish detail-load errors from an empty roster

`TeacherClassDetailRoute` now carries a detail error state and exposes retry/back actions, so the roster empty state is shown only after successful detail loading.

### Resolved — plaintext join-code storage

The implementation now stores AES-256-GCM ciphertext, nonce, and key version. The key is loaded from `WISEFI_CLASSROOM_INVITE_ENCRYPTION_KEY` outside the database and is only used by the backend after teacher role and class ownership checks. New lookup hashes use a separately derived HMAC key; SHA-256 lookup is retained only as a compatibility fallback for old codes.

### Resolved — offline enumeration of the short join code

New codes use HMAC-SHA256 with a lookup key derived from the external master secret. Student joins still try the legacy SHA-256 lookup after the HMAC lookup so existing codes remain usable until their class code is rotated.

## Review notes

- The teacher endpoint checks role and class ownership before returning the roster and invite data.
- Create and class-detail responses containing invitation secrets use `Cache-Control: no-store`.
- The roster uses one DTO projection over `classroom_members` and `users`; it does not introduce an N+1 query.
- Legacy code replacement is performed on the first class-detail request, and the UI shows the teacher a notice to share the new code.
- Legacy SHA-256 rows remain enumerable until that class is opened and rotated. The selected lazy-rotation flow preserves existing codes until then.
- Encryption key version is currently fixed at 1; the key must remain stable until a versioned re-encryption flow is implemented.
- Existing service tests were adapted to assert encrypted-code round trips. No automated tests were added for the roster query or legacy-code replacement behavior, and tests/build have not been run.
- `.agents` staged files and the `../../../.gitignore` change were present in the worktree but excluded from this feature review.
