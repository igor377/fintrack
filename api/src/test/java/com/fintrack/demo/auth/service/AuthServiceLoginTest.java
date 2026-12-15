package com.fintrack.demo.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.fintrack.demo.auth.dto.LoginDTO;
import com.fintrack.demo.auth.dto.LoginResponseDTO;
import com.fintrack.demo.auth.email.PasswordResetMailer;
import com.fintrack.demo.auth.exception.AccountLockedException;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.repository.UserRepository;
import com.fintrack.demo.user.service.UserService;

/** AuthService.login: quando conta, zera ou recusa a tentativa. */
@ExtendWith(MockitoExtension.class)
class AuthServiceLoginTest {

    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");
    private static final String EMAIL = "maria@example.com";
    private static final LoginDTO LOGIN = new LoginDTO(EMAIL, "Senha@123");

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private AccessTokenService accessTokenService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserService userService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private PasswordResetTokenService passwordResetTokenService;

    @Mock
    private PasswordResetMailer passwordResetMailer;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private AuthService authService;

    private User user;

    @BeforeEach
    void setUp() {
        authService = new AuthService(authenticationManager, accessTokenService, refreshTokenService,
                userRepository, userService, Clock.fixed(NOW, ZoneOffset.UTC), passwordEncoder,
                passwordResetTokenService, passwordResetMailer, eventPublisher);
        user = new User();
        user.setName("Maria Silva");
        user.setEmail(EMAIL);
    }

    @Test
    void successIssuesTokensForTheEmailAndResetsTheCount() {
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        when(accessTokenService.generateToken(EMAIL, "USER")).thenReturn("access");
        when(refreshTokenService.generateRefreshToken(user)).thenReturn("refresh");

        LoginResponseDTO response = authService.login(LOGIN);

        assertEquals(new LoginResponseDTO("access", "refresh"), response);
        verify(userService).resetFailedLoginAttempts(user);
    }

    @Test
    void wrongPasswordIsCountedAndRethrown() {
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThrows(BadCredentialsException.class, () -> authService.login(LOGIN));

        verify(userService).incrementFailedLoginAttempts(user);
        verify(userService, never()).resetFailedLoginAttempts(any());
        verifyNoInteractions(accessTokenService, refreshTokenService);
    }

    @Test
    void unknownEmailFailsLikeAWrongPassword() {
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.empty());
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThrows(BadCredentialsException.class, () -> authService.login(LOGIN));

        verifyNoInteractions(userService, accessTokenService, refreshTokenService);
    }

    @Test
    void lockedAccountDoesNotEvenCheckThePassword() {
        user.setLockoutUntil(now().plusSeconds(1));
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));

        assertThrows(AccountLockedException.class, () -> authService.login(LOGIN));

        verifyNoInteractions(authenticationManager, userService, accessTokenService, refreshTokenService);
    }

    @Test
    void lockEndsExactlyAtLockoutUntil() {
        user.setLockoutUntil(now());
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));

        authService.login(LOGIN);

        verify(userService).resetFailedLoginAttempts(user);
    }

    private OffsetDateTime now() {
        return OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC);
    }
}
