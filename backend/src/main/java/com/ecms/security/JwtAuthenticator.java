package com.ecms.security;

import com.ecms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.util.Optional;

// Đổi header "Authorization: Bearer <jwt>" thành thông tin đăng nhập.
// Dùng chung cho REST (JwtAuthFilter) và WebSocket (WebSocketConfig) để hai nơi kiểm tra như nhau.
@Component
@RequiredArgsConstructor
public class JwtAuthenticator {

    private final JwtUtil jwtUtil;
    private final UserDetailsServiceImpl userDetailsService;
    private final UserRepository userRepository;

    public Optional<UsernamePasswordAuthenticationToken> authenticate(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return Optional.empty();
        }

        String token = authHeader.substring(7);
        if (!jwtUtil.isTokenValid(token)) {
            return Optional.empty();
        }

        String email = jwtUtil.extractEmail(token);
        if (email == null) {
            return Optional.empty();
        }

        // Token đã bị thu hồi nếu tokenVersion không khớp với tokenVersion hiện tại của user
        // (tăng khi admin deactivate tài khoản — UC-55, khi đặt lại hoặc đổi mật khẩu). JWT vốn
        // stateless nên đây là cách thực tế nhất để chặn token cũ mà không cần blacklist.
        boolean active = userRepository.findByEmail(email)
                .map(user -> user.getTokenVersion() == jwtUtil.extractTokenVersion(token))
                .orElse(false);
        if (!active) {
            return Optional.empty();
        }

        UserDetails userDetails = userDetailsService.loadUserByUsername(email);
        return Optional.of(new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities()));
    }
}
