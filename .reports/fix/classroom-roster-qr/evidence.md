# PR evidence: classroom roster and on-demand QR

- Branch: `fix/classroom-roster-qr`
- Base branch: `main`
- Automated API checks: Passed, 30 tests and 0 failures.
- Web teacher production build: Passed with `node_modules/.bin/vite.cmd build` from `../../../apps/web-teacher`.
- Manual interface check: The requester confirmed testing the class information view after the invite URL was removed.

## Verified behavior

- Class details include the class join code and a copy button.
- The invite URL is hidden from the class information tab.
- QR data is loaded only after selecting **Tạo QR**.
- The teacher class detail and QR endpoints enforce teacher ownership and return `Cache-Control: no-store`.
- Student roster fields include name, email, and join date.

## Commits

- `0226b09` — secure join codes and teacher class details API
- `6f92bae` — class information, roster, and on-demand QR UI
- `53cb641` — feature documentation

## Screenshot

No screenshot file was added to the repository. The requester reviewed the local UI directly.
