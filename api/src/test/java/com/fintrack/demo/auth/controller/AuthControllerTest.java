package com.fintrack.demo.auth.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.fintrack.demo.auth.email.PasswordResetMailer;
import com.fintrack.demo.auth.entity.PasswordResetToken;
import com.fintrack.demo.auth.entity.RefreshToken;
import com.fintrack.demo.auth.repository.PasswordResetTokenRepository;
import com.fintrack.demo.auth.repository.RefreshTokenRepository;
import com.fintrack.demo.auth.service.AccessTokenService;
import com.fintrack.demo.auth.service.AuthService;
import com.fintrack.demo.auth.service.PasswordResetTokenService;
import com.fintrack.demo.auth.service.RefreshTokenService;
import com.fintrack.demo.auth.service.UserDetailsServiceImpl;
import com.fintrack.demo.auth.util.TokenUtil;
import com.fintrack.demo.config.ClockConfig;
import com.fintrack.demo.config.SecurityConfig;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.repository.UserRepository;
import com.fintrack.demo.user.service.UserService;
import com.jayway.jsonpath.JsonPath;

/** Login e filtro JWT com a segurança ativa; só os repositórios são simulados. */
@WebMvcTest(AuthController.class)
@Import({ SecurityConfig.class, AuthService.class, AccessTokenService.class, RefreshTokenService.class,
        UserDetailsServiceImpl.class, UserService.class, PasswordResetTokenService.class, ClockConfig.class })
@TestPropertySource(properties = "jwt.access.token=" + AuthControllerTest.SECRET)
class AuthControllerTest {

    static final String SECRET = "segredo-apenas-para-testes-123456";

    private static final String EMAIL = "maria@example.com";
    private static final String PASSWORD = "Senha@123";
    // rota inexistente: 401 quando barrada pela segurança, 404 quando autenticada
    private static final String PROTECTED_PATH = "/rota-protegida";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AccessTokenService accessTokenService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private RefreshTokenRepository refreshTokenRepository;

    @MockitoBean
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @MockitoBean
    private PasswordResetMailer passwordResetMailer;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setName("Maria Silva");
        user.setEmail(EMAIL);
        user.setPassword(passwordEncoder.encode(PASSWORD));

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(userRepository.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
    }

    @Test
    void validCredentialsReturnTokens() throws Exception {
        String body = login(EMAIL, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        // se renomear o campo para accessToken, ajuste aqui
        String accessToken = JsonPath.read(body, "$.acessToken");
        DecodedJWT jwt = accessTokenService.validateToken(accessToken).orElseThrow();

        assertEquals(EMAIL, jwt.getSubject());
        assertEquals("USER", jwt.getClaim("role").asString());

        Duration lifetime = Duration.between(Instant.now(), jwt.getExpiresAtAsInstant());
        assertTrue(lifetime.toMinutes() >= 9 && lifetime.toMinutes() <= 10);
    }

    @Test
    void emailIsCaseInsensitive() throws Exception {
        login("Maria@Example.com", PASSWORD).andExpect(status().isOk());
    }

    @Test
    void storesOnlyTheHashOfTheRefreshToken() throws Exception {
        String body = login(EMAIL, PASSWORD)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String refreshToken = JsonPath.read(body, "$.refreshToken");

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());

        assertNotEquals(refreshToken, saved.getValue().getTokenHash());
        assertEquals(TokenUtil.hashToken(refreshToken), saved.getValue().getTokenHash());
        assertTrue(saved.getValue().getExpiresAt().isAfter(OffsetDateTime.now().plusDays(6)));
    }

