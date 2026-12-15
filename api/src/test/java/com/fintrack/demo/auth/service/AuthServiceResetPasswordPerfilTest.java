package com.fintrack.demo.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.fintrack.demo.auth.email.PasswordResetMailer;
import com.fintrack.demo.auth.event.PasswordChangedEvent;
import com.fintrack.demo.auth.exception.AccountLockedException;
import com.fintrack.demo.auth.exception.InvalidPasswordException;
import com.fintrack.demo.shared.exception.ResourceNotFoundException;
import com.fintrack.demo.user.dto.UpdatePasswordByPerfilDTO;
import com.fintrack.demo.user.dto.UserResponseDTO;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.entity.UserType;
import com.fintrack.demo.user.repository.UserRepository;
import com.fintrack.demo.user.service.UserService;

/** AuthService.resetPasswordByPerfil: o que recusa e o que faz quando aceita. */
@ExtendWith(MockitoExtension.class)
class AuthServiceResetPasswordPerfilTest {

    private static final String EMAIL = "maria@example.com";
    private static final String CURRENT = "Senha@123";
    private static final String NEW = "OutraSenha@456";

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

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
                userRepository, userService, Clock.systemUTC(), passwordEncoder,
                passwordResetTokenService, passwordResetMailer, eventPublisher);
        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(EMAIL);
        user.setPassword(passwordEncoder.encode(CURRENT));
    }

    @Test
    void successRevokesTheSessionsBeforeSavingThePassword() {
        // a ordem importa: a revogação limpa o contexto do JPA e descartaria uma alteração pendente
        UserResponseDTO expected = new UserResponseDTO(user.getId(), "Maria", "52998224725", EMAIL, UserType.USER);
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        when(userService.resetPassword(user, NEW)).thenReturn(expected);

        assertEquals(expected, reset(CURRENT, NEW, NEW));

        InOrder order = inOrder(refreshTokenService, userService);
        order.verify(refreshTokenService).revokeTokensByUserId(user.getId());
        order.verify(userService).resetPassword(user, NEW);
        verify(eventPublisher).publishEvent(new PasswordChangedEvent(EMAIL));
    }

    @Test
    void wrongCurrentPasswordOnlyCountsTheAttempt() {
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));

        assertThrows(InvalidPasswordException.class, () -> reset("SenhaErrada@1", NEW, NEW));

        verify(userService).incrementFailedLoginAttempts(user);
        verifyNoMoreInteractions(userService);
        verifyNoInteractions(refreshTokenService, eventPublisher);
    }

    @Test
    void lockedAccountIsRefusedEvenWithTheRightPassword() {
        user.setLockoutUntil(OffsetDateTime.now().plusMinutes(5));
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));

        assertThrows(AccountLockedException.class, () -> reset(CURRENT, NEW, NEW));

        verifyNoInteractions(refreshTokenService, userService, eventPublisher);
    }

    @Test
    void newPasswordEqualToTheCurrentOneChangesNothing() {
        assertRejected("New password cannot be the same as the current password", CURRENT, CURRENT, CURRENT);
    }

    @Test
    void differentConfirmationChangesNothing() {
        assertRejected("New password and confirm password do not match", CURRENT, NEW, NEW + "x");
    }

    @Test
    void unknownUserIsNotFound() {
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> reset(CURRENT, NEW, NEW));

        verifyNoInteractions(refreshTokenService, userService, eventPublisher);
    }

    private void assertRejected(String message, String current, String newPassword, String confirm) {
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));

        InvalidPasswordException e = assertThrows(InvalidPasswordException.class,
                () -> reset(current, newPassword, confirm));

        assertEquals(message, e.getMessage());
        verifyNoInteractions(refreshTokenService, userService, eventPublisher);
    }

    private UserResponseDTO reset(String current, String newPassword, String confirm) {
        return authService.resetPasswordByPerfil(EMAIL, new UpdatePasswordByPerfilDTO(current, newPassword, confirm));
    }
}
