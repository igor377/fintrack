package com.fintrack.demo.auth.service;

import java.time.OffsetDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fintrack.demo.auth.entity.RefreshToken;
import com.fintrack.demo.auth.repository.RefreshTokenRepository;
import com.fintrack.demo.auth.util.TokenUtil;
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
}
