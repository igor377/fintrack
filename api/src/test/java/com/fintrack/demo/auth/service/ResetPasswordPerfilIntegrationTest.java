package com.fintrack.demo.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
import com.fintrack.demo.auth.exception.InvalidPasswordException;
import com.fintrack.demo.shared.exception.UnauthorizedException;
import com.fintrack.demo.user.dto.UpdatePasswordByPerfilDTO;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.repository.UserRepository;

/**
 * Troca de senha com o Postgres de verdade: a senha é gravada mesmo com a revogação em massa
 * limpando o contexto do JPA. Sem @Transactional, para cada chamada abrir a própria transação.
 */
@SpringBootTest
class ResetPasswordPerfilIntegrationTest {

    private static final String CURRENT = "Senha@123";
    private static final String NEW = "OutraSenha@456";

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User user;
    private User other;

    @BeforeEach
    void setUp() {
        user = createUser();
        other = createUser();
    }

    @AfterEach
    void tearDown() {
        userRepository.deleteById(user.getId());
        userRepository.deleteById(other.getId());
    }

    @Test
    void onlyTheNewPasswordLogsInAfterwards() {
        change(CURRENT, NEW);

        assertThrows(BadCredentialsException.class, () -> login(user, CURRENT));
        login(user, NEW);
    }

    @Test
    void everySessionOfTheUserIsRevoked() {
        String phone = login(user, CURRENT);
        String laptop = login(user, CURRENT);
        String otherSession = login(other, CURRENT);

        change(CURRENT, NEW);

        assertThrows(UnauthorizedException.class, () -> authService.refreshToken(phone));
        assertThrows(UnauthorizedException.class, () -> authService.refreshToken(laptop));
        authService.refreshToken(otherSession);
    }

    @Test
    void rejectedChangeKeepsPasswordAndSession() {
        String session = login(user, CURRENT);
        String hash = reload().getPassword();

        assertThrows(InvalidPasswordException.class, () -> change("SenhaErrada@1", NEW));

        assertEquals(hash, reload().getPassword());
        assertEquals(1, reload().getFailedLoginAttempts());
        authService.refreshToken(session);
    }

    @Test
    void fiveWrongCurrentPasswordsLockTheAccount() {
        for (int i = 0; i < 5; i++) {
            assertThrows(InvalidPasswordException.class, () -> change("SenhaErrada@1", NEW));
        }

        assertThrows(AccountLockedException.class, () -> change(CURRENT, NEW));
    }

    private void change(String current, String newPassword) {
        authService.resetPasswordByPerfil(user.getEmail(),
                new UpdatePasswordByPerfilDTO(current, newPassword, newPassword));
    }

    private String login(User who, String password) {
        return authService.login(new LoginDTO(who.getEmail(), password)).refreshToken();
    }

    private User createUser() {
        String cpf = "%011d".formatted(ThreadLocalRandom.current().nextLong(100_000_000_000L));
        User novo = new User();
        novo.setCpf(cpf);
        novo.setName("Teste de troca de senha");
        novo.setEmail("senha-" + cpf + "@example.com");
        novo.setPassword(passwordEncoder.encode(CURRENT));
        return userRepository.save(novo);
    }

    private User reload() {
        return userRepository.findById(user.getId()).orElseThrow();
    }
}
