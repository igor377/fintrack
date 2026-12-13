package com.fintrack.demo.auth.service;

import java.time.Clock;
import java.time.OffsetDateTime;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fintrack.demo.auth.dto.LoginDTO;
import com.fintrack.demo.auth.dto.LoginResponseDTO;
import com.fintrack.demo.auth.exception.AccountLockedException;
import com.fintrack.demo.shared.util.EmailUtil;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.repository.UserRepository;
import com.fintrack.demo.user.service.UserService;

@Service 
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final AccessTokenService accessTokenService;
    private final RefreshTokenService refreshTokenService;
    private final UserRepository userRepository;
    private final UserService userService;
    private final Clock clock;

    public AuthService(AuthenticationManager authenticationManager, AccessTokenService accessTokenService, RefreshTokenService refreshTokenService, UserRepository userRepository, UserService userService, Clock clock) {
        this.authenticationManager = authenticationManager;
        this.accessTokenService = accessTokenService;
        this.refreshTokenService = refreshTokenService;
        this.userRepository = userRepository;
        this.userService = userService;
        this.clock = clock;
    }

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public LoginResponseDTO login(LoginDTO loginDTO) {
        String email = EmailUtil.normalizeEmail(loginDTO.email());
        User user = userRepository.findByEmailForUpdate(email).orElse(null);

        if (user != null && user.getLockoutUntil() != null
                && user.getLockoutUntil().isAfter(OffsetDateTime.now(clock))) {
            throw new AccountLockedException("Account is locked until " + user.getLockoutUntil());
        }

        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, loginDTO.password()));
        } catch (BadCredentialsException e) {
            if (user != null) {
                userService.incrementFailedLoginAttempts(user);
            }
            throw e;
        }

        userService.resetFailedLoginAttempts(user);
        String accessToken = accessTokenService.generateToken(user.getEmail(), user.getRole().name());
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
