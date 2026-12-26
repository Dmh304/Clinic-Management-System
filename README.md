# ECMS – Eyes Clinic Management System

Hệ thống quản lý phòng khám mắt: đặt lịch, tiếp đón, bệnh án điện tử, đơn thuốc và đơn kính, xét nghiệm, hóa đơn, báo cáo.

Đồ án nhóm 5 người, 05–07/2026.

<!-- TODO: thêm 2–3 ảnh chụp màn hình vào docs/images rồi chèn tại đây -->

## Công nghệ

| Phần | Công nghệ |
|---|---|
| Backend | Java 17, Spring Boot 3.4, Spring Security, JWT, Spring Data JPA, WebSocket (STOMP) |
| Frontend | React 19, Vite, Redux Toolkit, Ant Design, Tailwind CSS |
| Database | SQL Server |

## Chức năng theo vai trò

| Vai trò | Chức năng chính |
|---|---|
| Bệnh nhân | Đặt, đổi, hủy lịch; xem bệnh án, đơn thuốc, hóa đơn; đặt kính; chat hỗ trợ |
| Lễ tân | Tiếp đón, lịch vãng lai, thu phí, đơn kính, trả lời chat |
| Bác sĩ | Hàng đợi khám, bệnh án, kê đơn, chỉ định xét nghiệm |
| Kỹ thuật viên | Nhập kết quả xét nghiệm, gia công kính |
| Dược sĩ | Phát thuốc |
| Điều dưỡng | Thực hiện buổi chăm sóc |
| Quản lý | Lịch và phòng, gói dịch vụ, khuyến mãi, blog, báo cáo, lương |
| Admin | Tài khoản, cấu hình hệ thống, nhật ký thao tác |

## Cài đặt

Cần có JDK 17, Node.js 20.19+ và SQL Server.

1. **Database** (tạo `ecms_db`; script seed chỉ dùng trên máy phát triển):

   ```bash
   sqlcmd -S localhost,1433 -U sa -P <mật khẩu> -C -f 65001 -I -i database/ecms_schema.sql
   sqlcmd -S localhost,1433 -U sa -P <mật khẩu> -C -f 65001 -I -i database/ecms_data_seed.sql
   ```

   Nếu đã có database cũ, chạy các file `database/migration_*.sql` thay vì tạo lại.

2. **Backend** (http://localhost:8080, Swagger tại `/swagger-ui.html`):

   ```bash
   cd backend
   cp src/main/resources/application.properties.example src/main/resources/application.properties
   # điền mật khẩu database, đặt biến môi trường JWT_SECRET
   ./mvnw spring-boot:run
   ```

3. **Frontend** (http://localhost:5173):

   ```bash
   cd frontend
   cp .env.example .env
   npm install
   npm run dev
   ```

Để thử nhanh bằng tài khoản demo không cần OTP, đặt `app.demo-login.enabled=true` và dùng tab **Demo** ở trang đăng nhập. Danh sách tài khoản nằm ở đầu file `database/ecms_data_seed.sql`.

## Kiểm thử

```bash
cd backend
# Phân quyền, khóa đăng nhập, WebSocket, upload: không cần database
./mvnw test -Dtest="SecurityRulesTest,LoginLockoutTest,WebSocketSecurityTest,FileUploadControllerTest"
# Toàn bộ: cần SQL Server và application.properties
./mvnw test
```

## Bảo mật

- Phân quyền theo URL trong `SecurityConfig`; endpoint chưa khai báo sẽ bị chặn.
- Bệnh nhân chỉ xem được dữ liệu của mình (`OwnershipGuard`).
- Nhân viên đăng nhập bằng mật khẩu và OTP; sai 5 lần thì khóa tài khoản.
- Mật khẩu băm bằng BCrypt; đổi hoặc đặt lại mật khẩu sẽ thu hồi mọi phiên đăng nhập cũ.
