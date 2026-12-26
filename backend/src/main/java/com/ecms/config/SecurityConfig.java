package com.ecms.config;

import com.ecms.security.JwtAuthFilter;
import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.config.Customizer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity // bắt buộc để @PreAuthorize trên controller có tác dụng
@RequiredArgsConstructor
public class SecurityConfig {

        private final JwtAuthFilter jwtAuthFilter;

        @Bean
        public PasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder(12); // BR-01: cost >= 12, hash cũ vẫn đăng nhập được
        }

        @Bean
        public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
                return config.getAuthenticationManager();
        }

        // Spring Security lấy matcher khớp ĐẦU TIÊN: trong mỗi nhóm, rule cụ thể đứng trước wildcard.
        // Endpoint mới chưa khai báo ở đây sẽ bị chặn (denyAll) thay vì mở cho mọi tài khoản.
        @Bean
        public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                http
                        .cors(Customizer.withDefaults())
                        .csrf(csrf -> csrf.disable())
                        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                        // Token thiếu/sai/hết hạn → 401 (frontend xoá session và về /login); sai quyền → 403.
                        .exceptionHandling(handling -> handling
                                .authenticationEntryPoint((request, response, ex) -> response
                                        .sendError(HttpStatus.UNAUTHORIZED.value()))
                                .accessDeniedHandler((request, response, ex) -> response
                                        .sendError(HttpStatus.FORBIDDEN.value())))
                        .authorizeHttpRequests(auth -> auth
                        // Trang /error nội bộ, để 401/403/404 giữ đúng mã lỗi.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()

                        // ── Auth
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/login",
                                "/api/v1/auth/register",
                                "/api/v1/auth/google",
                                "/api/v1/auth/resend-verification",
                                "/api/v1/auth/staff/login",
                                "/api/v1/auth/staff/verify-otp",
                                "/api/v1/auth/demo/login",
                                "/api/v1/auth/forgot-password",
                                "/api/v1/auth/reset-password")
                                .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/verify-email")
                                .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/admin/unlock-user")
                                .hasRole("ADMIN")
                        .requestMatchers("/api/v1/auth/change-password/**")
                                .authenticated()

                        // ── Hồ sơ cá nhân, thông báo (vai trò nhận thông báo suy ra từ tài khoản)
                        .requestMatchers(HttpMethod.GET, "/api/v1/users/unsubscribe")
                                .permitAll()
                        .requestMatchers("/api/v1/users/me")
                                .authenticated()
                        .requestMatchers("/api/v1/notifications/**")
                                .authenticated()

                        // ── Swagger, ảnh công khai, WebSocket
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                                .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/uploads/**")
                                .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/files/upload")
                                .hasAnyRole("MANAGER", "ADMIN")
                        // Chỉ mở bước handshake: token được kiểm tra ở WebSocketConfig khi CONNECT.
                        .requestMatchers("/ws/**")
                                .permitAll()

                        // ── Thanh toán (UC-22)
                        // Cổng SePay không có JWT; PaymentService xác thực bằng header "Authorization: Apikey ...".
                        .requestMatchers(HttpMethod.POST, "/api/v1/payments/webhook")
                                .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/payments/invoice/*/status")
                                .hasAnyRole("ADMIN", "RECEPTIONIST", "MANAGER", "PATIENT")
                        .requestMatchers("/api/v1/payments/reconciliation", "/api/v1/payments/transactions/**")
                                .hasAnyRole("ADMIN", "RECEPTIONIST", "MANAGER")

                        // ── Hóa đơn (UC-23, UC-24): bệnh nhân chỉ thao tác trên hóa đơn của mình (@ownership)
                        .requestMatchers(HttpMethod.GET, "/api/v1/invoices/my")
                                .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/invoices/{id:[0-9]+}", "/api/v1/invoices/*/pdf")
                                .hasAnyRole("PATIENT", "RECEPTIONIST", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/invoices/*/cancel")
                                .hasAnyRole("PATIENT", "RECEPTIONIST", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/invoices/*/send-email")
                                .hasAnyRole("PATIENT", "RECEPTIONIST", "MANAGER", "ADMIN")
                        .requestMatchers("/api/v1/invoices/**")
                                .hasAnyRole("RECEPTIONIST", "MANAGER", "ADMIN")

                        // ── Bác sĩ
                        .requestMatchers(HttpMethod.GET, "/api/v1/doctors", "/api/v1/doctors/*")
                                .permitAll()
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/doctors/**")
                                .hasAnyRole("MANAGER", "ADMIN")

                        // ── Dịch vụ
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/services",
                                "/api/v1/services/categories",
                                "/api/v1/services/{id:[0-9]+}")
                                .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/services/lab-tests")
                                .authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/services/my-registrations")
                                .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.POST, "/api/v1/services/register")
                                .hasAnyRole("PATIENT", "RECEPTIONIST")
                        .requestMatchers(HttpMethod.POST, "/api/v1/services/register-and-book")
                                .hasRole("PATIENT")
                        .requestMatchers("/api/v1/services/registrations/**")
                                .hasAnyRole("RECEPTIONIST", "ADMIN")
                        .requestMatchers("/api/v1/services/packages/**")
                                .hasAnyRole("MANAGER", "ADMIN")

                        // ── Lịch hẹn: rule cụ thể trước, wildcard sau
                        .requestMatchers(HttpMethod.GET, "/api/v1/appointments/available-slots")
                                .hasAnyRole("PATIENT", "ADMIN", "RECEPTIONIST", "DOCTOR", "MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/appointments/my")
                                .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.POST, "/api/v1/appointments/book")
                                .hasAnyRole("PATIENT", "ADMIN", "RECEPTIONIST")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/appointments/*/cancel",
                                "/api/v1/appointments/*/reschedule")
                                .hasAnyRole("PATIENT", "RECEPTIONIST", "ADMIN", "MANAGER")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/appointments/*/reassign",
                                "/api/v1/appointments/*/notes")
                                .hasAnyRole("RECEPTIONIST", "ADMIN", "MANAGER")
                        .requestMatchers("/api/v1/appointments/**")
                                .hasAnyRole("ADMIN", "DOCTOR", "RECEPTIONIST", "MANAGER")

                        // ── Bệnh án: bệnh nhân dùng /emr/history và /emr/{id} (controller kiểm tra chủ sở hữu)
                        .requestMatchers(HttpMethod.POST, "/api/v1/emr")
                                .hasRole("DOCTOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/emr/history")
                                .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/emr/appointment/*")
                                .hasAnyRole("DOCTOR", "RECEPTIONIST", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/emr/{id:[0-9]+}")
                                .hasAnyRole("DOCTOR", "PATIENT", "ADMIN")
                        .requestMatchers("/api/v1/emr/**")
                                .hasAnyRole("DOCTOR", "ADMIN")

                        // ── Đơn thuốc
                        .requestMatchers(HttpMethod.POST, "/api/v1/prescriptions")
                                .hasRole("DOCTOR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/prescriptions/*")
                                .hasRole("DOCTOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/prescriptions/*")
                                .hasRole("DOCTOR")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/prescriptions/*/dispense",
                                "/api/v1/prescriptions/*/skip")
                                .hasRole("PHARMACIST")
                        .requestMatchers(HttpMethod.GET, "/api/v1/prescriptions/pending", "/api/v1/prescriptions/all")
                                .hasRole("PHARMACIST")
                        .requestMatchers(HttpMethod.GET, "/api/v1/prescriptions/patient/*")
                                .hasAnyRole("PATIENT", "DOCTOR", "PHARMACIST", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/prescriptions/*/pdf")
                                .hasAnyRole("PATIENT", "DOCTOR", "PHARMACIST", "RECEPTIONIST", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/medicines")
                                .hasAnyRole("DOCTOR", "PHARMACIST", "RECEPTIONIST", "MANAGER", "ADMIN")

                        // ── Đơn kính và xưởng kính
                        .requestMatchers(HttpMethod.POST, "/api/v1/eyeglass-prescriptions")
                                .hasRole("DOCTOR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/eyeglass-prescriptions/*")
                                .hasRole("DOCTOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/eyeglass-prescriptions/*")
                                .hasRole("DOCTOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/eyeglass-prescriptions/patient/*")
                                .hasAnyRole("PATIENT", "DOCTOR", "PHARMACIST", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/eyeglass-prescriptions/{id:[0-9]+}")
                                .hasAnyRole("PATIENT", "DOCTOR", "RECEPTIONIST", "PHARMACIST", "LAB_TECHNICIAN", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/eyeglass-prescriptions/medical-record/*")
                                .hasAnyRole("DOCTOR", "RECEPTIONIST", "PHARMACIST", "LAB_TECHNICIAN", "MANAGER", "ADMIN")
                        .requestMatchers("/api/v1/eyeglass-prescriptions/**")
                                .hasAnyRole("RECEPTIONIST", "PHARMACIST", "LAB_TECHNICIAN", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/eyeglass-catalog/**")
                                .authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/eyeglass-orders")
                                .hasAnyRole("PATIENT", "RECEPTIONIST", "ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/eyeglass-orders/{id:[0-9]+}",
                                "/api/v1/eyeglass-orders/patient/*")
                                .hasAnyRole("PATIENT", "RECEPTIONIST", "PHARMACIST", "LAB_TECHNICIAN", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/eyeglass-orders/{id:[0-9]+}")
                                .hasAnyRole("RECEPTIONIST", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/eyeglass-orders/*/start-fabrication",
                                "/api/v1/eyeglass-orders/*/complete-fabrication")
                                .hasAnyRole("LAB_TECHNICIAN", "ADMIN")
                        .requestMatchers("/api/v1/eyeglass-orders/**")
                                .hasAnyRole("RECEPTIONIST", "PHARMACIST", "LAB_TECHNICIAN", "MANAGER", "ADMIN")

                        // ── Xét nghiệm
                        .requestMatchers(HttpMethod.GET, "/api/v1/lab/technicians")
                                .hasAnyRole("DOCTOR", "ADMIN", "MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/lab/patient")
                                .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/lab/emr/*/patient")
                                .hasAnyRole("PATIENT", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/lab/*/results")
                                .hasAnyRole("DOCTOR", "LAB_TECHNICIAN", "PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/lab/queue")
                                .hasAnyRole("LAB_TECHNICIAN", "ADMIN")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/v1/lab/*/start",
                                "/api/v1/lab/*/result",
                                "/api/v1/lab/*/draft")
                                .hasAnyRole("LAB_TECHNICIAN", "ADMIN")
                        .requestMatchers("/api/v1/lab/**")
                                .hasAnyRole("DOCTOR", "ADMIN")

                        // ── Gói dịch vụ của bệnh nhân
                        .requestMatchers(HttpMethod.GET, "/api/v1/subscriptions/my")
                                .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/subscriptions/validate-discount")
                                .hasAnyRole("PATIENT", "RECEPTIONIST")
                        .requestMatchers(HttpMethod.POST, "/api/v1/subscriptions")
                                .hasAnyRole("PATIENT", "RECEPTIONIST", "MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/subscriptions/{id:[0-9]+}")
                                .hasAnyRole("PATIENT", "RECEPTIONIST", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/subscriptions/*/cancel",
                                "/api/v1/subscriptions/*/renew")
                                .hasAnyRole("PATIENT", "RECEPTIONIST", "MANAGER", "ADMIN")
                        .requestMatchers("/api/v1/subscriptions/**")
                                .hasAnyRole("RECEPTIONIST", "MANAGER", "ADMIN")

                        // ── Buổi chăm sóc
                        .requestMatchers(HttpMethod.POST, "/api/v1/care-sessions")
                                .hasAnyRole("PATIENT", "RECEPTIONIST")
                        .requestMatchers(HttpMethod.GET, "/api/v1/care-sessions/my")
                                .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/care-sessions/queue")
                                .hasRole("NURSE")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/care-sessions/*/start",
                                "/api/v1/care-sessions/*/complete")
                                .hasRole("NURSE")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/care-sessions/*/check-in",
                                "/api/v1/care-sessions/*/checkout")
                                .hasAnyRole("RECEPTIONIST", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/care-sessions/nurses")
                                .hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/care-sessions/*/assign-nurse")
                                .hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/care-sessions/auto-assign")
                                .hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/care-sessions/{id:[0-9]+}",
                                "/api/v1/care-sessions/subscription/*")
                                .hasAnyRole("PATIENT", "NURSE", "RECEPTIONIST", "MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/care-sessions/*/cancel")
                                .hasAnyRole("PATIENT", "NURSE", "RECEPTIONIST", "MANAGER", "ADMIN")
                        .requestMatchers("/api/v1/care-sessions/**")
                                .hasAnyRole("NURSE", "RECEPTIONIST", "MANAGER", "ADMIN")

                        // ── Chat hỗ trợ
                        .requestMatchers(HttpMethod.GET, "/api/v1/chat/sessions/my")
                                .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/chat/sessions/*/messages")
                                .hasAnyRole("PATIENT", "RECEPTIONIST")
                        .requestMatchers("/api/v1/chat/**")
                                .hasRole("RECEPTIONIST")

                        // ── Blog, khuyến mãi
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/blogs",
                                "/api/v1/blogs/categories",
                                "/api/v1/blogs/{id:[0-9]+}")
                                .permitAll()
                        .requestMatchers("/api/v1/blogs/**")
                                .hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/discount-campaigns/active",
                                "/api/v1/discount-campaigns/public",
                                "/api/v1/discount-campaigns/{id:[0-9]+}")
                                .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/discount-campaigns/**")
                                .hasAnyRole("MANAGER", "RECEPTIONIST", "ADMIN")
                        .requestMatchers("/api/v1/discount-campaigns/**")
                                .hasAnyRole("MANAGER", "ADMIN")

                        // ── Phòng, nhân sự, báo cáo, lương, quản trị
                        .requestMatchers("/api/v1/patients/**")
                                .hasAnyRole("ADMIN", "DOCTOR", "RECEPTIONIST", "MANAGER")
                        .requestMatchers("/api/v1/feedbacks/**")
                                .hasRole("PATIENT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/rooms/by-service/*")
                                .hasAnyRole("MANAGER", "RECEPTIONIST", "ADMIN")
                        .requestMatchers(
                                "/api/v1/rooms/**",
                                "/api/v1/room-roster/**",
                                "/api/v1/staffs/**",
                                "/api/v1/reports/**")
                                .hasAnyRole("MANAGER", "ADMIN")
                        // BR-17: chỉ Manager được duyệt lương, nên rule này phải đứng trước /payroll/**.
                        .requestMatchers(HttpMethod.POST, "/api/v1/payroll/periods/*/approve")
                                .hasRole("MANAGER")
                        .requestMatchers("/api/v1/payroll/**")
                                .hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers("/api/v1/admin/**")
                                .hasRole("ADMIN")

                        .anyRequest().denyAll());

                http.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
                return http.build();
        }
}
