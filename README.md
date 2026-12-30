# Pet Service Booking
### Nền tảng đặt lịch và vận hành dịch vụ thú cưng cho spa/grooming

Một MVP hoàn chỉnh giúp khách hàng tự đặt lịch chăm sóc thú cưng, giúp cửa hàng kiểm soát lịch trống và phân công nhân viên, đồng thời giữ khách hàng luôn nắm được trạng thái lịch hẹn. Hệ thống được xây dựng theo hướng có thể đánh giá nhanh về nghiệp vụ, vận hành thử và chuyển sang triển khai production với cấu hình phù hợp.

> **Trạng thái:** MVP hoàn chỉnh — Spring Boot 3 + PostgreSQL + React/TypeScript, có Flyway migrations, JWT RBAC, xác thực email, kiểm tra lịch trống theo khoảng thời gian, thông báo trong ứng dụng, lịch sử xử lý lịch hẹn, kiểm thử tích hợp Testcontainers và cấu hình Docker Compose.
>
> **Dành cho:** chủ spa/grooming, quản lý vận hành và đội kỹ thuật đánh giá giải pháp.

## 1. Tóm tắt điều hành

| Bài toán vận hành | Giải pháp trong MVP | Giá trị cho doanh nghiệp |
| --- | --- | --- |
| Khách đặt lịch qua nhiều kênh, dễ sai thông tin | Khách tự tạo hồ sơ thú cưng và gửi yêu cầu đặt lịch trên một luồng thống nhất | Giảm thao tác thủ công, dữ liệu tập trung và nhất quán |
| Hai lịch hẹn có thể trùng thú cưng, dịch vụ hoặc nhân viên | Kiểm tra lịch trống theo khoảng thời gian kết hợp ràng buộc chống trùng ở PostgreSQL | Bảo vệ lịch vận hành ngay cả khi nhiều yêu cầu đến cùng lúc |
| Quản lý khó biết việc nào đang chờ, đã phân công hay hoàn thành | Bảng điều phối có thống kê, bộ lọc, sắp xếp, phân trang và phân công nhân viên | Nhìn thấy tồn việc và trạng thái vận hành rõ ràng |
| Khách phải hỏi lại trạng thái lịch hẹn | Thông báo trong ứng dụng, đếm chưa đọc, cập nhật trực tiếp qua SSE và lịch sử xử lý | Giảm phụ thuộc vào trao đổi thủ công, tăng độ minh bạch |
| Dữ liệu quan trọng có nguy cơ bị xóa mất | Xóa mềm người dùng, thú cưng, lịch hẹn; hỗ trợ khôi phục tài khoản đã xóa | An toàn dữ liệu và thuận tiện khi cần khôi phục |

## 2. Hành trình MVP đã đáp ứng

| # | Bước trong hành trình | Năng lực đã triển khai |
| --- | --- | --- |
| 1 | Khách hàng đăng ký, xác thực email và đăng nhập | Đăng ký công khai tạo tài khoản CUSTOMER; xác thực email; đăng nhập JWT; refresh/logout; quên và đặt lại mật khẩu |
| 2 | Thêm và quản lý hồ sơ thú cưng | Thêm, xem, sửa, xóa mềm thú cưng; tùy chọn tải ảnh; mỗi khách chỉ thao tác trên hồ sơ của mình |
| 3 | Xem danh sách dịch vụ và thời lượng | Danh mục dịch vụ có giá và thời lượng; thời lượng được dùng để tính khung giờ và thời điểm kết thúc |
| 4 | Chọn thời gian và gửi yêu cầu đặt lịch | Giao diện đặt lịch chọn thú cưng, dịch vụ, ngày, khung giờ trống, địa chỉ và ghi chú; lịch mới ở trạng thái PENDING |
| 5 | Hệ thống kiểm tra lịch trống, ngăn đặt trùng | API availability trả các mốc bắt đầu mỗi 30 phút; kiểm tra giờ làm việc, thú cưng, dịch vụ và nhân viên; ràng buộc GiST ngăn trùng khi ghi đồng thời |
| 6 | Admin tiếp nhận và phân công nhân viên | Admin xem toàn bộ lịch hẹn, thống kê, lọc/sắp xếp, phân công nhân viên còn trống; lịch chuyển sang ASSIGNED |
| 7 | Nhân viên xem lịch được giao và hoàn thành dịch vụ | Nhân viên chỉ thấy việc được phân công; có thể đánh dấu COMPLETED hoặc CANCELLED theo quyền |
| 8 | Khách hàng nhận thông báo và theo dõi trạng thái | Thông báo lưu trong cơ sở dữ liệu, trạng thái chưa đọc, cập nhật trực tiếp qua SSE, dự phòng bằng polling; xem chi tiết và lịch sử xử lý |
| 9 | Admin quản lý hoạt động và lịch sử đặt lịch | Quản lý toàn bộ lịch hẹn, lịch sử thay đổi trạng thái, tài khoản khách hàng/nhân viên, tài khoản đã xóa và khôi phục |

