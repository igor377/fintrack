package com.fintrack.demo.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.repository.UserRepository;

/** Contagem de senhas erradas e bloqueio, com o relógio parado. */
@ExtendWith(MockitoExtension.class)
class UserServiceLockoutTest {

    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService userService;

    private User user;

    @BeforeEach
    void setUp() {
        userService = new UserService(Clock.fixed(NOW, ZoneOffset.UTC), userRepository, passwordEncoder);
        user = new User();
    }

    @Test
    void wrongPasswordIsCountedAndSaved() {
        userService.incrementFailedLoginAttempts(user);

        assertEquals(1, user.getFailedLoginAttempts());
        assertNull(user.getLockoutUntil());
        verify(userRepository).save(user);
    }

    @Test
    void fourthAttemptDoesNotLockYet() {
        user.setFailedLoginAttempts(3);

        userService.incrementFailedLoginAttempts(user);

        assertEquals(4, user.getFailedLoginAttempts());
        assertNull(user.getLockoutUntil());
    }

    @Test
    void fifthAttemptLocksForFifteenMinutesAndRestartsTheCount() {
        user.setFailedLoginAttempts(4);

        userService.incrementFailedLoginAttempts(user);

        assertEquals(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC).plusMinutes(15), user.getLockoutUntil());
        assertEquals(0, user.getFailedLoginAttempts());
        verify(userRepository).save(user);
    }

    @Test
    void resetClearsCountAndLock() {
        user.setFailedLoginAttempts(3);
        user.setLockoutUntil(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC));

        userService.resetFailedLoginAttempts(user);

        assertEquals(0, user.getFailedLoginAttempts());
        assertNull(user.getLockoutUntil());
        verify(userRepository).save(user);
    }
}
