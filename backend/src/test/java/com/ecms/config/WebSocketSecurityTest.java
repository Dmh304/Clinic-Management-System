package com.ecms.config;

import com.ecms.security.JwtAuthenticator;
import com.ecms.security.OwnershipGuard;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WebSocketSecurityTest {

    private final JwtAuthenticator jwt = mock(JwtAuthenticator.class);
    private final OwnershipGuard ownership = mock(OwnershipGuard.class);
    private final WebSocketConfig config = new WebSocketConfig(jwt, ownership);

    private final Authentication patient = as("PATIENT");
    private final Authentication receptionist = as("RECEPTIONIST");

    @Test
    void connectNeedsValidToken() {
        when(jwt.authenticate(any())).thenReturn(Optional.empty());
        denied(frame(StompCommand.CONNECT, null, null));
    }

    @Test
    void patientHearsOnlyOwnChat() {
        when(ownership.chatSession(1L, patient)).thenReturn(true);
        allowed(frame(StompCommand.SUBSCRIBE, "/topic/chat/1", patient));
        denied(frame(StompCommand.SUBSCRIBE, "/topic/chat/2", patient));
        denied(frame(StompCommand.SUBSCRIBE, "/topic/chat/sessions", patient));
        denied(frame(StompCommand.SUBSCRIBE, "/topic/chat/*", patient));
        denied(frame(StompCommand.SUBSCRIBE, "/topic/chat/1", null));
    }

    @Test
    void receptionistHearsAllChats() {
        allowed(frame(StompCommand.SUBSCRIBE, "/topic/chat/sessions", receptionist));
        allowed(frame(StompCommand.SUBSCRIBE, "/topic/chat/2", receptionist));
        denied(frame(StompCommand.SUBSCRIBE, "/topic/chat/1", as("DOCTOR")));
    }

    @Test
    void clientCannotPublishDirectlyToTopic() {
        allowed(frame(StompCommand.SEND, "/app/chat.sendMessage", patient));
        denied(frame(StompCommand.SEND, "/topic/chat/1", patient));
        denied(frame(StompCommand.SEND, "/app/chat.sendMessage", null));
    }

    private void allowed(StompHeaderAccessor frame) {
        assertDoesNotThrow(() -> config.authorize(frame));
    }

    private void denied(StompHeaderAccessor frame) {
        assertThrows(AccessDeniedException.class, () -> config.authorize(frame));
    }

    private static StompHeaderAccessor frame(StompCommand command, String destination, Authentication user) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setDestination(destination);
        accessor.setUser(user);
        return accessor;
    }

    private static Authentication as(String role) {
        return new UsernamePasswordAuthenticationToken(role, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }
}
