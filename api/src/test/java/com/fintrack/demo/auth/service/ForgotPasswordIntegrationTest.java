package com.fintrack.demo.auth.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.fintrack.demo.auth.email.PasswordResetMailer;
import com.fintrack.demo.auth.repository.PasswordResetTokenRepository;
import com.fintrack.demo.auth.util.TokenUtil;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.repository.UserRepository;

/** Pedido de recuperação com o Postgres de verdade; só o envio do e-mail é simulado. */
@SpringBootTest
class ForgotPasswordIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @MockitoBean
    private PasswordResetMailer passwordResetMailer;

    private User user;

    @BeforeEach
    void setUp() {
        String cpf = "%011d".formatted(ThreadLocalRandom.current().nextLong(100_000_000_000L));
        User novo = new User();
        novo.setCpf(cpf);
        novo.setName("Teste de recuperação");
        novo.setEmail("forgot-" + cpf + "@example.com");
        novo.setPassword("hash-qualquer");
        user = userRepository.save(novo);
    }

    @AfterEach
    void tearDown() {
        userRepository.deleteById(user.getId());
    }

    @Test
    void aNewRequestInvalidatesThePreviousToken() {
        authService.generateForgotPasswordToken(user.getEmail());
        authService.generateForgotPasswordToken(user.getEmail());

        ArgumentCaptor<String> tokens = ArgumentCaptor.forClass(String.class);
        verify(passwordResetMailer, times(2)).send(eq(user.getEmail()), tokens.capture());

        assertFalse(isValid(tokens.getAllValues().get(0)));
        assertTrue(isValid(tokens.getAllValues().get(1)));
    }

    private boolean isValid(String token) {
        return passwordResetTokenRepository
                .findValidToken(TokenUtil.hashToken(token), OffsetDateTime.now())
                .isPresent();
    }
}