## 3. Ảnh demo

Các ảnh dưới đây được chụp trực tiếp từ ứng dụng demo với dữ liệu mẫu.

| Đăng nhập | Khách hàng — lịch hẹn của tôi |
| --- | --- |
| ![Đăng nhập](docs/screenshots/login.png) | ![Lịch hẹn của tôi](docs/screenshots/bookings.png) |

| Đặt lịch mới với khung giờ trống | Quản lý hồ sơ thú cưng |
| --- | --- |
| ![Đặt lịch mới](docs/screenshots/create-booking.png) | ![Thú cưng của tôi](docs/screenshots/pets.png) |

| Admin — điều phối và phân công | Nhân viên — việc được phân công |
| --- | --- |
| ![Admin lịch hẹn](docs/screenshots/admin-bookings.png) | ![Nhân viên lịch hẹn](docs/screenshots/staff-bookings.png) |

| Chi tiết lịch hẹn và lịch sử xử lý | Thông báo trong ứng dụng |
| --- | --- |
| ![Chi tiết lịch hẹn](docs/screenshots/booking-history.png) | ![Thông báo](docs/screenshots/notifications.png) |

## 4. Giá trị theo vai trò

| Vai trò | Có thể làm gì trong hệ thống |
| --- | --- |
| **Khách hàng** | Đăng ký, xác thực email, đăng nhập; quản lý thú cưng; xem dịch vụ, giá và thời lượng; xem khung giờ trống; tạo lịch hẹn; hủy lịch đang hoạt động; theo dõi thông báo, chi tiết và lịch sử lịch hẹn |
| **Nhân viên** | Xem danh sách việc được phân công; hoàn thành hoặc hủy lịch được giao; nhận thông báo khi có phân công hoặc thay đổi liên quan |
| **Quản trị viên** | Xem toàn bộ lịch hẹn và thống kê; phân công nhân viên; cập nhật trạng thái; quản lý khách hàng và nhân viên; xem tài khoản đã xóa và khôi phục; theo dõi lịch sử xử lý |

Phân quyền được kiểm tra ở phía máy chủ. Route guard ở frontend chỉ đóng vai trò cải thiện trải nghiệm, không thay thế kiểm soát quyền của API.

## 5. Điểm nổi bật về vận hành và độ tin cậy

### Kiểm tra lịch trống và chống đặt trùng

- Giờ làm việc mặc định là 08:00–17:00 theo múi giờ `BOOKING_ZONE` (mặc định `Asia/Ho_Chi_Minh`); dịch vụ phải kết thúc trước 17:00.
- Các mốc bắt đầu được gợi ý mỗi 30 phút. Một khung giờ bị coi là không trống nếu đã qua, trùng lịch đang hoạt động của cùng thú cưng, cùng dịch vụ hoặc cùng nhân viên được phân công.
- Lịch `CANCELLED` và lịch đã xóa mềm không chặn khung giờ; các lịch `PENDING`, `ASSIGNED`, `COMPLETED` có chặn.
- Khoảng thời gian được xét theo dạng nửa mở: lịch kết thúc lúc 10:00 không xung đột với lịch bắt đầu lúc 10:00.
- Lớp ứng dụng trả lỗi rõ ràng như `DUPLICATE_PET_SLOT`, `DUPLICATE_SERVICE_SLOT`, `DUPLICATE_STAFF_SLOT`; PostgreSQL dùng ràng buộc loại trừ GiST trên `tstzrange(scheduled_at, scheduled_end_at, '[)')` để đóng khoảng cạnh tranh khi nhiều yêu cầu đồng thời.
- Thời lượng được chụp lại vào từng lịch hẹn (`duration_minutes`, `scheduled_end_at`), nên khi danh mục dịch vụ thay đổi, lịch cũ không bị thay đổi thời gian.
- Migration `V10` dừng với lỗi rõ ràng nếu dữ liệu cũ có các lịch đang hoạt động bị chồng lấn, thay vì âm thầm sửa dữ liệu khách hàng.

