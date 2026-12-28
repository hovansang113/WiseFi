# WiseFi

Monorepo dùng Java 25 và Spring Boot Gradle cho API, React và Vite cho hai giao diện, MySQL 8.4 cho database local. Cài Node.js 22.12 trở lên trên nhánh Node 22 hoặc dùng phiên bản tương thích với yêu cầu trong `package.json`.

| Ứng dụng | Thư mục | Cổng mặc định |
| --- | --- | --- |
| Giao diện giáo viên | `apps/web-teacher` | 5173 |
| Giao diện học sinh | `apps/web-student` | 5174 |
| API Spring Boot | `apps/api` | 8080 |
| MySQL local | Compose service `mysql` | 3306 |

## Chạy toàn bộ WiseFi bằng Docker

Trên Windows, cài Git và mở Docker Desktop ở chế độ Linux containers. Kiểm tra bằng `docker version` và `docker compose version`. Lần chạy đầu cần Internet để tải image gốc và thư viện. Docker cài Java và Node.js trong quá trình build.

Sau khi có quyền truy cập repo, chạy trong PowerShell.

```powershell
git clone https://github.com/hovansang113/WiseFi.git
Set-Location WiseFi
if (-not (Test-Path -LiteralPath .env)) {
    Copy-Item -LiteralPath .env.example -Destination .env
}
$env:WISEFI_JWT_SECRET = node -p "require('node:crypto').randomBytes(32).toString('base64')"
$env:WISEFI_CLASSROOM_INVITE_ENCRYPTION_KEY = node -p "require('node:crypto').randomBytes(32).toString('base64')"
docker compose up -d --build --wait
docker compose ps
```

Nếu đã clone repo, chạy từ bước tạo `.env` trong thư mục gốc. Giữ file `.env` trên máy cá nhân.
Bạn có thể lưu khóa dev vào `WISEFI_JWT_SECRET` trong `.env` để dùng lại sau lần khởi động tiếp theo. Tạo khóa mới sẽ làm các token đã phát hành hết hiệu lực.

Đặt `OPENROUTER_API_KEY` trong `.env` để tạo đề bằng AI và `GROQ_API_KEY` để GroqCloud nhận xét bài nộp. Backend ghi điểm theo đáp án ngay khi nộp bài và xử lý nhận xét sau đó. Nếu sửa `.env` khi Compose đang chạy, dùng `docker compose up -d --build api` để áp dụng cấu hình cho API.

| Dịch vụ | Địa chỉ khi chạy Compose |
| --- | --- |
| Giao diện giáo viên | http://localhost:5173 |
| Giao diện học sinh | http://localhost:5174 |
| API và kết nối database | http://localhost:5050/actuator/health |
| MySQL | 127.0.0.1:3306 |

Sau khi Spring Boot khởi động, endpoint API trả về trạng thái `UP` nếu kết nối MySQL thành công. MySQL tạo database local với tên trong file `.env`. Khi API khởi động, Flyway chạy migration để tạo 11 bảng nghiệp vụ và bảng lịch sử flyway_schema_history. Database ban đầu chưa có dữ liệu mẫu.

- Nếu Docker báo lỗi kết nối, mở Docker Desktop và đợi Docker Engine khởi động.
- Nếu cổng 5173, 5174 hoặc 5050 đang được dùng, dừng ứng dụng đang giữ cổng tương ứng. Nếu cổng 3306 bị chiếm, đặt `MYSQL_PORT=3307` trong `.env` để đổi cổng MySQL trên máy.
- Nếu API hoặc MySQL khởi động lỗi, xem log bằng `docker compose logs --tail=100 api mysql`.
- Khi làm xong, chạy `docker compose down` để dừng môi trường. Dữ liệu MySQL vẫn nằm trong volume.

## Chạy local trên Windows

Từ thư mục gốc, cài phụ thuộc React và khởi động MySQL. Compose dùng cấu hình local mặc định hoặc đọc file `.env` nếu bạn tạo từ `.env.example`.

Spring Boot đọc cùng file `.env` khi chạy từ thư mục gốc hoặc `apps/api`. Đặt khóa Base64 ngẫu nhiên vào `WISEFI_JWT_SECRET` trong file này nếu chạy backend bằng IDE. Bạn có thể tạo khóa bằng `node -p "require('node:crypto').randomBytes(32).toString('base64')"`.

```powershell
npm.cmd install --global pnpm@10.33.3
pnpm.cmd install --frozen-lockfile
docker compose up -d --wait mysql
```

Mở ba terminal ở thư mục gốc để chạy riêng từng ứng dụng.

```powershell
pnpm.cmd dev:teacher
pnpm.cmd dev:student
# Trong terminal dành cho backend
Set-Location apps/api
.\gradlew.bat bootRun
```

Mở `http://localhost:5173` và `http://localhost:5174` cho React. Kiểm tra API tại `http://localhost:8080/actuator/health/liveness`. Endpoint `/actuator/health` kiểm tra thêm kết nối MySQL. Khi đổi cổng MySQL trong `.env`, cả Compose và backend local sẽ đọc giá trị mới.

## Đăng nhập và đăng xuất

