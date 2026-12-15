package com.fintrack.demo.auth.service;

import java.time.Clock;
import java.time.OffsetDateTime;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fintrack.demo.auth.dto.LoginDTO;
import com.fintrack.demo.auth.dto.LoginResponseDTO;
import com.fintrack.demo.auth.dto.UpdatePasswordByEmailDTO;
import com.fintrack.demo.auth.email.PasswordResetMailer;
import com.fintrack.demo.auth.event.PasswordChangedEvent;
import com.fintrack.demo.auth.exception.AccountLockedException;
import com.fintrack.demo.auth.exception.InvalidPasswordException;
import com.fintrack.demo.shared.exception.ResourceNotFoundException;
import com.fintrack.demo.shared.util.EmailUtil;
import com.fintrack.demo.user.dto.UpdatePasswordByPerfilDTO;
import com.fintrack.demo.user.dto.UserResponseDTO;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.repository.UserRepository;
import com.fintrack.demo.user.service.UserService;

@Service 
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final AccessTokenService accessTokenService;
    private final RefreshTokenService refreshTokenService;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final UserService userService;
    private final Clock clock;
    private final PasswordResetTokenService passwordResetTokenService;
    private final PasswordResetMailer passwordResetMailer;
    private final ApplicationEventPublisher eventPublisher;

    public AuthService(AuthenticationManager authenticationManager, AccessTokenService accessTokenService, RefreshTokenService refreshTokenService, 
        UserRepository userRepository, UserService userService, Clock clock, PasswordEncoder passwordEncoder,
        PasswordResetTokenService passwordResetTokenService, PasswordResetMailer passwordResetMailer, ApplicationEventPublisher eventPublisher) {
        this.authenticationManager = authenticationManager;
        this.accessTokenService = accessTokenService;
        this.refreshTokenService = refreshTokenService;
        this.passwordEncoder = passwordEncoder;
        this.userRepository = userRepository;
        this.userService = userService;
        this.clock = clock;
        this.passwordResetTokenService = passwordResetTokenService;
        this.passwordResetMailer = passwordResetMailer;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public LoginResponseDTO login(LoginDTO loginDTO) {
        String email = EmailUtil.normalizeEmail(loginDTO.email());
        User user = userRepository.findByEmailForUpdate(email).orElse(null);

        if (user != null) {
            assertNotLocked(user);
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
    
    @Transactional(noRollbackFor = InvalidPasswordException.class)
    public UserResponseDTO resetPasswordByPerfil(String loggedEmail, UpdatePasswordByPerfilDTO updatePasswordDTO) {
        User user = userRepository.findByEmailForUpdate(loggedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        assertNotLocked(user);

        if (!passwordEncoder.matches(updatePasswordDTO.currentPassword(), user.getPassword())) {
            userService.incrementFailedLoginAttempts(user);
            throw new InvalidPasswordException("Current password is incorrect");
        }

        if (passwordEncoder.matches(updatePasswordDTO.newPassword(), user.getPassword())) {
            throw new InvalidPasswordException("New password cannot be the same as the current password");
        }

        if (!updatePasswordDTO.newPassword().equals(updatePasswordDTO.confirmPassword())) {
            throw new InvalidPasswordException("New password and confirm password do not match");
        }

        refreshTokenService.revokeTokensByUserId(user.getId());
        userService.resetFailedLoginAttempts(user);
        UserResponseDTO response = userService.resetPassword(user, updatePasswordDTO.newPassword());
        eventPublisher.publishEvent(new PasswordChangedEvent(user.getEmail()));
        return response;
    }

    private void assertNotLocked(User user) {
        if (user.getLockoutUntil() != null && user.getLockoutUntil().isAfter(OffsetDateTime.now(clock))) {
            throw new AccountLockedException("Account is locked until " + user.getLockoutUntil());
        }
    }

    // sem @Transactional: o token precisa estar commitado antes do envio do e-mail
    public void generateForgotPasswordToken(String email) {
        User user = userRepository.findByEmail(EmailUtil.normalizeEmail(email))
                .orElse(null);

        if (user == null) {
            return; 
        }

        String token = passwordResetTokenService.replaceToken(user);
        
        passwordResetMailer.send(user.getEmail(), token);
    }

    @Transactional
    public void resetPasswordByToken(UpdatePasswordByEmailDTO newPasswordDTO) {
        User user = passwordResetTokenService.validateToken(newPasswordDTO.token());

        if (!newPasswordDTO.newPassword().equals(newPasswordDTO.confirmPassword())) {
            throw new InvalidPasswordException("New password and confirm password do not match");
        }

        passwordResetTokenService.invalidateTokens(user);
        refreshTokenService.revokeTokensByUserId(user.getId());
        userService.resetFailedLoginAttempts(user);
        userService.resetPassword(user, newPasswordDTO.newPassword());
        eventPublisher.publishEvent(new PasswordChangedEvent(user.getEmail()));
    }
}