### Thông báo và theo dõi trạng thái

- Thông báo được lưu theo từng người nhận trong PostgreSQL, tồn tại qua lần tải lại trang và khi người dùng không trực tuyến.
- Khách hàng nhận thông báo khi gửi yêu cầu, được phân công, hoàn thành hoặc hủy lịch. Nhân viên nhận thông báo phân công và các thay đổi hủy liên quan. Admin nhận thông báo có lịch mới và hủy lịch không do admin thực hiện.
- Chuông thông báo hiển thị số chưa đọc, hỗ trợ đánh dấu một hoặc tất cả là đã đọc, và liên kết trực tiếp đến lịch hẹn.
- Khi ứng dụng đang mở, thay đổi lịch hẹn được đẩy qua Server-Sent Events (SSE); danh sách, chi tiết, lịch sử và chuông thông báo tự cập nhật, có polling dự phòng.
- Email trong MVP chỉ dùng cho xác thực tài khoản và đặt lại mật khẩu, không dùng cho thông báo thay đổi lịch hẹn.

### Bảo mật tài khoản

- Access token JWT ngắn hạn (mặc định 15 phút), gắn với phiên refresh token phía máy chủ.
- Refresh token được lưu dưới dạng băm SHA-256, xoay vòng mỗi lần làm mới và bị thu hồi khi đăng xuất hoặc đặt lại mật khẩu.
- Phát hiện dùng lại refresh token đã thu hồi sẽ thu hồi toàn bộ phiên đang hoạt động của người dùng đó. API `logout-all` thu hồi mọi phiên của người dùng đang đăng nhập.
- Đăng nhập bị giới hạn tần suất trong bộ nhớ (mặc định 5 lần thất bại mỗi IP + email trong 15 phút, kèm giới hạn theo IP). Phù hợp cho MVP một phiên bản; khi mở rộng ngang nên dùng Redis hoặc rate limiter ở gateway.
- Ở production, tài khoản mới phải xác thực email trước khi đăng nhập. Phản hồi quên mật khẩu và gửi lại xác thực được thiết kế trung tính để hạn chế dò tìm tài khoản.
- Liên kết đặt lại mật khẩu hết hạn sau 30 phút theo mặc định và vô hiệu hóa các phiên hiện có.

### Lịch sử và quản trị dữ liệu

- Mọi thao tác tạo, phân công, hoàn thành và hủy lịch được ghi vào `booking_events` và hiển thị thành lịch sử xử lý trên trang chi tiết.
- Danh sách lịch hẹn, thú cưng, người dùng và người dùng đã xóa được phân trang phía máy chủ; lịch hẹn hỗ trợ lọc theo trạng thái và sắp xếp mới nhất hoặc theo trạng thái.
- Xóa mềm được áp dụng cho người dùng, lịch hẹn và thú cưng có lịch sử đặt lịch. Dữ liệu đã xóa không xuất hiện trong danh sách thông thường; truy cập theo ID trả về 404.
- Nhân viên đang có lịch `PENDING` hoặc `ASSIGNED` không thể bị xóa. Khôi phục người dùng đã xóa cho phép đăng nhập lại bằng mật khẩu cũ.
- Giao diện hỗ trợ tiếng Việt/tiếng Anh và chuyển sáng/tối.

## 6. Kiến trúc và công nghệ

