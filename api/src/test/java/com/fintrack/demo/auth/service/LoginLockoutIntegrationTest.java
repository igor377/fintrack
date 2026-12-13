package com.fintrack.demo.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.fintrack.demo.auth.dto.LoginDTO;
import com.fintrack.demo.auth.exception.AccountLockedException;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.repository.UserRepository;

/**
 * Bloqueio com o Postgres de verdade: o que os mocks não mostram (commit apesar da exceção
 * e tentativas simultâneas). Sem @Transactional, para cada login abrir a própria transação.
 */
@SpringBootTest
class LoginLockoutIntegrationTest {

    private static final String PASSWORD = "Senha@123";

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User user;

    @BeforeEach
    void setUp() {
        String cpf = "%011d".formatted(ThreadLocalRandom.current().nextLong(100_000_000_000L));
        User novo = new User();
        novo.setCpf(cpf);
        novo.setName("Teste de bloqueio");
        novo.setEmail("lockout-" + cpf + "@example.com");
        novo.setPassword(passwordEncoder.encode(PASSWORD));
        user = userRepository.save(novo);
    }

    @AfterEach
    void tearDown() {
        userRepository.deleteById(user.getId());
    }

    @Test
    void failedAttemptSurvivesTheException() {
        assertThrows(BadCredentialsException.class, () -> login("SenhaErrada@1"));

        assertEquals(1, reload().getFailedLoginAttempts());
    }

    @Test
    void successfulLoginClearsTheStoredCount() {
        assertThrows(BadCredentialsException.class, () -> login("SenhaErrada@1"));

        login(PASSWORD);

        assertEquals(0, reload().getFailedLoginAttempts());
    }

    @Test
    void parallelAttemptsCannotPassTheLimit() throws Exception {
        Callable<Class<?>> attempt = () -> {
            try {
                login("SenhaErrada@1");
                return Void.class;
            } catch (RuntimeException e) {
                return e.getClass();
            }
        };

        List<Class<?>> results;
        try (var executor = Executors.newFixedThreadPool(10)) {
            results = executor.invokeAll(Collections.nCopies(10, attempt)).stream()
                    .<Class<?>>map(future -> future.resultNow())
                    .toList();
        }

        assertEquals(5, Collections.frequency(results, BadCredentialsException.class));
        assertEquals(5, Collections.frequency(results, AccountLockedException.class));
        assertNotNull(reload().getLockoutUntil());
    }

    private void login(String password) {
        authService.login(new LoginDTO(user.getEmail(), password));
    }

    private User reload() {
        return userRepository.findById(user.getId()).orElseThrow();
    }
}
