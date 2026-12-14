package com.fintrack.demo.auth.service;

import java.time.Clock;
import java.time.OffsetDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fintrack.demo.auth.entity.PasswordResetToken;
import com.fintrack.demo.auth.exception.InvalidResetTokenException;
import com.fintrack.demo.auth.repository.PasswordResetTokenRepository;
import com.fintrack.demo.auth.util.TokenUtil;
import com.fintrack.demo.user.entity.User;

@Service
public class PasswordResetTokenService {

    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final Clock clock;

    public PasswordResetTokenService(PasswordResetTokenRepository passwordResetTokenRepository, Clock clock) {
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.clock = clock;
    }

    @Transactional
    public String replaceToken(User user) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        passwordResetTokenRepository.invalidateTokens(user.getId(), now);

        String token = TokenUtil.generateRandomToken();
        PasswordResetToken entity = new PasswordResetToken();
        entity.setUser(user);
        entity.setTokenHash(TokenUtil.hashToken(token));
        entity.setExpiresAt(now.plusMinutes(5));
        passwordResetTokenRepository.save(entity);

        return token;
    }

    @Transactional
    public User validateToken(String token) {
        PasswordResetToken entity = passwordResetTokenRepository.findByTokenHash(TokenUtil.hashToken(token))
                .orElseThrow(() -> new InvalidResetTokenException("Invalid token"));

        if (entity.getExpiresAt().isBefore(OffsetDateTime.now(clock))) {
            throw new InvalidResetTokenException("Token has expired");
        }

        if (entity.getUsedAt() != null) {
            throw new InvalidResetTokenException("Token has already been used");
        }

        return entity.getUser();
    }

    @Transactional
    public void invalidateTokens(User user) {
        passwordResetTokenRepository.invalidateTokens(user.getId(), OffsetDateTime.now(clock));
    }
    
}