| Lớp | Công nghệ |
| --- | --- |
| Frontend | React, TypeScript, Vite, React Router, Axios, TanStack Query, React Hook Form, Zod, TailwindCSS |
| Backend | Java 21, Spring Boot 3, Spring Web, Spring Data JPA, Spring Security, Validation, Lombok, Flyway |
| Cơ sở dữ liệu | PostgreSQL 16 |
| Kiểm thử | JUnit, Mockito, Spring Boot Test, Testcontainers PostgreSQL |
| Triển khai | Docker Compose, Nginx phục vụ frontend và proxy `/api`, `/uploads` |

```text
Khách hàng / Nhân viên / Admin
              │ HTTPS
              ▼
   React SPA (Nginx :8081)
              │ /api, /uploads
              ▼
   Spring Boot API (:8080) ─── PostgreSQL 16
              │
              └── SMTP (xác thực email / đặt lại mật khẩu)
```

Cấu trúc thư mục chính:

```text
pet-service-booking/
  backend/
    src/main/java/com/example/petservice/
      auth/          # đăng ký, xác thực, JWT, refresh token, reset mật khẩu
      user/          # tài khoản, phân quyền, quản trị người dùng
      pet/           # hồ sơ thú cưng và ảnh
      servicecatalog/# danh mục dịch vụ, giá, thời lượng
      availability/  # tính khung giờ trống
      booking/       # lịch hẹn, phân công, trạng thái, lịch sử, SSE
      notification/  # thông báo trong ứng dụng
      common/        # phân trang, xử lý lỗi, tiện ích
    src/main/resources/db/migration/  # schema Flyway
    src/main/resources/db/dev/        # dữ liệu mẫu cho profile demo
  frontend/
    src/app, routes, features, shared, i18n, context
  docs/
    screenshots/     # ảnh demo
    diagrams/        # sơ đồ PlantUML
  docker-compose.yml
  postman_collection.json
```

## 7. Dùng thử nhanh

### Yêu cầu

- Docker và Docker Compose
- Cổng `8081` còn trống trên máy chạy demo

### Chạy toàn bộ hệ thống bằng Docker Compose

```bash
cp .env.example .env
docker compose up --build
```

Mở ứng dụng tại **http://localhost:8081**.

- Docker Compose mặc định dùng profile `demo`, có dữ liệu mẫu để xem nhanh toàn bộ hành trình.
- Frontend được Nginx phục vụ tại cổng 8081; `/api` và `/uploads` được proxy sang Spring Boot.
- PostgreSQL chạy trong mạng nội bộ của Docker Compose, không mở công khai ra máy chủ.
- Profile `prod` không chạy migration dữ liệu mẫu.

### Tài khoản demo

Chỉ có trong profile `demo`. Mật khẩu chung: `Password123!`.

| Vai trò | Email |
| --- | --- |
| CUSTOMER | `customer@example.com` |
| STAFF | `staff@example.com` |
| ADMIN | `admin@example.com` |

Đăng ký công khai luôn tạo tài khoản `CUSTOMER`. Tài khoản nhân viên và admin được tạo bởi admin hoặc luồng bootstrap khi triển khai production.

### Chạy backend và frontend trực tiếp khi phát triển

Cần một PostgreSQL tại `localhost:5433` (cấu hình mặc định của backend):

```bash
docker run --name pet-postgres-dev -d \
  -e POSTGRES_DB=pet_service \
  -e POSTGRES_USER=pet_service \
  -e POSTGRES_PASSWORD=pet_service \
  -p 5433:5432 postgres:16-alpine
```

Chạy backend:

```bash
cd backend
SPRING_PROFILES_ACTIVE=demo mvn spring-boot:run
```

Chạy frontend trong terminal khác:

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

Backend chạy tại `http://localhost:8080`; frontend chạy tại `http://localhost:5173`.

### Cấu hình production

Đặt các giá trị sau trong `.env` trước khi chạy với `SPRING_PROFILES_ACTIVE=prod`:

