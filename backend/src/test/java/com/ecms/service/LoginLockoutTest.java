package com.ecms.service;

import com.ecms.dto.request.LoginRequest;
import com.ecms.dto.request.ResetPasswordRequest;
import com.ecms.dto.request.StaffLoginRequest;
import com.ecms.entity.AuthProvider;
import com.ecms.entity.Role;
import com.ecms.entity.User;
import com.ecms.entity.UserStatus;
import com.ecms.entity.VerificationToken;
import com.ecms.entity.VerificationTokenType;
import com.ecms.exception.UnauthorizedException;
import com.ecms.repository.DoctorRepository;
import com.ecms.repository.PatientRepository;
import com.ecms.repository.RoleRepository;
import com.ecms.repository.UserRepository;
import com.ecms.repository.VerificationTokenRepository;
import com.ecms.security.JwtUtil;
import com.ecms.service.impl.AuthServiceImpl;
import com.ecms.service.impl.VerificationTokenServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Số lần đăng nhập sai và việc hủy OTP phải được COMMIT dù hàm kết thúc bằng exception. */
class LoginLockoutTest {

    private final RecordingTxManager tx = new RecordingTxManager();
    private final UserRepository users = mock(UserRepository.class);
    private final VerificationTokenRepository tokens = mock(VerificationTokenRepository.class);
    private final VerificationTokenService tokenService = mock(VerificationTokenService.class);
    private final User user = User.builder()
            .id(1L).email("a@ecms.test").role(Role.builder().name("PATIENT").build())
            .passwordHash(new BCryptPasswordEncoder(4).encode("Dung1234"))
            .authProvider(AuthProvider.LOCAL).status(UserStatus.ACTIVE).build();
    private AuthService auth;

    @BeforeEach
    void setUp() {
        when(users.findByEmail("a@ecms.test")).thenReturn(Optional.of(user));
        auth = transactional(AuthService.class, new AuthServiceImpl(users, mock(RoleRepository.class),
                mock(DoctorRepository.class), mock(PatientRepository.class), new BCryptPasswordEncoder(4),
                mock(JwtUtil.class), mock(EmailService.class), tokenService, mock(AuditLogService.class)));
    }

    @Test
    void fiveWrongPasswordsLockTheAccountAndAreCommitted() {
        for (int i = 0; i < 5; i++) {
            assertThrows(UnauthorizedException.class, () -> auth.login(login("sai")));
        }
        assertEquals(5, tx.commits);
        assertEquals(0, tx.rollbacks);
        assertEquals(UserStatus.LOCKED, user.getStatus());
        assertThrows(UnauthorizedException.class, () -> auth.login(login("Dung1234")));
    }

    @Test
    void resetPasswordUnlocksPatientAndRevokesOldTokens() {
        user.setStatus(UserStatus.LOCKED);
        int oldVersion = user.getTokenVersion();
        when(tokenService.consumePasswordResetToken("t")).thenReturn(user);

        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setToken("t");
        request.setNewPassword("Moi12345");
        request.setConfirmPassword("Moi12345");
        auth.resetPassword(request);

        assertEquals(UserStatus.ACTIVE, user.getStatus());
        assertNull(user.getLockUntil());
        assertEquals(oldVersion + 1, user.getTokenVersion());
    }

    @Test
    void demoLoginIsOffByDefault() {
        user.setIsVirtual(true);
        user.setRole(Role.builder().name("ADMIN").build());
        StaffLoginRequest request = new StaffLoginRequest();
        request.setEmail("a@ecms.test");
        request.setPassword("Dung1234");
        assertThrows(UnauthorizedException.class, () -> auth.demoLogin(request, "127.0.0.1"));
    }

    @Test
    void fifthWrongOtpInvalidatesTheCodeAndIsCommitted() {
        VerificationToken otp = VerificationToken.builder().tokenHash("x").user(user)
                .createdAt(java.time.LocalDateTime.now())
                .expiresAt(java.time.LocalDateTime.now().plusMinutes(5)).build();
        when(tokens.findByUser_IdAndTypeAndUsedFalse(1L, VerificationTokenType.LOGIN_OTP)).thenReturn(List.of(otp));
        VerificationTokenService real = transactional(VerificationTokenService.class,
                new VerificationTokenServiceImpl(tokens));

        for (int i = 0; i < 4; i++) {
            assertThrows(IllegalArgumentException.class,
                    () -> real.consumeOtp(user, "000000", VerificationTokenType.LOGIN_OTP));
        }
        tx.commits = 0;
        assertThrows(UnauthorizedException.class,
                () -> real.consumeOtp(user, "000000", VerificationTokenType.LOGIN_OTP));
        assertEquals(1, tx.commits);
    }

    private static LoginRequest login(String password) {
        LoginRequest request = new LoginRequest();
        request.setEmail("a@ecms.test");
        request.setPassword(password);
        return request;
    }

    // Bọc service bằng đúng cơ chế @Transactional của Spring, không cần database.
    private <T> T transactional(Class<T> type, T target) {
        ProxyFactory factory = new ProxyFactory(type, new org.springframework.aop.target.SingletonTargetSource(target));
        factory.addAdvice(new TransactionInterceptor((org.springframework.transaction.TransactionManager) tx,
                new AnnotationTransactionAttributeSource()));
        return type.cast(factory.getProxy());
    }

    private static class RecordingTxManager extends AbstractPlatformTransactionManager {
        int commits;
        int rollbacks;

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            commits++;
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            rollbacks++;
        }
    }
}