Hai cổng gửi `email`, `password` và `portal` (`student` hoặc `teacher`) trong JSON đến `POST /api/auth/login`. Backend trả `403` nếu tài khoản hợp lệ thuộc cổng khác. Phản hồi `200` chứa `accessToken`, `tokenType` là `Bearer` và `expiresIn` tính bằng giây. Thời hạn mặc định là 24 giờ (`86400` giây), cấu hình bằng `wisefi.jwt.access-token-ttl` trong `apps/api/src/main/resources/application.properties`. Gửi access token qua header `Authorization: Bearer <accessToken>` khi gọi API được bảo vệ. Khi tải lại trang, frontend dùng `GET /api/auth/session/{portal}` để xác nhận phiên và quyền truy cập cổng.

Gửi `POST /api/auth/logout` với cùng header để thu hồi phiên hiện tại. Phản hồi thành công là `204`. API trả `401` nếu bạn tiếp tục dùng token từ phiên đã thu hồi.

Cổng học sinh có `/login` và `/register`. Cổng giáo viên có `/login` cho tài khoản giáo viên được cấp. Hai app dùng chung form, trạng thái phiên và API client trong `packages/auth`. Phiên đăng nhập được giữ trong tab khi tải lại trang.

Vite chuyển tiếp `/api` đến `http://127.0.0.1:8080` theo mặc định. Nếu frontend chạy bằng Vite và backend chạy bằng Compose, đặt `$env:WISEFI_DEV_API_ORIGIN = 'http://127.0.0.1:5050'` trước lệnh `pnpm.cmd dev:teacher` hoặc `pnpm.cmd dev:student`.

## Component giao diện dùng chung

Hai frontend dùng shadcn/ui và theme Tailwind trong `packages/ui`. Để thêm một component dùng chung, chạy từ thư mục gốc WiseFi.

```powershell
pnpm.cmd ui:add dialog
```

Import component trong app giáo viên hoặc học sinh, ví dụ `import { Button } from '@wisefi/ui/components/button'`.

## Kiểm tra build

```powershell
pnpm.cmd build
Set-Location apps/api
.\gradlew.bat test bootJar
```

## Schema MySQL

Các migration Flyway nằm trong [apps/api/src/main/resources/db/migration](apps/api/src/main/resources/db/migration). Database mới được tạo tự động khi API khởi động cùng MySQL. Dùng migration có phiên bản mới khi thay đổi schema. Khi dùng một database đã tạo bảng thủ công, hãy chuẩn bị migration riêng để giữ dữ liệu hiện có hoặc dùng một database sạch.

MySQL trong Compose đã có cấu hình cho phép tài khoản migration tạo trigger. Khi dùng MySQL riêng có bật binary log, quản trị viên cần cấu hình log_bin_trust_function_creators=ON và cấp quyền tạo trigger, routine và bảng cho tài khoản migration trong schema WiseFi.

Keep WISEFI_CLASSROOM_INVITE_ENCRYPTION_KEY stable in .env. It is a server secret and must not be stored in the database. Losing or rotating the key without re-encrypting records makes stored class codes and QR codes unavailable.

Set WISEFI_CLASSROOM_INVITE_ENCRYPTION_KEY as a GitHub staging secret alongside MYSQL_PASSWORD and WISEFI_JWT_SECRET.

## CI/CD trên GitHub Actions

- Pull request vào `main` chạy Gradle, kiểm tra kết nối MySQL và build hai frontend.
- Push hoặc merge vào `main` chạy lại CI, sau đó publish ba image lên GHCR. Workflow ghi digest của từng image để deploy đúng bản đã xuất.
- Để deploy staging, máy đích dùng Linux x64 chạy Docker Compose và được đăng ký làm self-hosted runner với nhãn `wisefi-staging`. Tạo GitHub Environment `staging`, đặt hai secret `MYSQL_PASSWORD` và `WISEFI_JWT_SECRET`, rồi chạy thủ công **WiseFi CD** trên `main` với tùy chọn **deploy_staging**.
- Staging dùng Compose project `wisefi-staging` và file `compose.staging.yaml` để kéo image theo digest. Cổng 5173, 5174, 5050 và cổng MySQL trong Compose cần trống trên máy staging.

## Nối GitHub Pages với backend trên Oracle Cloud

Trên VM Linux có Docker Compose, checkout `main`, tạo `.env` từ `.env.example` và đặt `MYSQL_PASSWORD`, `WISEFI_JWT_SECRET`, `WISEFI_CLASSROOM_INVITE_ENCRYPTION_KEY`. Hai khóa là hai giá trị riêng, mỗi khóa tạo bằng `openssl rand -base64 32`. Giữ khóa mã mời cùng bản sao lưu database. Đặt `OPENROUTER_API_KEY` nếu cần tạo đề bằng AI.

```dotenv
WISEFI_WEB_ORIGIN=https://hovansang113.github.io
WISEFI_STUDENT_URL='https://hovansang113.github.io/WiseFi/student/#'
```

```bash
docker compose up -d --build api
curl --fail http://127.0.0.1:5050/actuator/health
```

Compose khởi động MySQL cùng API. Flyway tạo schema khi dùng volume `mysql-data` mới. Build trực tiếp trên VM Ampere tạo image ARM64 từ source. Public API qua HTTPS bằng reverse proxy hoặc tunnel trỏ tới `127.0.0.1:5050`. Giữ MySQL trong mạng Compose.

Trong repo GitHub, vào **Settings → Secrets and variables → Actions → Variables**, đặt biến `WISEFI_PUBLIC_API_ORIGIN` bằng origin HTTPS của API, ví dụ `https://api.example.com`. Sau đó chạy lại workflow **Deploy WiseFi frontends** trên `main`. Khi chưa có biến này, hai trang giữ chế độ xem giao diện.