```env
SPRING_PROFILES_ACTIVE=prod
BOOTSTRAP_ADMIN_EMAIL=owner@your-domain.com
BOOTSTRAP_ADMIN_PASSWORD=<mật-khẩu-mạnh-tối-thiểu-12-ký-tự>
JWT_SECRET=<chuỗi-bí-mật-ngẫu-nhiên-dài>
PUBLIC_BASE_URL=https://your-domain.com
CORS_ALLOWED_ORIGINS=https://your-domain.com
MAIL_HOST=smtp.your-provider.com
MAIL_PORT=587
MAIL_USERNAME=<smtp-username>
MAIL_PASSWORD=<smtp-password>
MAIL_FROM=no-reply@your-domain.com
REQUIRE_EMAIL_VERIFICATION=true
BOOKING_ZONE=Asia/Ho_Chi_Minh
```

- Ở lần khởi động production đầu tiên, backend tạo một tài khoản `ADMIN` từ `BOOTSTRAP_ADMIN_EMAIL` và `BOOTSTRAP_ADMIN_PASSWORD`. Hệ thống không tạo khách hàng, nhân viên, dịch vụ hay lịch hẹn mẫu.
- Profile `prod` yêu cầu cấu hình SMTP (`MAIL_HOST`) để gửi liên kết xác thực email và đặt lại mật khẩu.
- Profile `demo` tắt yêu cầu xác thực email bắt buộc để tài khoản mẫu và đăng ký cục bộ hoạt động không cần SMTP; nếu `MAIL_HOST` trống, liên kết xác thực/đặt lại chỉ được ghi ra log backend và chỉ phù hợp cho phát triển cục bộ.
- Cần HTTPS, sao lưu volume PostgreSQL, sao lưu thư mục ảnh thú cưng và quản lý bí mật bằng secret manager của hạ tầng khi vận hành thật. MVP hiện dùng biến môi trường, chưa tích hợp secret manager.

## 8. Kiểm thử và chất lượng

```bash
cd backend && mvn test
cd frontend && npm run build
cd frontend && npm run lint
docker compose config --quiet
```

- Backend: **92 kiểm thử đạt** (74 unit test + 18 integration test dùng PostgreSQL Testcontainers), bao phủ xác thực, vòng đời lịch hẹn, lịch trống, xung đột/đồng thời, thông báo và lịch sử.
- Frontend: build TypeScript + Vite và lint đạt.
- Schema: Flyway migration từ `V1` đến `V11`, được kiểm chứng bởi Hibernate `ddl-auto: validate`.
- Chống đặt trùng: partial unique index chặn cùng thời điểm bắt đầu; ràng buộc loại trừ GiST chặn chồng lấn theo thú cưng, dịch vụ và nhân viên; kiểm thử đồng thời tạo các yêu cầu chồng lấn song song.
- CI: workflow tại `.github/workflows/ci.yml` chạy kiểm thử backend và build frontend khi push/pull request.
- Kiểm thử tích hợp yêu cầu Docker đang chạy.

## 9. Phạm vi MVP và lộ trình mở rộng

### Đã có trong MVP

- Đăng ký, xác thực email, đăng nhập, refresh/logout, quên và đặt lại mật khẩu
- Phân quyền CUSTOMER, STAFF, ADMIN ở phía máy chủ
- Quản lý thú cưng và ảnh thú cưng tùy chọn
- Danh mục dịch vụ, giá và thời lượng
- Kiểm tra lịch trống theo khoảng thời gian và chống đặt trùng
- Tạo lịch hẹn, phân công nhân viên, cập nhật trạng thái, hủy lịch
- Thông báo trong ứng dụng, SSE và polling dự phòng
- Lịch sử xử lý lịch hẹn
- Phân trang, lọc, sắp xếp và thống kê lịch hẹn
- Quản lý người dùng, xóa mềm và khôi phục
- Flyway migrations, Postman collection, sơ đồ PlantUML, Docker Compose

### Chưa có trong MVP

- Thanh toán, đặt cọc hoặc hoàn tiền
- Chat, bản đồ/chỉ đường, đánh giá, xếp hạng, thành viên thân thiết
- Thông báo thay đổi lịch hẹn qua email/SMS/push (chỉ có thông báo trong ứng dụng)
- Tự động phân công nhân viên hoặc tối ưu lịch
- Ca làm việc, lịch nghỉ phép, năng lực theo khung giờ
- Hỗ trợ nhiều chi nhánh
- WebSocket (hệ thống dùng SSE), Redis, Kafka, Kubernetes hoặc microservices
- Quản lý bí mật production ngoài biến môi trường

