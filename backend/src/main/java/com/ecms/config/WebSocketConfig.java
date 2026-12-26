package com.ecms.config;

import com.ecms.security.JwtAuthenticator;
import com.ecms.security.OwnershipGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final String CHAT_SESSION_LIST = "/topic/chat/sessions";
    private static final Pattern CHAT_SESSION = Pattern.compile("/topic/chat/(\\d{1,18})");

    private final JwtAuthenticator jwtAuthenticator;
    private final OwnershipGuard ownershipGuard;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic");
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(CorsConfig.ALLOWED_ORIGINS.toArray(String[]::new))
                .withSockJS();
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor != null) {
                    authorize(accessor);
                }
                return message;
            }
        });
    }

    // Bắt buộc có JWT hợp lệ khi CONNECT; chỉ được nghe đúng kênh chat mình có quyền.
    void authorize(StompHeaderAccessor accessor) {
        StompCommand command = accessor.getCommand();
        if (StompCommand.CONNECT.equals(command) || StompCommand.STOMP.equals(command)) {
            accessor.setUser(jwtAuthenticator.authenticate(accessor.getFirstNativeHeader("Authorization"))
                    .orElseThrow(() -> new AccessDeniedException("Token không hợp lệ hoặc đã hết hạn")));
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            if (!canSubscribe(accessor.getDestination(), accessor.getUser())) {
                throw new AccessDeniedException("Không có quyền nghe kênh này");
            }
        } else if (StompCommand.SEND.equals(command)) {
            // Client chỉ gửi qua /app/**; gửi thẳng vào /topic/** là giả mạo tin nhắn của server.
            String destination = accessor.getDestination();
            if (!(accessor.getUser() instanceof Authentication) || destination == null
                    || !destination.startsWith("/app/")) {
                throw new AccessDeniedException("Không có quyền gửi tới kênh này");
            }
        }
    }

    private boolean canSubscribe(String destination, java.security.Principal user) {
        if (destination == null || !(user instanceof Authentication auth)) {
            return false;
        }
        boolean receptionist = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_RECEPTIONIST".equals(a.getAuthority()));
        boolean patient = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_PATIENT".equals(a.getAuthority()));

        if (CHAT_SESSION_LIST.equals(destination)) {
            return receptionist;
        }
        Matcher session = CHAT_SESSION.matcher(destination);
        return session.matches()
                && (receptionist || (patient && ownershipGuard.chatSession(Long.valueOf(session.group(1)), auth)));
    }
}
