package com.fintrack.demo.auth.service;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fintrack.demo.auth.entity.RefreshToken;
import com.fintrack.demo.auth.repository.RefreshTokenRepository;
import com.fintrack.demo.auth.util.TokenUtil;
import com.fintrack.demo.shared.exception.UnauthorizedException;
import com.fintrack.demo.user.entity.User;

@Service 
public class RefreshTokenService {
    
    private final RefreshTokenRepository refreshTokenRepository;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional 
    public String generateRefreshToken(User user) {
        String refreshToken = TokenUtil.generateRandomToken();
        RefreshToken entity = new RefreshToken();
        entity.setTokenHash(TokenUtil.hashToken(refreshToken));
        entity.setExpiresAt(OffsetDateTime.now().plusDays(7));
        entity.setUser(user);
        refreshTokenRepository.save(entity);
        return refreshToken;
    }

    @Transactional
    public User validateRefreshToken(String refreshToken) {
        String tokenHash = TokenUtil.hashToken(refreshToken);
        RefreshToken entity = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (entity.getExpiresAt().isBefore(OffsetDateTime.now())) {
            throw new UnauthorizedException("Refresh token has expired");
        }

        if (entity.getRevokedAt() != null) {
            refreshTokenRepository.revokeAllActiveTokensForUser(entity.getUser().getId(), OffsetDateTime.now());
            throw new UnauthorizedException("Refresh token has been revoked");
        }

        refreshTokenRepository.revokeTokenByHash(tokenHash, OffsetDateTime.now());

        return entity.getUser();
        
    }

    @Transactional
    public void revokeTokenByHash(String refreshToken) {
        String tokenHash = TokenUtil.hashToken(refreshToken);
        refreshTokenRepository.revokeTokenByHash(tokenHash, OffsetDateTime.now());
    }

    @Transactional
    public void revokeTokensByUserId(UUID userId) {
        refreshTokenRepository.revokeAllActiveTokensForUser(userId, OffsetDateTime.now());
    }
}