    @Test
    void wrongPasswordReturnsUnauthorized() throws Exception {
        login(EMAIL, "SenhaErrada@1")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha inválidos"));

        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void unknownEmailHasTheSameResponseAsWrongPassword() throws Exception {
        login("ninguem@example.com", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha inválidos"));

        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void fiveWrongPasswordsLockTheAccountEvenForTheRightOne() throws Exception {
        for (int i = 0; i < 5; i++) {
            login(EMAIL, "SenhaErrada@1").andExpect(status().isUnauthorized());
        }

        login(EMAIL, PASSWORD)
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.title").value("Account Locked"));

        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void successfulLoginRestartsTheCount() throws Exception {
        for (int i = 0; i < 4; i++) {
            login(EMAIL, "SenhaErrada@1").andExpect(status().isUnauthorized());
        }
        login(EMAIL, PASSWORD).andExpect(status().isOk());

        assertEquals(0, user.getFailedLoginAttempts());
        login(EMAIL, "SenhaErrada@1").andExpect(status().isUnauthorized());
        login(EMAIL, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void blankFieldsReturnBadRequest() throws Exception {
        login("", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void protectedRouteWithoutTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(get(PROTECTED_PATH))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedRouteAcceptsValidToken() throws Exception {
        accessProtectedRoute(accessTokenService.generateToken(EMAIL, "USER"))
                .andExpect(status().isNotFound());
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() throws Exception {
        String forged = JWT.create()
                .withIssuer("fintrack")
                .withSubject(EMAIL)
                .withClaim("role", "ADMIN")
                .withExpiresAt(Instant.now().plusSeconds(60))
                .sign(Algorithm.HMAC256("outro-segredo-qualquer-1234567890"));

        accessProtectedRoute(forged).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        String expired = JWT.create()
                .withIssuer("fintrack")
                .withSubject(EMAIL)
                .withClaim("role", "USER")
                .withExpiresAt(Instant.now().minusSeconds(60))
                .sign(Algorithm.HMAC256(SECRET));

        accessProtectedRoute(expired).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutWithoutAccessTokenReturnsNoContent() throws Exception {
        logout("qualquer-refresh-token").andExpect(status().isNoContent());
    }

    @Test
    void logoutRevokesTheHashOfTheRefreshToken() throws Exception {
        String refreshToken = "refresh-token-do-cliente";

        logout(refreshToken).andExpect(status().isNoContent());

        verify(refreshTokenRepository).revokeTokenByHash(eq(TokenUtil.hashToken(refreshToken)), any(OffsetDateTime.class));
        verify(refreshTokenRepository, never()).revokeAllActiveTokensForUser(any(), any());
    }

    @Test
    void logoutIsIdempotent() throws Exception {
        // a segunda chamada não pode virar "token reusado" e derrubar as outras sessões
        logout("refresh-token-do-cliente").andExpect(status().isNoContent());
        logout("refresh-token-do-cliente").andExpect(status().isNoContent());

        verify(refreshTokenRepository, never()).revokeAllActiveTokensForUser(any(), any());
    }

    @Test
    void logoutWithBlankTokenReturnsBadRequest() throws Exception {
        logout("")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.refreshToken").exists());

        verify(refreshTokenRepository, never()).revokeTokenByHash(any(), any());
    }

    @Test
    void passwordChangeWithoutTokenReturnsUnauthorized() throws Exception {
        changePassword(null, PASSWORD, "OutraSenha@456", "OutraSenha@456")
                .andExpect(status().isUnauthorized());

        verify(userRepository, never()).save(any());
    }

    @Test
    void passwordChangeSavesTheNewHashAndRevokesTheSessions() throws Exception {
        when(userRepository.save(user)).thenReturn(user);

        changePassword(userToken(), PASSWORD, "OutraSenha@456", "OutraSenha@456")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.password").doesNotExist());

        assertTrue(passwordEncoder.matches("OutraSenha@456", user.getPassword()));
        verify(refreshTokenRepository).revokeAllActiveTokensForUser(eq(user.getId()), any(OffsetDateTime.class));
    }

    @Test
    void passwordChangeWithWrongCurrentPasswordReturnsBadRequest() throws Exception {
        changePassword(userToken(), "SenhaErrada@1", "OutraSenha@456", "OutraSenha@456")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid Password"));

        assertEquals(1, user.getFailedLoginAttempts());
        assertTrue(passwordEncoder.matches(PASSWORD, user.getPassword()));
        verify(refreshTokenRepository, never()).revokeAllActiveTokensForUser(any(), any());
    }

    @Test
    void weakNewPasswordReturnsBadRequest() throws Exception {
        changePassword(userToken(), "", "fraca", "fraca")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currentPassword").exists())
                .andExpect(jsonPath("$.errors.newPassword").exists())
                .andExpect(jsonPath("$.errors.confirmPassword").exists());

        verify(userRepository, never()).save(any());
    }

    @Test
    void newPasswordOverTheBcryptByteLimitReturnsBadRequest() throws Exception {
        String tooLong = "Aa1@" + "é".repeat(40); // 44 caracteres, 84 bytes

        changePassword(userToken(), PASSWORD, tooLong, tooLong)
                .andExpect(status().isBadRequest());

        verify(userRepository, never()).save(any());
        verify(refreshTokenRepository, never()).revokeAllActiveTokensForUser(any(), any());
    }

    @Test
    void forgotPasswordIsPublicAndSendsTheLink() throws Exception {
        forgotPassword("Maria@Example.com").andExpect(status().isNoContent());

        verify(passwordResetMailer).send(eq(EMAIL), anyString());
    }

    @Test
    void forgotPasswordOfUnknownEmailHasTheSameResponseAndSendsNothing() throws Exception {
        forgotPassword("ninguem@example.com").andExpect(status().isNoContent());

        verify(passwordResetTokenRepository, never()).save(any());
        verifyNoInteractions(passwordResetMailer);
    }

    @Test
    void forgotPasswordWithInvalidEmailReturnsBadRequest() throws Exception {
        forgotPassword("sem-arroba")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());

        verifyNoInteractions(passwordResetMailer);
    }

    private ResultActions forgotPassword(String email) throws Exception {
        String body = """
                {"email": "%s"}
                """.formatted(email);

        return mockMvc.perform(post("/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    @Test
    void resetByTokenIsPublicChangesThePasswordAndConsumesTheToken() throws Exception {
        storedResetToken(OffsetDateTime.now().plusMinutes(5), null);
        when(userRepository.save(user)).thenReturn(user);

        resetPassword("token-do-email", "OutraSenha@456", "OutraSenha@456")
                .andExpect(status().isNoContent());

        assertTrue(passwordEncoder.matches("OutraSenha@456", user.getPassword()));
        verify(passwordResetTokenRepository).invalidateTokens(eq(user.getId()), any(OffsetDateTime.class));
        verify(refreshTokenRepository).revokeAllActiveTokensForUser(eq(user.getId()), any(OffsetDateTime.class));
    }

    @Test
    void resetWithUnknownTokenReturnsBadRequest() throws Exception {
        resetPassword("token-inventado", "OutraSenha@456", "OutraSenha@456")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid reset token"));

        verify(userRepository, never()).save(any());
    }

    @Test
    void resetWithExpiredOrUsedTokenReturnsBadRequest() throws Exception {
        storedResetToken(OffsetDateTime.now().minusMinutes(1), null);
        resetPassword("token-do-email", "OutraSenha@456", "OutraSenha@456")
                .andExpect(status().isBadRequest());

        storedResetToken(OffsetDateTime.now().plusMinutes(5), OffsetDateTime.now());
        resetPassword("token-do-email", "OutraSenha@456", "OutraSenha@456")
                .andExpect(status().isBadRequest());

        verify(userRepository, never()).save(any());
    }

    @Test
    void resetWithDifferentConfirmationKeepsTheToken() throws Exception {
        storedResetToken(OffsetDateTime.now().plusMinutes(5), null);

        resetPassword("token-do-email", "OutraSenha@456", "OutraSenha@457")
                .andExpect(status().isBadRequest());

        verify(passwordResetTokenRepository, never()).invalidateTokens(any(), any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void resetWithWeakPasswordReturnsBadRequest() throws Exception {
        resetPassword("token-do-email", "fraca", "fraca")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").exists());

        verify(passwordResetTokenRepository, never()).findByTokenHash(anyString());
    }

    private void storedResetToken(OffsetDateTime expiresAt, OffsetDateTime usedAt) {
        PasswordResetToken entity = new PasswordResetToken();
        entity.setUser(user);
        entity.setExpiresAt(expiresAt);
        entity.setUsedAt(usedAt);
        when(passwordResetTokenRepository.findByTokenHash(TokenUtil.hashToken("token-do-email")))
                .thenReturn(Optional.of(entity));
    }

    private ResultActions resetPassword(String token, String newPassword, String confirm) throws Exception {
        String body = """
                {"token": "%s", "newPassword": "%s", "confirmPassword": "%s"}
                """.formatted(token, newPassword, confirm);

        return mockMvc.perform(post("/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String userToken() {
        return accessTokenService.generateToken(EMAIL, "USER");
    }

    private ResultActions changePassword(String token, String current, String newPassword, String confirm)
            throws Exception {
        String body = """
                {"currentPassword": "%s", "newPassword": "%s", "confirmPassword": "%s"}
                """.formatted(current, newPassword, confirm);
        var request = post("/auth/reset-password-perfil")
                .contentType(MediaType.APPLICATION_JSON)
                .characterEncoding("UTF-8")
                .content(body);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    private ResultActions logout(String refreshToken) throws Exception {
        String body = """
                {"refreshToken": "%s"}
                """.formatted(refreshToken);

        return mockMvc.perform(post("/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions login(String email, String password) throws Exception {
        String body = """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);

        return mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions accessProtectedRoute(String token) throws Exception {
        return mockMvc.perform(get(PROTECTED_PATH)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
