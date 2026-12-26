# Báo cáo tổng hợp code review — Chuẩn bị báo cáo

**Phạm vi:** 3 luồng nghiệp vụ
1. **Authentication & Account Management** (UC-01 → UC-10)
2. **System Administration & Security** (UC-55, UC-56, UC-57)
3. **Administration & Analytics** — chỉ 2 chức năng: **Manage Blog Post** và **Manage Doctor Profile & Homepage Showcase** (trong code hiện tại 2 chức năng này do vai trò **Clinic Manager** đảm nhiệm, không phải Admin — xem ghi chú ở mục 4)

**Ngày khảo sát:** 2026-07-28 · **Nhánh:** `manhhung`

> Tài liệu này trả lời trực tiếp 3 yêu cầu của giảng viên:
> 1. Luồng code FE → BE: view/UI → controller → service → repository → entity (mục 1).
> 2. Vị trí validate cho mọi form create/update: FE (file, hàm) + BE (file, hàm) (mục 5, và trong từng UC).
> 3. Các số liệu Dashboard: cách tính + câu lệnh SQL/JPQL (mục 6).
>
> Ngoài ra tài liệu còn có bảng kiểm tra **comment/Javadoc** cho từng hàm quan trọng, và mapping từng UC ↔ Business Rule (BR) theo SRS (`EYES_CLINIC_PROJECT_INSTRUCTIONS.md`).

---

## Mục lục