### Ưu tiên mở rộng đề xuất

1. Bổ sung đặt cọc/thanh toán và chính sách hoàn tiền theo từng dịch vụ.
2. Gửi nhắc lịch qua email/SMS trước giờ hẹn.
3. Quản lý ca làm việc, ngày nghỉ và nhiều chi nhánh nếu mô hình kinh doanh mở rộng.

## 10. Phụ lục kỹ thuật

<details>
<summary><strong>Danh sách API chính</strong></summary>

**Xác thực**

- `POST /api/auth/register`
- `POST /api/auth/login`
- `POST /api/auth/refresh`
- `POST /api/auth/logout`
- `POST /api/auth/logout-all`
- `POST /api/auth/forgot-password`
- `POST /api/auth/reset-password`
- `POST /api/auth/verify-email`
- `POST /api/auth/resend-verification`
- `GET /api/auth/me`

**Thú cưng**

- `POST /api/pets`
- `GET /api/pets?page=0&size=10` — trả về `PageResponse`
- `GET /api/pets/options` — danh sách đầy đủ cho ô chọn
- `PUT /api/pets/{id}`
- `DELETE /api/pets/{id}`
- `POST /api/pets/{id}/photo`

**Dịch vụ**

- `GET /api/services`

**Lịch hẹn và lịch trống**

- `GET /api/availability?date=YYYY-MM-DD&serviceId={id}&petId={id}` — các mốc bắt đầu mỗi 30 phút trong 08:00–17:00 theo `BOOKING_ZONE`; mỗi mốc trả `available` và lý do tùy chọn: `PAST`, `PET_BUSY`, `SERVICE_BUSY`, `STAFF_BUSY`
- `POST /api/bookings`
- `GET /api/bookings?status=&sort=newest|status&page=0&size=10` — trả về `PageResponse`
- `GET /api/bookings/stats`
- `GET /api/bookings/{id}`
- `GET /api/bookings/{id}/history` — lịch sử thao tác với người có quyền xem lịch
- `DELETE /api/bookings/{id}`

**Vận hành cửa hàng**

- `PATCH /api/bookings/{id}/assign`
- `PATCH /api/bookings/{id}/status`
- `GET /api/staff`

**Quản trị người dùng**

- `GET /api/admin/users?role=CUSTOMER&page=0&size=10` — trả về `PageResponse`
- `GET /api/admin/users?role=STAFF&page=0&size=10` — trả về `PageResponse`
- `POST /api/admin/users`
- `PUT /api/admin/users/{id}`
- `DELETE /api/admin/users/{id}`
- `GET /api/admin/users/deleted?page=0&size=10` — trả về `PageResponse`
- `PATCH /api/admin/users/{id}/restore`

**Thông báo và cập nhật trực tiếp**

- `GET /api/notifications` — 50 thông báo gần nhất và `unreadCount`
- `PATCH /api/notifications/{id}/read`
- `POST /api/notifications/read-all`
- `GET /api/bookings/stream` — SSE có xác thực, dựa trên PostgreSQL `LISTEN/NOTIFY`; client tải lại lịch hẹn và thông báo khi dòng lịch hẹn thay đổi

</details>

<details>
<summary><strong>Quy tắc phân quyền và vòng đời lịch hẹn</strong></summary>

**Phân quyền**

- `CUSTOMER` quản lý thú cưng của mình, tạo lịch cho thú cưng của mình, xem lịch của mình và hủy lịch đang hoạt động của mình.
- `STAFF` xem các lịch được phân công cho mình và đánh dấu `COMPLETED` hoặc `CANCELLED`.
- `ADMIN` xem toàn bộ lịch, phân công nhân viên, cập nhật trạng thái, quản lý tài khoản khách hàng/nhân viên, xem tài khoản đã xóa và khôi phục.
- Không thể tạo tài khoản `ADMIN` qua đăng ký công khai và không thể xóa tài khoản admin qua CRUD người dùng thông thường.

