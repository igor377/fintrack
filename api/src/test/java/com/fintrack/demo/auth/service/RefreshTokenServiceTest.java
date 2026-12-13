package com.fintrack.demo.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fintrack.demo.auth.entity.RefreshToken;
import com.fintrack.demo.auth.repository.RefreshTokenRepository;
import com.fintrack.demo.auth.util.TokenUtil;
import com.fintrack.demo.shared.exception.UnauthorizedException;
import com.fintrack.demo.user.entity.User;

/** Regras de validação e rotação do refresh token; o repositório é simulado. */
@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final String RAW_TOKEN = "refresh-token-em-texto-puro";
    private static final String TOKEN_HASH = TokenUtil.hashToken(RAW_TOKEN);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("maria@example.com");
    }

    @Test
    void validTokenReturnsUserAndRevokesIt() {
        RefreshToken entity = token(OffsetDateTime.now().plusDays(1), null);
        when(refreshTokenRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(entity));

        User result = refreshTokenService.validateRefreshToken(RAW_TOKEN);

        assertSame(user, result);
        verify(refreshTokenRepository).revokeTokenByHash(eq(TOKEN_HASH), any(OffsetDateTime.class));
        verify(refreshTokenRepository, never()).revokeAllActiveTokensForUser(any(), any());
    }

    @Test
    void looksUpTheHashNotTheRawToken() {
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () -> refreshTokenService.validateRefreshToken(RAW_TOKEN));

        verify(refreshTokenRepository).findByTokenHash(TOKEN_HASH);
        verify(refreshTokenRepository, never()).findByTokenHash(RAW_TOKEN);
    }

    @Test
    void unknownTokenThrowsUnauthorized() {
        when(refreshTokenRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.empty());

        UnauthorizedException ex = assertThrows(UnauthorizedException.class,
                () -> refreshTokenService.validateRefreshToken(RAW_TOKEN));

        assertEquals("Invalid refresh token", ex.getMessage());
        verify(refreshTokenRepository, never()).revokeTokenByHash(any(), any());
        verify(refreshTokenRepository, never()).revokeAllActiveTokensForUser(any(), any());
    }

    @Test
    void expiredTokenThrowsUnauthorized() {
        RefreshToken entity = token(OffsetDateTime.now().minusMinutes(1), null);
        when(refreshTokenRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(entity));

        UnauthorizedException ex = assertThrows(UnauthorizedException.class,
                () -> refreshTokenService.validateRefreshToken(RAW_TOKEN));

        assertEquals("Refresh token has expired", ex.getMessage());
        verify(refreshTokenRepository, never()).revokeTokenByHash(any(), any());
        verify(refreshTokenRepository, never()).revokeAllActiveTokensForUser(any(), any());
    }

    @Test
    void reusedRevokedTokenRevokesAllTokensOfTheUser() {
        RefreshToken entity = token(OffsetDateTime.now().plusDays(1), OffsetDateTime.now().minusHours(1));
        when(refreshTokenRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(entity));

        UnauthorizedException ex = assertThrows(UnauthorizedException.class,
                () -> refreshTokenService.validateRefreshToken(RAW_TOKEN));

        assertEquals("Refresh token has been revoked", ex.getMessage());
        verify(refreshTokenRepository).revokeAllActiveTokensForUser(eq(user.getId()), any(OffsetDateTime.class));
        verify(refreshTokenRepository, never()).revokeTokenByHash(any(), any());
    }

    @Test
    void expiredAndRevokedTokenIsTreatedAsExpired() {
        // a verificação de expiração vem antes: não dispara a revogação em massa
        RefreshToken entity = token(OffsetDateTime.now().minusDays(1), OffsetDateTime.now().minusDays(2));
        when(refreshTokenRepository.findByTokenHash(TOKEN_HASH)).thenReturn(Optional.of(entity));

        UnauthorizedException ex = assertThrows(UnauthorizedException.class,
                () -> refreshTokenService.validateRefreshToken(RAW_TOKEN));

        assertEquals("Refresh token has expired", ex.getMessage());
        verify(refreshTokenRepository, never()).revokeAllActiveTokensForUser(any(), any());
    }

    @Test
    void revokeRevokesOnlyTheHashOfTheGivenToken() {
        refreshTokenService.revokeTokenByHash(RAW_TOKEN);

        verify(refreshTokenRepository).revokeTokenByHash(eq(TOKEN_HASH), any(OffsetDateTime.class));
        verify(refreshTokenRepository, never()).revokeTokenByHash(eq(RAW_TOKEN), any());
        verify(refreshTokenRepository, never()).revokeAllActiveTokensForUser(any(), any());
    }

    @Test
    void revokeDoesNotLookUpTheToken() {
        // logout não valida o token: inexistente, expirado ou já revogado, tudo vira um update sem efeito
        refreshTokenService.revokeTokenByHash(RAW_TOKEN);

        verify(refreshTokenRepository, never()).findByTokenHash(any());
    }

    private RefreshToken token(OffsetDateTime expiresAt, OffsetDateTime revokedAt) {
        RefreshToken entity = new RefreshToken();
        entity.setTokenHash(TOKEN_HASH);
        entity.setUser(user);
        entity.setExpiresAt(expiresAt);
        entity.setRevokedAt(revokedAt);
        return entity;
    }
}
