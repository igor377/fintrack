package com.fintrack.demo.auth.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fintrack.demo.auth.dto.LoginDTO;
import com.fintrack.demo.auth.dto.LoginResponseDTO;
import com.fintrack.demo.shared.util.EmailUtil;
import com.fintrack.demo.user.entity.User;

@Service 
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final AccessTokenService accessTokenService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(AuthenticationManager authenticationManager, AccessTokenService accessTokenService, RefreshTokenService refreshTokenService) {
        this.authenticationManager = authenticationManager;
        this.accessTokenService = accessTokenService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional 
    public LoginResponseDTO login(LoginDTO loginDTO) {
        var usernamePassword = new UsernamePasswordAuthenticationToken(
            EmailUtil.normalizeEmail(loginDTO.email()), loginDTO.password());
        Authentication auth = authenticationManager.authenticate(usernamePassword);
        User user = (User) auth.getPrincipal();
        String accessToken = accessTokenService.generateToken(auth.getName(), user.getRole().name());
        String refreshToken = refreshTokenService.generateRefreshToken(user);
        return new LoginResponseDTO(accessToken, refreshToken);
    }

    @Transactional 
    public LoginResponseDTO refreshToken(String refreshToken) {
        User user = refreshTokenService.validateRefreshToken(refreshToken);
        String accessToken = accessTokenService.generateToken(user.getEmail(), user.getRole().name());
        String newRefreshToken = refreshTokenService.generateRefreshToken(user);
        return new LoginResponseDTO(accessToken, newRefreshToken);
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokenService.revokeTokenByHash(refreshToken);
    }
    
}
