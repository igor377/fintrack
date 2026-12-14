package com.fintrack.demo.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.inOrder;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fintrack.demo.auth.entity.PasswordResetToken;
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
}