**Vòng đời**

1. Khách hàng tạo lịch `PENDING` cho một khung giờ còn trống.
2. Lịch hẹn, khách hàng và các admin đang hoạt động nhận thông báo trong ứng dụng.
3. Admin xem yêu cầu và phân công một nhân viên còn trống; lịch chuyển sang `ASSIGNED`; khách hàng và nhân viên nhận thông báo.
4. Nhân viên được phân công (hoặc admin) hoàn thành/hủy lịch; khách hàng nhận thông báo về trạng thái mới.
5. Khách hàng có thể tự hủy lịch đang hoạt động; nhân viên được phân công nhận thông báo.
6. Mỗi thao tác tạo, phân công, hoàn thành và hủy được ghi vào `booking_events` và hiển thị trong lịch sử xử lý.

Phân công vẫn là thao tác thủ công. Lịch trống được tính cho một ngày, dịch vụ, thú cưng và nhân viên cụ thể; chưa có tự động phân công hay tối ưu hóa.

</details>

<details>
<summary><strong>Xóa mềm, Postman và sơ đồ</strong></summary>

**Quy tắc xóa**

- `deleted_at IS NULL` nghĩa là đang hoạt động; `deleted_at IS NOT NULL` nghĩa là đã xóa mềm.
- API danh sách/truy vấn thông thường loại trừ dữ liệu đã xóa mềm; truy cập theo ID trả về 404.
- Người dùng bị xóa mềm không thể đăng nhập; sau khi khôi phục có thể đăng nhập lại bằng mật khẩu cũ.
- Nhân viên đang có lịch `PENDING` hoặc `ASSIGNED` không thể bị xóa.
- Lịch hẹn luôn được xóa mềm. Thú cưng có lịch sử đặt lịch được xóa mềm; thú cưng chưa có lịch sử được xóa cứng.
- Tệp ảnh thú cưng bị xóa vật lý khi xóa thú cưng hoặc thay ảnh; dọn tệp theo cơ chế best-effort và không rollback thay đổi cơ sở dữ liệu.

**Postman**

Import `postman_collection.json` để kiểm thử API. Chạy một trong các request `Auth > Login - Admin`, `Login - Customer` hoặc `Login - Staff` để đặt bearer token cho collection, sau đó dùng các thư mục `Pets`, `Bookings`, `Staff`, `Admin Users`. Với tải ảnh thú cưng, chọn tệp ảnh cục bộ trong trường form-data `file`.

**Sơ đồ**

- ERD lịch hẹn: `docs/diagrams/booking-erd.puml`
- Luồng đặt lịch khách hàng: `docs/diagrams/booking-service/`
- Hướng dẫn sử dụng sơ đồ: `docs/diagrams/README.md`

</details>

<details>
<summary><strong>Biến môi trường quan trọng</strong></summary>

Sao chép `.env.example` thành `.env` khi dùng Docker Compose. Không commit tệp `.env`.

| Nhóm | Biến chính |
| --- | --- |
| Cơ sở dữ liệu | `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` |
| Ứng dụng | `SPRING_PROFILES_ACTIVE`, `CORS_ALLOWED_ORIGINS`, `FRONTEND_PORT`, `PUBLIC_BASE_URL`, `BOOKING_ZONE`, `PET_PHOTOS_DIR` |
| Xác thực | `JWT_SECRET`, `JWT_EXPIRATION_MINUTES`, `REFRESH_TOKEN_DAYS`, `REQUIRE_EMAIL_VERIFICATION`, `EMAIL_VERIFICATION_TTL_HOURS`, `PASSWORD_RESET_TTL_MINUTES`, `LOGIN_RATE_LIMIT_MAX_ATTEMPTS`, `LOGIN_RATE_LIMIT_WINDOW_MINUTES` |
| SMTP | `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS` |
| Bootstrap admin | `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD` |
| Frontend | `VITE_API_URL` — mặc định `http://localhost:8080/api` khi chạy trực tiếp; Docker Compose dùng `/api` |

</details>
