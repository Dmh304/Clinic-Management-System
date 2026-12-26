// Mạnh Hùng - HE200743
// Bộ lọc Spring Security chạy một lần mỗi request để xác thực JWT.
// Đọc token từ header Authorization, kiểm tra hợp lệ, nạp thông tin người dùng vào SecurityContext
// để các controller sau có thể lấy thông tin xác thực qua Authentication object.
package com.ecms.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtAuthenticator jwtAuthenticator;

    // Trích xuất JWT từ header, xác thực và nạp thông tin người dùng vào SecurityContext nếu hợp lệ
    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            jwtAuthenticator.authenticate(request.getHeader("Authorization")).ifPresent(auth -> {
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);
            });
        }

        chain.doFilter(request, response);
    }
}
