package com.fintrack.demo.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.fintrack.demo.auth.dto.LoginDTO;
import com.fintrack.demo.auth.dto.UpdatePasswordByEmailDTO;
import com.fintrack.demo.auth.email.PasswordResetMailer;
import com.fintrack.demo.auth.exception.InvalidResetTokenException;
import com.fintrack.demo.shared.email.EmailSender;
import com.fintrack.demo.shared.exception.UnauthorizedException;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.repository.UserRepository;

/**
 * Redefinição pelo link com o Postgres de verdade: lock, usuário carregado junto e token
 * consumido. Sem @Transactional, para cada chamada abrir a própria transação.
 */
@SpringBootTest
class ResetPasswordByTokenIntegrationTest {

    private static final String CURRENT = "Senha@123";
    private static final String NEW = "OutraSenha@456";

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private PasswordResetMailer passwordResetMailer;

    @MockitoBean
    private EmailSender emailSender;

    private User user;

    @BeforeEach
    void setUp() {
        String cpf = "%011d".formatted(ThreadLocalRandom.current().nextLong(100_000_000_000L));
        User novo = new User();
        novo.setCpf(cpf);
        novo.setName("Teste de redefinição");
        novo.setEmail("reset-" + cpf + "@example.com");
        novo.setPassword(passwordEncoder.encode(CURRENT));
        user = userRepository.save(novo);
    }

    @AfterEach
    void tearDown() {
        userRepository.deleteById(user.getId());
    }

    @Test
    void changesThePasswordAndEndsTheSessions() {
        String session = login(CURRENT);

        reset(requestToken());

        assertThrows(BadCredentialsException.class, () -> login(CURRENT));
        assertThrows(UnauthorizedException.class, () -> authService.refreshToken(session));
        login(NEW);
    }

    @Test
    void theLinkWorksOnlyOnce() {
        String token = requestToken();
        reset(token);

        assertThrows(InvalidResetTokenException.class, () -> reset(token));
    }

    @Test
    void unlocksTheAccount() {
        for (int i = 0; i < 5; i++) {
            assertThrows(BadCredentialsException.class, () -> login("SenhaErrada@1"));
        }

        reset(requestToken());

        login(NEW);
    }

    @Test
    void simultaneousRequestsUseTheLinkOnlyOnce() throws Exception {
        String token = requestToken();
        Callable<Class<?>> attempt = () -> {
            try {
                reset(token);
                return Void.class;
            } catch (RuntimeException e) {
                return e.getClass();
            }
        };

        List<Class<?>> results;
        try (var executor = Executors.newFixedThreadPool(5)) {
            results = executor.invokeAll(Collections.nCopies(5, attempt)).stream()
                    .<Class<?>>map(future -> future.resultNow())
                    .toList();
        }

        assertEquals(1, Collections.frequency(results, Void.class));
        assertEquals(4, Collections.frequency(results, InvalidResetTokenException.class));
    }

    @Test
    void warnsByEmailAfterTheChange() {
        reset(requestToken());

        verify(emailSender).send(eq(user.getEmail()), eq("Sua senha foi alterada"), anyString(), anyString());
    }

    @Test
    void rejectedChangeSendsNoWarning() {
        assertThrows(InvalidResetTokenException.class, () -> reset("token-inventado"));

        verifyNoInteractions(emailSender);
    }

    private String requestToken() {
        authService.generateForgotPasswordToken(user.getEmail());

        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(passwordResetMailer).send(eq(user.getEmail()), token.capture());
        return token.getValue();
    }

    private void reset(String token) {
        authService.resetPasswordByToken(new UpdatePasswordByEmailDTO(token, NEW, NEW));
    }

    private String login(String password) {
        return authService.login(new LoginDTO(user.getEmail(), password)).refreshToken();
    }
}
