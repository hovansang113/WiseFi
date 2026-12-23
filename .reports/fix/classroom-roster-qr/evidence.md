# PR evidence: classroom roster and on-demand QR

- Branch: `fix/classroom-roster-qr`
- Base branch: `main`
- Automated API checks: **Passed — 30 tests, 0 failures, 0 errors.**
- Web teacher production build: **Passed** with `node_modules/.bin/vite.cmd build` from `../../../apps/web-teacher`.
- Manual interface check: The requester confirmed testing the class information view after the invite URL was removed.

## API test results

Run from `apps/api`:

```powershell
.\gradlew.bat test --tests com.wisefi.api.dashboard.controller.TeacherDashboardControllerTests --tests com.wisefi.api.dashboard.repository.TeacherDashboardRepositoryTests --tests com.wisefi.api.class_management.StudentJoinClassIntegrationTests --tests com.wisefi.api.class_management.service.ClassroomServiceTests --tests com.wisefi.api.class_management.service.ClassroomJoinServiceTests --tests com.wisefi.api.WiseFiApiApplicationTests
```

| Test suite | Passed | Failures | Errors |
| --- | ---: | ---: | ---: |
| `TeacherDashboardControllerTests` | 5 | 0 | 0 |
| `TeacherDashboardRepositoryTests` | 5 | 0 | 0 |
| `StudentJoinClassIntegrationTests` | 2 | 0 | 0 |
| `ClassroomServiceTests` | 3 | 0 | 0 |
| `ClassroomJoinServiceTests` | 7 | 0 | 0 |
| `WiseFiApiApplicationTests` | 8 | 0 | 0 |
| **Total** | **30** | **0** | **0** |

Gradle XML results are available locally under `../../../apps/api/build/test-results/test/`.

## Web build result

Run from `apps/web-teacher`:

```powershell
.\node_modules\.bin\vite.cmd build
```

Result: Vite production build completed successfully.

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
