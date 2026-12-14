package com.fintrack.demo.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fintrack.demo.auth.entity.PasswordResetToken;
import com.fintrack.demo.auth.exception.InvalidResetTokenException;
import com.fintrack.demo.auth.repository.PasswordResetTokenRepository;
import com.fintrack.demo.auth.util.TokenUtil;
import com.fintrack.demo.user.entity.User;

/** Troca do token de recuperação: invalida os anteriores e grava só o hash do novo. */
@ExtendWith(MockitoExtension.class)
class PasswordResetTokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");

    @Mock
    private PasswordResetTokenRepository repository;

    @Test
    void invalidatesThePreviousTokensAndSavesTheHashOfTheNewOne() {
        User user = new User();
        user.setId(UUID.randomUUID());
        PasswordResetTokenService service = new PasswordResetTokenService(repository,
                Clock.fixed(NOW, ZoneOffset.UTC));
        OffsetDateTime now = OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC);

        String token = service.replaceToken(user);

        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        InOrder order = inOrder(repository);
        order.verify(repository).invalidateTokens(user.getId(), now);
        order.verify(repository).save(saved.capture());

        assertEquals(user, saved.getValue().getUser());
        assertNotEquals(token, saved.getValue().getTokenHash());
        assertEquals(TokenUtil.hashToken(token), saved.getValue().getTokenHash());
        assertEquals(now.plusMinutes(5), saved.getValue().getExpiresAt());
        assertNull(saved.getValue().getUsedAt());
    }

    @Test
    void validTokenReturnsItsOwner() {
        PasswordResetToken entity = stored(NOW.plusSeconds(60), null);

        assertEquals(entity.getUser(), service().validateToken("token"));
    }

    @Test
    void unknownTokenIsRejected() {
        when(repository.findByTokenHash(TokenUtil.hashToken("token"))).thenReturn(Optional.empty());

        assertRejected("Invalid token");
    }

    @Test
    void expiredTokenIsRejected() {
        stored(NOW.minusSeconds(1), null);

        assertRejected("Token has expired");
    }

    @Test
    void usedTokenIsRejected() {
        stored(NOW.plusSeconds(60), NOW.minusSeconds(10));

        assertRejected("Token has already been used");
    }

    private PasswordResetTokenService service() {
        return new PasswordResetTokenService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private void assertRejected(String message) {
        InvalidResetTokenException e = assertThrows(InvalidResetTokenException.class,
                () -> service().validateToken("token"));

        assertEquals(message, e.getMessage());
    }

    private PasswordResetToken stored(Instant expiresAt, Instant usedAt) {
        PasswordResetToken entity = new PasswordResetToken();
        entity.setUser(new User());
        entity.setExpiresAt(expiresAt.atOffset(ZoneOffset.UTC));
        entity.setUsedAt(usedAt == null ? null : usedAt.atOffset(ZoneOffset.UTC));
        when(repository.findByTokenHash(TokenUtil.hashToken("token"))).thenReturn(Optional.of(entity));
        return entity;
    }
}
