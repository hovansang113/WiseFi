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
docker compose up -d --build --wait
docker compose ps
```

Nếu đã clone repo, chạy từ bước tạo `.env` trong thư mục gốc. Giữ file `.env` trên máy cá nhân.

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

Mở `http://localhost:5173` và `http://localhost:5174` cho React. Kiểm tra API tại `http://localhost:8080/actuator/health/liveness`. Endpoint `/actuator/health` kiểm tra thêm kết nối MySQL. Nếu thay đổi thông số MySQL, hãy cấp cùng giá trị `MYSQL_DATABASE`, `MYSQL_USER`, `MYSQL_PASSWORD` và `MYSQL_PORT` cho tiến trình Spring Boot.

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

## CI/CD trên GitHub Actions

- Pull request vào `main` chạy Gradle, kiểm tra kết nối MySQL và build hai frontend.
- Push hoặc merge vào `main` chạy lại CI, sau đó publish ba image lên GHCR. Workflow ghi digest của từng image để deploy đúng bản đã xuất.
- Để deploy staging, máy đích dùng Linux x64 chạy Docker Compose và được đăng ký làm self-hosted runner với nhãn `wisefi-staging`. Tạo GitHub Environment `staging`, đặt secret `MYSQL_PASSWORD`, rồi chạy thủ công **WiseFi CD** trên `main` với tùy chọn **deploy_staging**.
- Staging dùng Compose project `wisefi-staging` và file `compose.staging.yaml` để kéo image theo digest. Cổng 5173, 5174, 5050 và cổng MySQL trong Compose cần trống trên máy staging.
