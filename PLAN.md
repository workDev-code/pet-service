# Plan Docker Deploy Cho Pet Service Booking

## Summary
- Mục tiêu: deploy production trên VPS bằng Docker Compose.
- Kiến trúc chọn: `frontend + nginx` cùng domain, proxy `/api` và `/uploads` về backend; backend Spring Boot chạy container riêng; PostgreSQL chạy container riêng với volume persistent.
- Không dùng pgAdmin trong production mặc định; chỉ bật riêng khi cần debug.

## Implementation Changes
- Thêm Docker hóa backend:
  - Tạo `backend/Dockerfile` multi-stage: build bằng Maven + Java 21, runtime bằng JRE 21.
  - Backend container chạy port `8080`.
  - Set env production:
    - `DB_URL=jdbc:postgresql://postgres:5432/pet_service`
    - `DB_USERNAME`
    - `DB_PASSWORD`
    - `JWT_SECRET`
    - `JWT_EXPIRATION_MINUTES=480`
    - `CORS_ALLOWED_ORIGINS=https://your-domain.com`
    - `PET_PHOTOS_DIR=/app/uploads/pets`
  - Mount volume uploads vào `/app/uploads/pets`.

- Thêm Docker hóa frontend:
  - Tạo `frontend/Dockerfile` multi-stage: build React/Vite bằng Node, serve bằng Nginx.
  - Build frontend với:
    - `VITE_API_URL=/api`
  - Nginx frontend cần fallback React Router về `index.html`.

- Thêm production compose:
  - Tạo `docker-compose.prod.yml` gồm:
    - `postgres`
    - `backend`
    - `frontend`
  - Volumes:
    - `postgres_data:/var/lib/postgresql/data`
    - `pet_uploads:/app/uploads/pets`
  - Network nội bộ cho các service.
  - Chỉ expose frontend/Nginx ra host port `80`; backend và postgres chỉ dùng nội bộ Docker network.

- Thêm production env mẫu:
  - Tạo `.env.prod.example` chứa tên biến cần điền, không chứa secret thật.
  - File thật `.env.prod` sẽ nằm trên VPS và không commit.
  - Dùng password DB mạnh và `JWT_SECRET` dài, random.

- Nginx/domain/HTTPS:
  - Ban đầu chạy app qua HTTP port `80` để kiểm tra.
  - Sau đó cấu hình domain trỏ A record về VPS.
  - Cài HTTPS bằng Certbot hoặc dùng reverse proxy HTTPS ngoài compose nếu muốn đơn giản hóa SSL.
  - Với cùng domain:
    - `/` serve frontend
    - `/api/*` proxy backend
    - `/uploads/*` proxy backend để ảnh pet hiển thị đúng

## Deploy Steps
- Trên VPS:
  - Cài Docker và Docker Compose plugin.
  - Clone repo.
  - Tạo `.env.prod` từ `.env.prod.example`.
  - Chạy:
    ```bash
    docker compose --env-file .env.prod -f docker-compose.prod.yml up -d --build
    ```
  - Xem log:
    ```bash
    docker compose -f docker-compose.prod.yml logs -f backend
    docker compose -f docker-compose.prod.yml logs -f frontend
    docker compose -f docker-compose.prod.yml logs -f postgres
    ```

## Test Plan
- Kiểm tra container:
  - `docker compose -f docker-compose.prod.yml ps`
  - Backend log không lỗi Flyway/JPA.
  - PostgreSQL volume vẫn còn dữ liệu sau restart.

- Kiểm tra chức năng:
  - Mở domain thấy frontend.
  - Login bằng tài khoản seed.
  - Gọi `/api/auth/me` thành công sau login.
  - Tạo pet, tạo booking.
  - Upload ảnh pet và reload trang vẫn thấy ảnh.
  - Restart containers rồi kiểm tra booking và ảnh vẫn còn.

- Kiểm tra production config:
  - Frontend gọi `/api`, không còn gọi `localhost:8080`.
  - CORS chỉ cho domain production.
  - PostgreSQL không expose public port.
  - Không dùng `JWT_SECRET` mặc định.

## Assumptions
- VPS dùng Ubuntu hoặc distro Linux phổ biến có Docker Compose plugin.
- Production dùng một domain chính, ví dụ `https://your-domain.com`.
- PostgreSQL chạy bằng container trên cùng VPS.
- SSL có thể làm sau khi app chạy HTTP ổn định.
- pgAdmin không deploy production mặc định.



User
 ↓
Domain / Port 80
 ↓
Frontend Nginx container
 ↓        ↓
React    /api proxy
          ↓
      Backend Spring Boot container
          ↓
      PostgreSQL container + volume


Phase 1: Dockerize backend
- backend/Dockerfile
- build jar bằng Maven
- runtime Java 21
- chạy port 8080

Phase 2: Dockerize frontend
- frontend/Dockerfile
- build Vite với VITE_API_URL=/api
- serve bằng Nginx
- fallback React Router về index.html

Phase 3: Compose production
- postgres container
- backend container
- frontend nginx container
- chỉ expose frontend port 80
- backend/postgres không expose public
- volumes cho postgres và uploads

Phase 4: Deploy VPS
- cài Docker
- clone repo
- tạo .env.prod
- docker compose up -d --build

Phase 5: Test
- mở domain
- login
- tạo pet
- upload ảnh
- tạo booking
- restart container
- kiểm tra dữ liệu còn không

Phase 6: HTTPS
- trỏ domain về VPS
- cài SSL sau khi HTTP chạy ổn


VPS Ubuntu
│
├── Docker
│   │
│   ├── frontend container
│   │   ├── Nginx
│   │   ├── React build
│   │   ├── / → index.html
│   │   ├── /api → backend:8080
│   │   └── /uploads → backend:8080
│   │
│   ├── backend container
│   │   ├── Spring Boot
│   │   ├── Java 21
│   │   ├── port 8080 nội bộ
│   │   └── /app/uploads/pets
│   │
│   └── postgres container
│       ├── PostgreSQL
│       └── /var/lib/postgresql/data
│
├── volume postgres_data
└── volume pet_uploads