0. [Business Rules liên quan](#0-business-rules-liên-quan)
1. [Kiến trúc chung & luồng dữ liệu FE → BE](#1-kiến-trúc-chung--luồng-dữ-liệu-fe--be)
2. [Luồng Authentication & Account Management (UC-01 → UC-10)](#2-luồng-authentication--account-management-uc-01--uc-10)
3. [Luồng System Administration & Security (UC-55, UC-56, UC-57)](#3-luồng-system-administration--security-uc-55-uc-56-uc-57)
4. [Administration & Analytics (phạm vi hẹp): Manage Blog Post & Manage Doctor Profile/Homepage Showcase](#4-administration--analytics-phạm-vi-hẹp)
5. [Tổng hợp: vị trí Validate cho mọi form Create/Update](#5-tổng-hợp-vị-trí-validate-cho-mọi-form-createupdate)
6. [Tổng hợp: số liệu Dashboard & cách tính + SQL](#6-tổng-hợp-số-liệu-dashboard--cách-tính--sql)
7. [Checklist comment hàm (Có / Không / Sơ sài)](#7-checklist-comment-hàm)
8. [Các điểm lệch giữa SRS/BR và code thực tế — chuẩn bị cho câu hỏi khó](#8-các-điểm-lệch-giữa-srsbr-và-code-thực-tế)

---

## 0. Business Rules liên quan

| BR ID | Tên | Nội dung | UC liên quan |
|---|---|---|---|
| **BR-01** | Password Policy | Mật khẩu ≥ 8 ký tự, có hoa/thường/số; hash bcrypt cost ≥ 12 | UC-01, UC-04, UC-06, UC-07 |
| **BR-02** | Account Locking | 5 lần sai trong 30 phút → khoá 30 phút | UC-04 |
| **BR-09** | No Hard Delete | Chỉ soft-delete/deactivate với bản ghi nghiệp vụ, không xoá cứng | UC-25, UC-27, UC-36, UC-42, UC-53, **UC-55**, **UC-56** |

(Không có BR chính thức nào trong SRS gán riêng cho UC-02/03/05/08/09/10/57, hoặc cho "Manage Blog Post"/"Manage Doctor Profile" — 2 chức năng này không phải UC được đánh số trong SRS gốc, xem mục 4).

---

## 1. Kiến trúc chung & luồng dữ liệu FE → BE

### 1.1 Sơ đồ luồng chuẩn

```
[React Component/Page]  (frontend/src/pages/**)
        │  gọi hàm trong service (vd: authService.register(data))
        ▼
[services/*.js]  → dùng axiosClient (frontend/src/api/axiosClient.js)
        │  axiosClient tự đính JWT vào header Authorization: Bearer <token>
        │  baseURL "/api" → Vite proxy forward sang backend :8080
        ▼
[Spring Security filter chain]
        │  JwtAuthFilter (backend/src/main/java/com/ecms/security/JwtAuthFilter.java)
        │  → giải mã token, set SecurityContext (role, userId, tokenVersion)
        │  → SecurityConfig.java quyết định endpoint có cần role gì (hasRole/hasAnyRole/permitAll)
        ▼
[Controller]  (backend/src/main/java/com/ecms/controller/*.java)
        │  @RestController, nhận @RequestBody DTO (@Valid → kích hoạt Bean Validation)
        │  gọi 1 hàm duy nhất ở Service, KHÔNG chứa logic nghiệp vụ
        ▼
[Service interface + ServiceImpl]  (service/*.java, service/impl/*Impl.java)
        │  chứa toàn bộ logic nghiệp vụ: validate thủ công, tính toán, enforce Business Rule,
        │  gọi Repository, ghi AuditLog, gửi Email, ...
        ▼
[Repository]  (repository/*.java — interface extends JpaRepository)
        │  Spring Data JPA sinh câu lệnh tự động theo tên hàm, hoặc @Query (JPQL) thủ công
        ▼
[Entity]  (entity/*.java — @Entity, map 1-1 với bảng SQL Server, xem ecms_schema.sql)
        ▼
[Database SQL Server]
```

Response đi ngược lại: Entity → (Service map sang DTO response, thường qua `toResponse()`/`fromEntity()`) → Controller bọc trong `ApiResponse<T>` (`{ success, message, data }`) → `axiosClient` interceptor trả thẳng `res.data` → Component nhận `{ success, message, data }`.

### 1.2 Ví dụ cụ thể minh hoạ toàn bộ chuỗi (UC-01 Đăng ký tài khoản)

| Lớp | File | Hàm |
|---|---|---|
| **View/UI** | `frontend/src/pages/auth/RegisterPage.jsx` | Form AntD → `onFinish` gọi `authService.register(values)` |
| **FE service** | `frontend/src/services/authService.js` | `register(data)` → `axiosClient.post('/v1/auth/register', data)` |
| **HTTP layer** | `frontend/src/api/axiosClient.js` | interceptor gắn header, forward `/api/**` → backend `:8080` |
| **Security filter** | `backend/.../security/JwtAuthFilter.java` | endpoint `/api/v1/auth/register` là `permitAll` (không cần token) |
| **Controller** | `backend/.../controller/AuthController.java:27-30` | `register(@Valid @RequestBody RegisterRequest request)` → gọi `authService.register(request)` |
| **DTO (validate tự động)** | `backend/.../dto/request/RegisterRequest.java` | `@NotBlank`, `@Email`, `@Size(min=6)` — Spring tự chạy trước khi vào body hàm Controller nhờ `@Valid` |
| **Service interface** | `backend/.../service/AuthService.java:12` | khai báo `void register(RegisterRequest request)` |
| **ServiceImpl (logic)** | `backend/.../service/impl/AuthServiceImpl.java:69-91` | check email trùng (`userRepository.existsByEmail`), tạo `User` với `status=PENDING_VERIFICATION`, hash password bằng `PasswordEncoder`, gán `Role PATIENT`, phát hành token xác minh, gửi email |
| **Repository** | `backend/.../repository/UserRepository.java`, `RoleRepository.java` | `existsByEmail`, `findByName`, `save` (kế thừa `JpaRepository`) |
| **Entity** | `backend/.../entity/User.java`, `Role.java`, `UserStatus.java` | map bảng `users`, `roles` |
| **Exception → HTTP** | `backend/.../exception/GlobalExceptionHandler.java` | `MethodArgumentNotValidException` (lỗi `@Valid`) → `handleValidation()` → HTTP 400 gộp message; `IllegalArgumentException` (email trùng, ném thủ công trong Service) → `handleBadRequest()` → HTTP 400 |

### 1.3 Cơ chế xác thực & phân quyền (áp dụng cho mọi request có token)

- **Đăng nhập** cấp JWT Access Token (đóng gói email, role, `tokenVersion`) — `JwtUtil.generateToken()`.
- Mọi request sau đó, `axiosClient.js` tự gắn `Authorization: Bearer <token>` (đọc từ `localStorage.getItem('ecms_token')`).
- `JwtAuthFilter.doFilterInternal()` giải mã token mỗi request, so `tokenVersion` trong token với `tokenVersion` hiện tại trong DB (`User.tokenVersion`) — nếu lệch (vd: Admin vừa deactivate tài khoản) → từ chối, dù token chưa hết hạn TTL.
- `SecurityConfig.java` định nghĩa theo từng endpoint: `permitAll()` (public), `hasRole("X")`, `hasAnyRole("X","Y")`, hoặc `authenticated()` (mọi role đã đăng nhập).
- Ở **frontend**, `ProtectedRoute.jsx` (bọc quanh route trong `AppRouter.jsx`) kiểm tra `isAuthenticated` + `allowedRoles` lấy từ Redux `state.auth` (đồng bộ 2 lớp bảo vệ: FE chặn hiển thị route, BE chặn thật sự ở tầng API).
- 401 (token hết hạn/không hợp lệ) → `axiosClient` interceptor tự xoá session + redirect `/login`. 403 (đúng token nhưng sai quyền) → không xoá token, để component tự xử lý thông báo lỗi.

---

## 2. Luồng Authentication & Account Management (UC-01 → UC-10)

### 2.1 Danh sách UC

| UC | Tên | Actor |
|---|---|---|
| UC-01 | Register User Account | Guest |
| UC-02 | View Home Page | Guest |
| UC-03 | View Blog List (public) | Guest |
| UC-04 | Log In to System | Mọi role |
| UC-05 | Log Out of System | Mọi role |
| UC-06 | Reset Forgotten Password | User |
| UC-07 | Change Account Password | Mọi role |
| UC-08 | Manage Personal Profile | Mọi role |
| UC-09 | Receive System Notification | Mọi role (trừ Admin theo bảng gốc, thực tế áp dụng chung) |
| UC-10 | Interact with AI Chatbot (ECMS-Bot) | Patient — **⚠️ chưa triển khai, xem 8.6** |

### 2.2 File Frontend (toàn luồng)

| File | Vai trò |
|---|---|
| `frontend/src/pages/auth/RegisterPage.jsx` | UC-01 — form đăng ký |
| `frontend/src/pages/auth/VerifyEmailPage.jsx` | UC-01 — xác minh email từ link |
| `frontend/src/pages/HomePage.jsx` | UC-02 — trang chủ |
| `frontend/src/pages/BlogListPage.jsx`, `BlogDetailPage.jsx` | UC-03 — danh sách/chi tiết blog public |
| `frontend/src/pages/auth/LoginPage.jsx` | UC-04 — 3 tab: Bệnh nhân / Nhân viên (OTP) / Demo, + Google OAuth |
| `frontend/src/components/layout/Header.jsx` (và các Layout theo role: `DoctorLayout`, `ReceptionistLayout`, `ManagerLayout`, `LabTechnicianLayout`, `AdminLayout`) | UC-05 — nút "Đăng xuất" |
| `frontend/src/pages/auth/ForgotPasswordPage.jsx`, `ResetPasswordPage.jsx` | UC-06 |
| `frontend/src/pages/shared/ChangePasswordPage.jsx` | UC-07 |
| `frontend/src/pages/shared/ProfilePage.jsx` | UC-08 |
| `frontend/src/components/layout/NotificationBell.jsx` | UC-09 — chuông thông báo (polling 30s) |
| `frontend/src/components/chat/SupportBox.jsx` | Gần nhất với UC-10 nhưng thực chất là live-chat người thật (UC-22), xem 8.6 |
| `frontend/src/services/authService.js`, `userService.js`, `blogService.js`, `notificationService.js` | Service gọi API cho cả nhóm |
| `frontend/src/store/slices/authSlice.js` | Redux: `loginSuccess`, `logout`, `updateUser` |
| `frontend/src/store/slices/notificationSlice.js` | **Stub rỗng, không dùng** (xem 8.6) |
| `frontend/src/hooks/useNotification.js` | **Stub `// TODO: implement`, không dùng** |
| `frontend/src/routes/AppRouter.jsx`, `ProtectedRoute.jsx` | Định tuyến + bảo vệ route |
| `frontend/src/api/axiosClient.js` | HTTP client dùng chung |

### 2.3 File Backend (toàn luồng)

| Lớp | File |
|---|---|
| Controller | `AuthController.java`, `UserController.java`, `BlogController.java`, `NotificationController.java`, `ChatController.java` |
| Service interface | `AuthService.java`, `UserService.java`, `BlogService.java`, `NotificationService.java`, `ChatService.java`, `VerificationTokenService.java` |
| ServiceImpl | `AuthServiceImpl.java`, `UserServiceImpl.java`, `BlogServiceImpl.java`, `NotificationServiceImpl.java`, `ChatServiceImpl.java`, `VerificationTokenServiceImpl.java`, `EmailServiceImpl.java` |
| Repository | `UserRepository.java`, `RoleRepository.java`, `NotificationRepository.java`, `BlogRepository.java`, `BlogCategoryRepository.java` |
| Entity | `User.java`, `Role.java`, `UserStatus.java`, `Notification.java`, `VerificationToken.java`, `VerificationTokenType.java`, `BlogPost.java`, `BlogCategory.java` |
| DTO request | `RegisterRequest.java`, `LoginRequest.java`, `GoogleLoginRequest.java`, `StaffLoginRequest.java`, `StaffVerifyOtpRequest.java`, `ForgotPasswordRequest.java`, `ResetPasswordRequest.java`, `ChangePasswordRequest.java`, `VerifyChangePasswordOtpRequest.java`, `UpdateProfileRequest.java`, `ResendVerificationRequest.java`, `AdminUnlockUserRequest.java` |
| DTO response | `AuthResponse.java`, `UserProfileResponse.java`, `NotificationResponse.java`, `BlogResponse.java` |
| Bảo mật | `security/JwtUtil.java`, `security/JwtAuthFilter.java`, `security/UserDetailsServiceImpl.java`, `config/SecurityConfig.java`, `config/WebSocketConfig.java` |
| Exception | `exception/GlobalExceptionHandler.java` |

### 2.4 Chi tiết từng UC

#### UC-01 — Register User Account
- **Flow:** `RegisterPage.jsx` → `authService.register()` → `POST /api/v1/auth/register` (permitAll) → `AuthController.register()` (dòng 27-30, có comment) → `AuthService.register()` → `AuthServiceImpl.register()` (dòng 69-91, có comment) → `UserRepository.existsByEmail`/`save`, `RoleRepository.findByName` → entity `User`.
- **BR-01:** enforce ở `RegisterRequest.java:25-27` (`@Size(min=6)`) và `RegisterPage.jsx:210-213` (rule `min:6`) — **chỉ enforce độ dài, thiếu điều kiện hoa/thường/số**; hash bằng `BCryptPasswordEncoder()` mặc định (`SecurityConfig.java:27-30`) — **cost mặc định (10), chưa cấu hình ≥12** theo BR-01.
- **Comment:** Controller/Service/DTO đều **Có** comment.

#### UC-02 — View Home Page
- **Flow:** `HomePage.jsx` gọi lại `serviceService`, `doctorService` (API public, permitAll) — không có controller riêng cho "trang chủ", chỉ tổng hợp dữ liệu có sẵn.
- Không có form, không có BR áp dụng.

#### UC-03 — View Blog List (public)
- **Flow:** `BlogListPage.jsx` → `blogService.getAllBlogs()` → `GET /api/v1/blogs` (permitAll) → `BlogController.getAllBlogs()` (dòng 29-32, có comment) → `BlogServiceImpl.getAllPublishedBlogs()` (dòng 44-53, có comment, dùng `@Transactional(readOnly=true)`) → `BlogRepository.findByStatusOrderByPublishedAtDesc` → entity `BlogPost`.
- Read-only, không có BR/validate.

#### UC-04 — Log In to System
- **Flow (email/password):** `LoginPage.jsx` → `authService.login()` → `POST /api/v1/auth/login` → `AuthController.login()` (dòng 48-51, có comment) → `AuthServiceImpl.login()` (dòng 118-150, có comment) → `UserRepository.findByEmailOrPhone` → so khớp `PasswordEncoder.matches()` → `JwtUtil.generateToken()`.
- **Flow nhân viên (2 bước OTP):** `staffLogin()` → gửi OTP qua email (chưa cấp JWT) → `staffVerifyOtp()` → xác minh OTP → cấp JWT.
- **BR-02 (Account Locking):**
  - Hằng số: `AuthServiceImpl.java:43-44` — `MAX_FAILED_ATTEMPTS=5`, `LOCK_MINUTES_PATIENT=30`.
  - Đếm/khoá: `registerFailedAttempt()` (dòng 406-416).
  - Check trước login: `ensureNotLocked()` (dòng 388-402).
  - **Khác biệt quan trọng:** Patient tự mở khoá sau 30 phút (`lockUntil` có giá trị cụ thể); **Staff bị khoá vô thời hạn** (`lockUntil=null`) tới khi **Admin** unlock thủ công qua `AuthController.adminUnlockUser()` (dòng 115-119) hoặc `AdminUserServiceImpl.unlockUser()`.
- **Comment:** Có ở Controller + ServiceImpl cho toàn bộ 5 method login (`login`, `loginWithGoogle`, `staffLogin`, `staffVerifyOtp`, `demoLogin`).

#### UC-05 — Log Out of System
- **Flow:** `Header.jsx handleLogout()` → `dispatch(logout())` (`authSlice.js:48-55`, xoá Redux state + `localStorage`) → điều hướng `/`.
- **⚠️ Không có API backend cho logout** — JWT stateless, đăng xuất xử lý hoàn toàn phía client. Xem điểm lưu ý ở mục 8.

#### UC-06 — Reset Forgotten Password
- **Flow:** `ForgotPasswordPage.jsx` → `POST /api/v1/auth/forgot-password` → `AuthServiceImpl.forgotPassword()` (dòng 278-294, có comment — luôn phản hồi giống nhau dù email có tồn tại hay không, chống dò email) → phát hành token 15 phút (`VerificationTokenServiceImpl.issuePasswordResetToken()`, dòng 46-52) → gửi email → `ResetPasswordPage.jsx` → `POST /api/v1/auth/reset-password` → `AuthServiceImpl.resetPassword()` (dòng 297-314) → hash mật khẩu mới, **reset `failedLoginAttempts=0`, `lockUntil=null`** (tự mở khoá BR-02 khi đổi mật khẩu thành công).
- **BR-01:** `ResetPasswordRequest.java:13-15` chỉ `@Size(min=6)` — cùng gap với UC-01.

#### UC-07 — Change Account Password
- **Flow (2 bước, có OTP xác nhận):** `ChangePasswordPage.jsx` → `PUT /api/v1/auth/change-password` → `AuthServiceImpl.changePassword()` (dòng 320-337) — xác minh mật khẩu hiện tại, lưu tạm mật khẩu mới (hash) vào `ConcurrentHashMap` in-memory, gửi OTP → `POST /api/v1/auth/change-password/verify-otp` → `AuthServiceImpl.verifyChangePasswordOtp()` (dòng 342-355) — áp dụng mật khẩu đã lưu tạm.
- **BR-01:** `ChangePasswordRequest.java:18-20` — **duy nhất DTO đúng min=8 theo BR-01**, nhưng vẫn thiếu điều kiện hoa/thường/số.
- **⚠️ Lưu ý:** UI thông báo "đổi mật khẩu sẽ đăng xuất mọi thiết bị khác" nhưng backend **không tăng `tokenVersion`** khi đổi mật khẩu → JWT cũ trên thiết bị khác vẫn còn hợp lệ.

#### UC-08 — Manage Personal Profile
- **Flow:** `ProfilePage.jsx` → `userService.updateProfile()` → `PUT` → `UserController.updateProfile()` (dòng 30-36, có comment) → `UserServiceImpl.updateProfile()` (dòng 49-128, có comment) — cập nhật `User` (fullName/phone) + `Patient` (nếu có; tự tạo `Patient` với `patientCode` sinh mẫu `PT%04d` nếu Patient tự đăng ký chưa có bản ghi) → `UserRepository`, `PatientRepository`.
- **Validate:** chỉ enforce đầy đủ ở **Backend** (`UpdateProfileRequest.java` — `@Pattern` cho `phone`, `cccd`, `bloodType`, `emergencyContactPhone`); **Frontend không có regex tương ứng**, chỉ có `required` trên `fullName` và giới hạn ngày sinh (không tương lai, tuổi ≤120).

#### UC-09 — Receive System Notification
- **Flow:** sự kiện nghiệp vụ (đặt lịch, kết quả xét nghiệm...) → Service liên quan gọi `NotificationServiceImpl.createForUser/createForRole/...` → lưu `Notification` → `NotificationBell.jsx` **polling mỗi 30 giây** (`GET /api/v1/notifications/unread-count`) — **không dùng WebSocket** dù hạ tầng STOMP có sẵn (`WebSocketConfig.java`, nhưng thực tế chỉ dùng cho chat UC-22).
- Badge số chưa đọc tính bằng JPQL COUNT (chi tiết ở mục 6).
- `useNotification.js` và `notificationSlice.js` (Redux) là **stub rỗng, không được dùng ở đâu** — state nằm local trong `NotificationBell`.

#### UC-10 — Interact with AI Chatbot (ECMS-Bot)
- **Kết luận: chưa triển khai.** Không có tích hợp AI/LLM nào trong code (đã grep `chatbot|ECMS-Bot|openai|gemini` — chỉ xuất hiện trong tài liệu SRS, không trong `.java`/`.jsx`).
- Tính năng gần nhất là **live-chat người thật** Patient ↔ Receptionist qua WebSocket/STOMP, code tự gắn nhãn là **UC-22** trong comment (`ChatController.java`, `SupportBox.jsx`) — không nên nhầm lẫn là UC-10 khi báo cáo.

---

## 3. Luồng System Administration & Security (UC-55, UC-56, UC-57)

### 3.1 Định tuyến & bảo mật chung
- **Frontend:** mọi route `/admin/*` bọc `<ProtectedRoute allowedRoles={['ADMIN']}>` + `<AdminLayout/>` (`AppRouter.jsx:246-253`).
- **Backend:** `SecurityConfig.java:451-452` — `.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")`.
- **1 Controller chung cho cả 3 UC:** `backend/.../controller/AdminController.java` (261 dòng) — có header comment gắn rõ UC-55/56/57 và ghi chú BR-09 ngay đầu file.

### 3.2 UC-55 — Manage User Account

**Frontend:**
| File | Vai trò |
|---|---|
| `frontend/src/pages/admin/UserManagementPage.jsx` | CRUD tài khoản **nhân viên** (list/filter/phân trang + modal Create/Edit + Activate/Deactivate/Unlock/Reset password/Delete) |
| `frontend/src/pages/admin/PatientAccountPage.jsx` | Quản lý tài khoản **Patient** — phạm vi hẹp: chỉ Unlock + Reset password (không Create/Edit/Activate/Deactivate, đúng theo SRS "Admin không được tạo Patient trực tiếp") |
| `frontend/src/services/adminUserService.js`, `adminPatientService.js` | Gọi API |

**Backend:**
| Endpoint | Method | Controller | Service |
|---|---|---|---|
| `/admin/users` | POST | `AdminController.java:53-59` | `AdminUserService.createUser` |
| `/admin/users` | GET | `:62-71` | `searchUsers` |
| `/admin/users/{id}` | GET/PUT | `:74-86` | `getUser` / `updateUser` |
| `/admin/users/{id}/activate` | PATCH | `:89-94` | `activateUser` |
| `/admin/users/{id}/deactivate` | PATCH | `:97-102` | `deactivateUser` |
| `/admin/users/{id}/unlock` | PATCH | `:105-110` | `unlockUser` |
| `/admin/users/{id}/reset-password` | PATCH | `:113-118` | `resetPassword` |
| `/admin/users/{id}` | DELETE | `:121-126` | `softDeleteUser` |
| `/admin/patients` | GET | `:131-139` | `AdminPatientService.searchPatients` |
| `/admin/patients/{id}/unlock`, `/reset-password` | PATCH | `:142-155` | `unlockPatient` / `resetPatientPassword` |

Service/Repository/Entity: `AdminUserService.java`, `AdminUserServiceImpl.java` (357 dòng, Javadoc-style tiếng Việt đầy đủ cho từng hàm), `AdminPatientServiceImpl.java`, `UserRepository.java` (JPQL `searchStaffUsers`/`searchPatientUsers`), `User.java`, `UserStatus.java` (`PENDING_VERIFICATION, ACTIVE, LOCKED, DISABLED`).

**BR-09 (No Hard Delete) — enforce rõ ràng:**
```java
// AdminUserServiceImpl.java — softDeleteUser()
if (user.getStatus() != UserStatus.DISABLED) {
    throw new IllegalStateException("Chỉ có thể xoá tài khoản đã bị vô hiệu hoá (DISABLED)");
}
user.setDeletedAt(LocalDateTime.now());   // KHÔNG xoá bản ghi khỏi DB
```
`searchStaffUsers` (JPQL) tự động loại `deletedAt IS NULL` khỏi kết quả tìm kiếm → user "biến mất" khỏi danh sách mà vẫn giữ toàn vẹn dữ liệu liên kết (appointment, prescription, audit log).

**Validate CREATE/UPDATE user:**
- FE: `UserManagementPage.jsx` — modal Create dùng AntD `Form` rules: `fullName` required, `email` required + `type:'email'`, `role` required; `specialty`/`licenseNumber` chỉ hiện & required khi `role === 'DOCTOR'`.
- BE: `CreateStaffUserRequest.java` (`@NotBlank fullName`, `@NotBlank @Email email`, `@NotBlank role`) + validate thủ công trong `AdminUserServiceImpl`:
  ```java
  if (userRepository.existsByEmail(request.getEmail()))
      throw new ConflictException("This email is already registered.");
  // validateRoleSpecificFields(): DOCTOR bắt buộc specialty + licenseNumber, check trùng license
  if (doctorRepository.existsByLicenseNumber(request.getLicenseNumber().trim()))
      throw new ConflictException("Số chứng chỉ hành nghề đã được đăng ký: " + ...);
  ```

**Comment:** Có, đầy đủ ở mọi hàm quan trọng (Controller + ServiceImpl) — mức tốt nhất trong 3 luồng.

### 3.3 UC-56 — Configure System and Data

> **⚠️ Phạm vi thực tế hẹp hơn SRS mô tả:** `SystemConfigPage.jsx` ghi rõ trong comment đầu file *"Không quản lý Service catalogue/Medicine catalogue — thuộc phạm vi Clinic Manager"*. Quản lý danh mục dịch vụ/giá nằm ở `ClinicServiceController.java` (role MANAGER); danh mục thuốc chỉ có GET public, không có CRUD Admin. UC-56 trong code thực chỉ còn: **Clinic Info, Notification Templates, Roles & Permissions (read-only)**.

**Frontend:** `frontend/src/pages/admin/SystemConfigPage.jsx` — 3 tab: `ClinicInfoTab`, `NotificationTemplatesTab` (có modal Create/Edit), `RolesPermissionsTab` (read-only). Service: `systemConfigService.js`.

**Backend:**
| Endpoint | Method |
|---|---|
| `/admin/config/clinic-info` | GET/PUT |
| `/admin/config/notification-templates` | GET/POST |
| `/admin/config/notification-templates/{id}` | PUT |
| `/admin/config/notification-templates/{id}/deactivate` | PATCH |
| `/admin/config/notification-templates/{id}` | **DELETE — luôn trả 400, không đụng service/DB** |
| `/admin/config/roles-permissions` | GET (đọc `RolePermissionCatalog` tĩnh trong code) |

Service: `SystemConfigServiceImpl.java`, `NotificationTemplateServiceImpl.java`. Repository: `SystemConfigRepository.java` (key-value), `NotificationTemplateRepository`. Entity: `SystemConfig.java`, `NotificationTemplate.java`.

**BR-09 enforce:**
```java
// AdminController.java — deleteNotificationTemplate()
@DeleteMapping("/config/notification-templates/{id}")
public ResponseEntity<ApiResponse<Void>> deleteNotificationTemplate(@PathVariable Long id) {
    return ResponseEntity.badRequest().body(ApiResponse.error(
            "This item is in use. Deactivate instead of deleting."));
}
```
Dùng `deactivate` (set `active=false`) thay vì xoá.

**Validate CREATE/UPDATE:**
- FE: `ClinicInfoTab` — 4 field `required: true`. `NotificationTemplatesTab` modal — `templateKey` required + disabled khi edit, `channel` required (Select cố định EMAIL/SMS/IN_APP) + disabled khi edit, `body` required.
- BE: `UpdateClinicInfoRequest.java` (4 field `@NotBlank`), `CreateNotificationTemplateRequest.java` (`@NotBlank templateKey/channel/body`), `UpdateNotificationTemplateRequest.java` (chỉ `@NotBlank body` — chủ đích không cho đổi key/channel sau khi tạo). Check trùng key thủ công:
  ```java
  if (templateRepository.existsByTemplateKey(key))
      throw new ConflictException("Template key này đã tồn tại: " + key);
  ```
  Validate channel hợp lệ: `validateChannel()` whitelist `EMAIL/SMS/IN_APP`.

**Comment:** Controller tốt (1 dòng/endpoint); **`SystemConfigServiceImpl`/`NotificationTemplateServiceImpl` sơ sài hơn UC-55** — chỉ `@Override`, thiếu mô tả nghiệp vụ trên method.

### 3.4 UC-57 — Manage System Audit Log

**Frontend:** `frontend/src/pages/admin/AuditLogPage.jsx` (bảng + filter actor/action/entityType/entityId/khoảng ngày + modal xem before/after + Export CSV), `AdminDashboardPage.jsx` (dùng lại `auditLogService.search` để hiển thị "Hoạt động gần đây"). Service: `auditLogService.js`.

**Backend:**
| Endpoint | Method |
|---|---|
| `/admin/audit-logs` | GET |
| `/admin/audit-logs/{id}` | GET |
| `/admin/audit-logs/export` | GET (CSV stream) |

Không có PUT/PATCH/DELETE — đúng bản chất append-only. Service: `AuditLogServiceImpl.java`. Repository: `AuditLogRepository.java`. Entity: `AuditLog.java`.

**Cách ghi log:** **Không dùng AOP** (không có `@Aspect` nào trong repo) — mỗi service nghiệp vụ **tự gọi thủ công** `auditLogService.log(actorUserId, action, entityType, entityId, oldValue, newValue, ipAddress)` trong cùng transaction. 8 nơi gọi: `AdminUserServiceImpl`, `AdminPatientServiceImpl`, `SystemConfigServiceImpl`, `NotificationTemplateServiceImpl`, `AuthServiceImpl` (chỉ action `DEMO_LOGIN`), `CareSessionServiceImpl`, `DiscountCampaignServiceImpl`, `PayrollServiceImpl`.

> **⚠️ Khoảng trống quan trọng:** SRS yêu cầu audit log ghi "login/logout, truy cập EMR, RBAC, tạo prescription, thanh toán, cấu hình" — nhưng `EMRServiceImpl`, `PrescriptionServiceImpl`, `PaymentServiceImpl`, `InvoiceServiceImpl` **0 lần gọi** `auditLogService`; login thường (không phải demo) và logout cũng **không được ghi**. Đây là hạn chế đã được ghi nhận sẵn trong Javadoc của `AuditLogService.java` ("phạm vi tích hợp đó nằm ngoài UC-57").

**Comment:** Có, đầy đủ nhất trong 3 UC (cả interface lẫn header file).

---

## 4. Administration & Analytics (phạm vi hẹp)

> **Ghi chú quan trọng:** SRS liệt kê nhóm "Administration & Analytics" gồm UC-48 → UC-59 (Dashboard, Revenue Report, Payroll, Room Catalogue...), **không có UC nào tên chính xác "Manage Blog Post" hay "Manage Doctor Profile & Homepage Showcase"**. Trong **code thực tế**, 2 chức năng này tồn tại và do vai trò **Clinic Manager** đảm nhiệm (không phải Admin) — nằm ở `frontend/src/pages/manager/`. Tài liệu này khảo sát đúng 2 chức năng đó theo yêu cầu, với ghi chú rõ vị trí thực tế trong hệ thống.

### 4.1 Manage Blog Post

**Frontend:**
| File | Vai trò |
|---|---|
| `frontend/src/pages/manager/ManageBlogPage.jsx` | CRUD blog cho Manager — list/filter + modal tạo/sửa (inline, không tách component) + xoá; có 3 stat card tính **client-side** |
| `frontend/src/pages/BlogListPage.jsx`, `BlogDetailPage.jsx` | Trang public (dùng chung với UC-03) |
| `frontend/src/services/blogService.js` | `getAllForManager`, `createBlog`, `updateBlog`, `deleteBlog`, `uploadImage` |
| `frontend/src/routes/AppRouter.jsx:224,233` | `/manager/blogs` bọc `<ProtectedRoute allowedRoles={['MANAGER']}>` — **frontend chỉ cho MANAGER**, dù backend cho phép cả ADMIN |

**Backend:**
- Controller: `BlogController.java`. Service: `BlogService.java` / `BlogServiceImpl.java`. Repository: `BlogRepository.java`, `BlogCategoryRepository.java`. Entity: `BlogPost.java`, `BlogCategory.java`. DTO: `BlogRequest.java`, `BlogResponse.java`, `BlogCategoryResponse.java`. Upload dùng chung: `FileUploadController.java`.

| Endpoint | Method | Quyền |
|---|---|---|
| `/api/v1/blogs`, `/blogs/categories`, `/blogs/{id}` | GET | permitAll |
| `/api/v1/blogs/manager` | GET | MANAGER, ADMIN |
| `/api/v1/blogs` | POST | MANAGER, ADMIN |
| `/api/v1/blogs/{id}` | PUT / DELETE | MANAGER, ADMIN |

**🔴 BR-09 — VI PHẠM (hard-delete):**
```java
// BlogServiceImpl.java
@Override @Transactional
public void deleteBlog(Long id) {
    if (!blogRepository.existsById(id)) throw new ResourceNotFoundException(...);
    blogRepository.deleteById(id);   // xoá vật lý khỏi DB
}
```
`BlogPost` không có cột `deletedAt`. `ManageBlogPage.jsx` còn xác nhận rõ: `"Xoá vĩnh viễn bài viết ...? Hành động này không thể hoàn tác."`. Entity có sẵn field `status` (DRAFT/PUBLISHED/ARCHIVED) đáng lẽ dùng để soft-delete (chuyển ARCHIVED) nhưng thao tác Xoá lại gọi `deleteById` — **đây là điểm cần sửa nếu giảng viên hỏi về BR-09**.

**Validate CREATE/UPDATE:**
- FE (`ManageBlogPage.jsx`, hàm `handleSave`): chỉ check rỗng `title`/`content` thủ công (không dùng schema lib).
- BE (`BlogRequest.java`): `@NotBlank title`, `@NotBlank content`. Validate thủ công trong `BlogServiceImpl`: `resolveCategory()` (categoryId không tồn tại → 404), `normalizeStatus()` (chỉ nhận DRAFT/PUBLISHED/ARCHIVED), `generateUniqueSlug()` (tự thêm hậu tố số nếu trùng slug — không check trùng title tường minh).

**Upload ảnh:** multipart qua `FileUploadController.upload()` dùng chung với Doctor — giới hạn 5MB, chỉ nhận `image/*`, lưu `backend/uploads/`, trả URL `/api/v1/uploads/<uuid>.<ext>`, chỉ MANAGER/ADMIN được gọi.

**Thống kê:** Không có API/JPQL đếm ở backend. "Tổng bài viết / Đã xuất bản / Bản nháp" tính hoàn toàn ở FE bằng `Array.filter` trên list đã tải (xem mục 6).

**Comment:** Controller + Service interface **Có** đầy đủ; **ServiceImpl thiếu Javadoc riêng cho `createBlog`/`updateBlog`/`deleteBlog`** (chỉ có `@Override`).

### 4.2 Manage Doctor Profile & Homepage Showcase

**Frontend:**
| File | Vai trò |
|---|---|
| `frontend/src/pages/manager/ManageDoctorsPage.jsx` | Manager: bảng danh sách bác sĩ, sửa hồ sơ (modal), đổi avatar (crop modal), toggle `featured` |
| `frontend/src/pages/DoctorDetailPage.jsx` | Trang public chi tiết bác sĩ (`/doctors/:id`) |
| `frontend/src/pages/HomePage.jsx:205-403` | Section "BÁC SĨ - CHUYÊN GIA" — showcase các bác sĩ `featured=true`, fallback tĩnh nếu API rỗng |
| `frontend/src/services/doctorService.js` | `getAllDoctors`, `getDoctorById`, `getFeaturedDoctors`, `uploadAvatar`, `updateAvatar`, `updateDoctor`, `updateFeatured` |
| `frontend/src/components/AvatarCropModal.jsx` | Crop ảnh vuông kiểu Facebook, trả Blob cho cha upload |

**Không có trang "danh sách bác sĩ công khai" độc lập** — chỉ có showcase trên HomePage + trang chi tiết từng bác sĩ.

**Backend:**
- Controller: `DoctorController.java` — **không có tầng Service/ServiceImpl riêng**, Controller gọi thẳng `DoctorRepository` (khác kiến trúc với Blog).
- Repository: `DoctorRepository.java`. Entity: `Doctor.java`. DTO: `DoctorResponse.java`, `UpdateDoctorAvatarRequest.java`, `UpdateDoctorProfileRequest.java`, `UpdateDoctorFeaturedRequest.java`.
- Việc **tạo** Doctor không nằm trong `DoctorController` — tạo gián tiếp khi Admin tạo tài khoản role DOCTOR (`AdminUserServiceImpl.createProfileForRole()`, `validateRoleSpecificFields()` — xem mục 3.2).

| Endpoint | Method | Quyền |
|---|---|---|
| `/api/v1/doctors?featured=` | GET | permitAll |
| `/api/v1/doctors/{id}` | GET | permitAll |
| `/api/v1/doctors/{id}/avatar` | PATCH | MANAGER, ADMIN |
| `/api/v1/doctors/{id}` | PATCH | MANAGER, ADMIN |
| `/api/v1/doctors/{id}/featured` | PATCH | MANAGER, ADMIN |

**Không có endpoint DELETE hay CREATE trong DoctorController** — chỉ đọc + cập nhật.

**🟡 BR-09 — không áp dụng được vì thiếu chức năng:** entity `Doctor` có cột `status` (mặc định `"ACTIVE"`, dùng để lọc ở `getAllDoctors`), nhưng **không có bất kỳ hàm nào set status khác "ACTIVE"** — cơ chế soft-delete/deactivate đã thiết kế sẵn trong entity nhưng **chưa được triển khai** (dead field). Toggle `featured` chỉ ẩn/hiện ở khối showcase trang chủ, không tương đương vô hiệu hoá hồ sơ (bác sĩ vẫn hiện ở `getAllDoctors` không lọc và ở `DoctorDetailPage`). Ngoài ra, khi tài khoản User (role DOCTOR) bị Admin deactivate (UC-55, soft-delete `User.deletedAt`), **không có logic đồng bộ** cập nhật `Doctor.status` — rủi ro bác sĩ đã khoá tài khoản vẫn hiện công khai.

**Validate CREATE/UPDATE:**
- CREATE (thực chất ở `AdminUserServiceImpl.validateRoleSpecificFields()`): bắt buộc `specialty`, `licenseNumber`, check trùng license.
- UPDATE hồ sơ (`ManageDoctorsPage.jsx`, hàm `handleSave`): **FE chỉ validate `fullName` không rỗng**, không check định dạng email/phone/experienceYears.
- BE `UpdateDoctorProfileRequest.java`: **không có annotation validate nào** (`@Data` thuần) — yếu hơn hẳn Blog. `DoctorController.updateProfile()` chỉ set field nếu khác null (partial update), không check nghiệp vụ (không check trùng email/định dạng phone).
- `UpdateDoctorFeaturedRequest.java`: có `@NotNull`. `UpdateDoctorAvatarRequest.java`: không có validate.

**Upload ảnh:** dùng chung `FileUploadController` như Blog — flow riêng qua `AvatarCropModal` (crop vuông canvas→Blob JPEG) → `uploadAvatar()` → `updateAvatar()` (PATCH).

**Thống kê:** Không có (không stat card, không JPQL COUNT nào cho Doctor).

**Comment:** `getDoctorById`, `updateAvatar`, `updateProfile`, `updateFeatured` — **Có**; `getAllDoctors` và mapper `toResponse()` — **Không có** comment riêng.

### 4.3 So sánh kiến trúc Blog vs Doctor

| | Blog | Doctor |
|---|---|---|
| Tầng Service riêng | Có (`BlogService`/`BlogServiceImpl`) | **Không** — Controller gọi thẳng Repository |
| Xoá | Hard-delete (**vi phạm BR-09**) | Không có chức năng xoá nào (kể cả soft) |
| Validate DTO update | `@NotBlank title/content` | **Không có annotation nào** |
| Comment ServiceImpl | Có ở method GET, thiếu ở create/update/delete | N/A (không có Service) |

---

## 5. Tổng hợp: vị trí Validate cho mọi form Create/Update

| Form | Frontend (file, hàm/cơ chế) | Backend (file, cơ chế) |
|---|---|---|
| **Đăng ký tài khoản** (UC-01) | `RegisterPage.jsx` — AntD `Form.Item rules` (fullName không chứa số; email; phone regex `^[0-9]{9,11}$`; password min 6; confirmPassword khớp) | `RegisterRequest.java` (`@NotBlank`, `@Email`, `@Size(min=6)`) + `AuthServiceImpl.register()` check email trùng thủ công (`existsByEmail` → `IllegalArgumentException`) |
| **Quên mật khẩu / Đặt lại** (UC-06) | `ResetPasswordPage.jsx` — rule `min:6` + validator custom so khớp `confirmPassword` (dòng 86-98) | `ResetPasswordRequest.java` (`@NotBlank`, `@Size(min=6)`) + `AuthServiceImpl.resetPassword()` so khớp thủ công (dòng 300-302: `IllegalArgumentException` nếu không khớp) |
| **Đổi mật khẩu** (UC-07) | `ChangePasswordPage.jsx handleSubmit()` — JS thuần: so khớp mật khẩu (dòng 59-62), độ dài ≥8 (63-66) | `ChangePasswordRequest.java` (`@NotBlank`, `@Size(min=8)`) + `AuthServiceImpl.changePassword()` xác minh `currentPassword` bằng `passwordEncoder.matches()` |
| **Cập nhật hồ sơ cá nhân** (UC-08) | `ProfilePage.jsx` — chỉ `required` trên `fullName`, giới hạn ngày sinh; **không có regex phone/CCCD/bloodType phía FE** | `UpdateProfileRequest.java` — `@Pattern` cho `phone` (`^(0[3\|5\|7\|8\|9])[0-9]{8}$`), `cccd` (`^[0-9]{12}$`), `bloodType` (`^(A\|B\|AB\|O\|UNKNOWN)$`), `emergencyContactPhone` (cùng regex phone) |
| **Tạo/sửa tài khoản nhân viên** (UC-55) | `UserManagementPage.jsx` — modal Create/Edit, AntD rules: `fullName`/`email`(`type:'email'`)/`role` required; `specialty`/`licenseNumber` required có điều kiện khi `role==='DOCTOR'` (`Form.Item shouldUpdate`) | `CreateStaffUserRequest.java`/`UpdateStaffUserRequest.java` (`@NotBlank`) + `AdminUserServiceImpl`: check email trùng (`existsByEmail`), `validateRoleSpecificFields()` (specialty/licenseNumber bắt buộc + check trùng license khi DOCTOR) |
| **Cấu hình thông tin phòng khám** (UC-56) | `SystemConfigPage.jsx` `ClinicInfoTab` — 4 field `required:true` | `UpdateClinicInfoRequest.java` — cả 4 field `@NotBlank` |
| **Tạo/sửa mẫu thông báo** (UC-56) | `SystemConfigPage.jsx` `NotificationTemplatesTab` modal — `templateKey`/`channel`/`body` required, `channel` giới hạn Select 3 giá trị | `CreateNotificationTemplateRequest.java` (`@NotBlank` x3), `UpdateNotificationTemplateRequest.java` (chỉ `@NotBlank body`) + `NotificationTemplateServiceImpl`: check trùng key (`existsByTemplateKey`), `validateChannel()` whitelist |
| **Tạo/sửa bài blog** (Manage Blog Post) | `ManageBlogPage.jsx handleSave()` — check rỗng thủ công `title`/`content` | `BlogRequest.java` (`@NotBlank title`, `@NotBlank content`) + `BlogServiceImpl`: `resolveCategory()` (404 nếu categoryId sai), `normalizeStatus()` (whitelist DRAFT/PUBLISHED/ARCHIVED), `generateUniqueSlug()` (đảm bảo slug duy nhất) |
| **Sửa hồ sơ bác sĩ** (Manage Doctor Profile) | `ManageDoctorsPage.jsx handleSave()` — chỉ check `fullName` không rỗng | `UpdateDoctorProfileRequest.java` — **không có annotation validate nào** (yếu nhất trong toàn bộ khảo sát) |

**Cơ chế xử lý lỗi validate chung (Backend → Frontend):** `GlobalExceptionHandler.java`
- `MethodArgumentNotValidException` (lỗi `@Valid`/annotation trên DTO) → `handleValidation()` → gộp tất cả message field lỗi thành 1 chuỗi, HTTP 400.
- `IllegalArgumentException`/`IllegalStateException` (lỗi nghiệp vụ ném thủ công trong Service, vd trùng email, sai trạng thái) → HTTP 400.
- `ConflictException` (trùng dữ liệu, vd email/license/template key đã tồn tại) → HTTP 409.
- `FieldValidationException` → trả kèm map `fieldErrors` để FE tô đỏ đúng field.

---

## 6. Tổng hợp: số liệu Dashboard & cách tính + SQL

### 6.1 `AdminDashboardPage.jsx` (trang chủ Admin — UC-57 liên quan)

| Card | Giá trị hiển thị | Cách tính |
|---|---|---|
| "Audit log hôm nay" | `totalLogs` | **⚠️ Tên gây hiểu nhầm** — thực chất là **tổng toàn bộ** bản ghi audit log, KHÔNG lọc theo ngày (gọi `auditLogService.search({page:0, size:5})` không truyền `dateFrom`/`dateTo`). Lấy từ `res.data.totalElements` do BE trả (`PageResponse.of()`), số này do JPA tính qua `countQuery` bên dưới. |
| "Phiên đăng nhập admin" | `1` | **Số cứng (hardcode)**, không tính từ dữ liệu thật |
| "Vai trò đang quản lý" | `"7"` | **Số cứng (hardcode)** |
| "Trạng thái hệ thống" | `"Ổn định"` | **Chuỗi cứng (hardcode)** |

Code (`AdminDashboardPage.jsx:79-87`):
```jsx
useEffect(() => {
  auditLogService.search({ page: 0, size: 5 })
    .then((res) => {
      setRecentLogs(res.data?.content ?? [])
      setTotalLogs(res.data?.totalElements ?? 0)
    })
    .catch(() => {}).finally(() => setLoading(false))
}, [])
```

**Câu lệnh JPQL đứng sau `totalElements`** (`AuditLogRepository.java`):
```java
@Query(value = """
        SELECT a FROM AuditLog a LEFT JOIN FETCH a.user
        WHERE (:actorId IS NULL OR a.user.id = :actorId)
          AND (:action IS NULL OR a.action = :action)
          AND (:entityType IS NULL OR a.entityType = :entityType)
          AND (:entityId IS NULL OR a.entityId = :entityId)
          AND (:dateFrom IS NULL OR a.createdAt >= :dateFrom)
          AND (:dateTo IS NULL OR a.createdAt <= :dateTo)
        """,
        countQuery = """
        SELECT COUNT(a) FROM AuditLog a
        WHERE (:actorId IS NULL OR a.user.id = :actorId)
          AND (:action IS NULL OR a.action = :action)
          AND (:entityType IS NULL OR a.entityType = :entityType)
          AND (:entityId IS NULL OR a.entityId = :entityId)
          AND (:dateFrom IS NULL OR a.createdAt >= :dateFrom)
          AND (:dateTo IS NULL OR a.createdAt <= :dateTo)
        """)
Page<AuditLog> search(...);
```
Vì FE không truyền `actorId/action/entityType/entityId/dateFrom/dateTo`, mọi điều kiện `IS NULL OR ...` đều đúng với vế trái NULL → thực chất chạy `SELECT COUNT(*) FROM audit_logs` (tương đương SQL Server: `SELECT COUNT(*) FROM dbo.audit_logs`).

### 6.2 `UserManagementPage.jsx` (UC-55)
- Không có stat card riêng — chỉ `pagination.total` của bảng AntD, lấy trực tiếp `totalElements` do BE trả (không tự đếm ở FE).
- Backend: `UserRepository.searchStaffUsers()` — JPQL với `countQuery` riêng cùng điều kiện WHERE (lọc `role.name <> 'PATIENT'` và `deletedAt IS NULL`), tương tự cấu trúc `AuditLogRepository.search` ở trên.

### 6.3 `ManageBlogPage.jsx` (Manage Blog Post)
- **Không có API/JPQL đếm ở backend** — 3 số liệu "Tổng bài viết / Đã xuất bản / Bản nháp" tính **hoàn toàn phía Frontend** bằng `Array.filter` trên danh sách đã tải về (`getAllForManager()`):
```js
const total = blogs.length
const publishedCount = blogs.filter(b => b.status === 'PUBLISHED').length
const draftCount = blogs.filter(b => b.status === 'DRAFT').length
```
- Nhược điểm: nếu số bài blog lớn và có phân trang, con số này chỉ đúng với trang dữ liệu hiện đang tải, không phải tổng toàn hệ thống (cần kiểm tra `getAllForManager` có phân trang hay tải hết 1 lần — theo khảo sát hiện `getAllForManager` tải toàn bộ danh sách một lần nên số liệu FE là chính xác trên toàn bộ dữ liệu, nhưng logic tính vẫn nằm ở FE chứ không phải BE).

### 6.4 `ManageDoctorsPage.jsx` (Manage Doctor Profile)
- Không có bất kỳ số liệu thống kê nào (không stat card, không JPQL COUNT liên quan Doctor trong `DoctorRepository` — chỉ có `findByStatus`, `findByEmail`, `findByUserId`, `existsByUserId`, `existsByLicenseNumber`).

### 6.5 `NotificationBell.jsx` (UC-09 — badge số chưa đọc)
Đây là số liệu "thống kê" thực sự được tính bằng SQL đúng nghĩa (COUNT có điều kiện), đáng đưa vào phần trình bày minh hoạ "cách tính từ backend":

```java
// NotificationRepository.java
@Query("""
        SELECT COUNT(n) FROM Notification n
        WHERE (n.targetUserId = :userId OR n.targetRole = :role) AND n.isRead = false
        """)
long countUnreadForRecipient(@Param("userId") Long userId, @Param("role") String role);
```
Tương đương SQL Server thuần:
```sql
SELECT COUNT(*) FROM dbo.notifications
WHERE (target_user_id = @userId OR target_role = @role) AND is_read = 0;
```
Gọi từ `NotificationController.getUnreadCount()` → hiển thị số trên chuông trong `NotificationBell.jsx` (poll mỗi 30 giây).

**Tóm lại — điểm mấu chốt cần nhớ khi trình bày:** trong 3 luồng được khảo sát, **chỉ có 2 số liệu thực sự được backend tính bằng SQL/JPQL COUNT** (audit log total qua `countQuery`, và notification unread-count qua `countUnreadForRecipient`); các số còn lại hoặc là **hardcode tĩnh** (3/4 card ở AdminDashboardPage) hoặc **tính client-side bằng `Array.filter`** (stat card blog). Đây gần như chắc chắn là câu hỏi giảng viên sẽ hỏi ("con số này tính thế nào, SQL nào") — nên chuẩn bị trả lời trung thực theo đúng bảng trên thay vì suy diễn có sẵn logic BE.

---

## 7. Checklist comment hàm

Ký hiệu: ✅ Có | ⚠️ Sơ sài/chỉ `@Override` | ❌ Không có

| Lớp | File | Hàm | Trạng thái |
|---|---|---|---|
| Controller | `AuthController.java` | toàn bộ 12 endpoint (`register`→`adminUnlockUser`) | ✅ |
| Service | `AuthServiceImpl.java` | `register, login, loginWithGoogle, staffLogin, staffVerifyOtp, demoLogin, forgotPassword, resetPassword, changePassword, verifyChangePasswordOtp, adminUnlockUser` | ✅ |
| Controller | `UserController.java` | `getProfile, updateProfile, unsubscribe` | ✅ |
| Service | `UserServiceImpl.java` | `getProfile, updateProfile, findLatestExamConclusion` | ✅ |
| Controller | `BlogController.java` | `getAllBlogs, getAllCategories, getBlogById, getAllForManager, createBlog, updateBlog, deleteBlog` | ✅ (deleteBlog: có nhưng không nói rõ cứng/mềm) |
| Service | `BlogServiceImpl.java` | `getAllPublishedBlogs, getBlogById, getAllCategories, getAllForManager` | ✅ |
| Service | `BlogServiceImpl.java` | `createBlog, updateBlog, deleteBlog` | ⚠️ (chỉ `@Override`, thiếu Javadoc riêng) |
| Controller | `DoctorController.java` | `getDoctorById, updateAvatar, updateProfile, updateFeatured` | ✅ |
| Controller | `DoctorController.java` | `getAllDoctors`, `toResponse` (mapper) | ❌ |
| Controller | `AdminController.java` | toàn bộ endpoint UC-55/56/57 | ✅ |
| Service | `AdminUserServiceImpl.java` | `createUser, updateUser, activateUser, deactivateUser, unlockUser, resetPassword, softDeleteUser, validateRoleSpecificFields, createProfileForRole` | ✅ |
| Service | `SystemConfigServiceImpl.java` | `getClinicInfo, updateClinicInfo, getRolesPermissions` | ⚠️/❌ |
| Service | `NotificationTemplateServiceImpl.java` | `create, update, deactivate, validateChannel` | ⚠️ (chỉ `@Override`) |
| Service | `AuditLogServiceImpl.java` | `log, search, getById, exportCsv` | ✅ (Javadoc ở interface) |
| Security | `JwtUtil.java`, `JwtAuthFilter.java` | toàn bộ method | ✅ |
| Frontend | `axiosClient.js`, `ProtectedRoute.jsx` | toàn bộ | ✅ |
| Frontend | `ManageBlogPage.jsx`, `ManageDoctorsPage.jsx`, `UserManagementPage.jsx`, `SystemConfigPage.jsx`, `AuditLogPage.jsx` | các hàm xử lý form | phần lớn ✅ (comment mô tả nghiệp vụ ở đầu file), nhưng handler nội bộ (`handleSave`, `handleDelete`...) thường không có comment riêng — chấp nhận được vì tên hàm đã tự giải thích |

---

## 8. Các điểm lệch giữa SRS/BR và code thực tế

Phần này liệt kê các gap cụ thể — rất nên nắm để trả lời tốt khi giảng viên hỏi xoáy "code có đúng BR không".

1. **BR-01 (Password Policy) không được enforce đầy đủ ở bất kỳ đâu.** Không có `@Pattern` nào yêu cầu hoa/thường/số cho mật khẩu, ở cả 3 luồng tạo/đổi mật khẩu (Register, Reset, Change). Độ dài tối thiểu còn không nhất quán: 6 ký tự (Register, Reset) vs 8 ký tự (Change Password — nơi duy nhất khớp BR-01 về độ dài). `BCryptPasswordEncoder()` dùng cost mặc định (10), chưa cấu hình `≥ 12` như BR-01 yêu cầu (`SecurityConfig.java:27-30`).
2. **BR-02 (Account Locking) áp dụng khác nhau giữa Patient và Staff**, điều SRS không nói rõ: Patient tự mở khoá sau đúng 30 phút; Staff bị khoá **vô thời hạn** tới khi Admin unlock thủ công (`lockUntil=null` cho staff).
3. **UC-05 Logout không có API backend** — xử lý hoàn toàn phía client (xoá `localStorage`). JWT đã cấp vẫn hợp lệ tới khi hết hạn tự nhiên nếu bị lộ trước khi logout.
4. **UC-07 Change Password:** UI tuyên bố "đăng xuất mọi thiết bị khác" nhưng backend không tăng `tokenVersion` khi đổi mật khẩu — tuyên bố không khớp hành vi thật.
5. **UC-09:** hạ tầng WebSocket (STOMP) đã có sẵn nhưng `NotificationBell` không dùng, chỉ polling 30 giây; `useNotification.js` và `notificationSlice.js` (Redux) là code chết (stub rỗng).
6. **UC-10 (ECMS-Bot AI Chatbot) chưa được triển khai.** Đừng nhầm với tính năng live-chat người thật (gắn nhãn UC-22 trong code) khi trình bày — nếu giảng viên hỏi trực tiếp UC-10, câu trả lời trung thực là "chưa có, hệ thống hiện chỉ có live-chat với Lễ tân".
7. **BR-09 bị vi phạm rõ ràng ở Manage Blog Post:** `deleteBlog()` gọi `blogRepository.deleteById()` — hard delete thật sự, dù entity có sẵn field `status` (ARCHIVED) đáng lẽ dùng để soft-delete.
8. **Manage Doctor Profile chưa có cơ chế deactivate nào** (kể cả soft) — field `Doctor.status` tồn tại nhưng "chết" (không có endpoint nào đổi giá trị khác "ACTIVE"); không đồng bộ với việc Admin deactivate tài khoản User tương ứng.
9. **UC-56 hẹp hơn SRS mô tả:** Service catalogue & Medicine catalogue thực chất do Clinic Manager quản lý, không phải Admin — SRS gán nhầm phạm vi.
10. **UC-57 chưa tích hợp đầy đủ:** login thường/logout, truy cập EMR, tạo prescription, giao dịch thanh toán **không được ghi audit log** — chỉ 8 domain cụ thể (quản lý user, config, care session, discount, payroll, demo-login) thực sự gọi `auditLogService.log()`.
11. **Dashboard Admin phần lớn là số cứng** (3/4 stat card hardcode), và card duy nhất "động" bị gắn nhãn sai ("hôm nay" nhưng thực chất là tổng toàn thời gian) — cần nêu rõ nếu bị hỏi "con số này lấy từ đâu".

---

*Tài liệu được tổng hợp từ khảo sát trực tiếp mã nguồn (Read/Grep/Glob) kết hợp đối chiếu `EYES_CLINIC_PROJECT_INSTRUCTIONS.md` (SRS). Số dòng file (`file:dòng`) có thể lệch vài dòng nếu code được chỉnh sửa sau thời điểm khảo sát (2026-07-28) — khi trình bày nên mở file thật để xác nhận trước khi trích dẫn số dòng chính xác.*
