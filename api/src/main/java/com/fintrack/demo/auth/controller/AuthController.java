package com.fintrack.demo.auth.controller;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fintrack.demo.auth.dto.ForgotPasswordDTO;
import com.fintrack.demo.auth.dto.LoginDTO;
import com.fintrack.demo.auth.dto.LoginResponseDTO;
import com.fintrack.demo.auth.dto.RefreshTokenDTO;
import com.fintrack.demo.auth.dto.UpdatePasswordByEmailDTO;
import com.fintrack.demo.auth.service.AuthService;
import com.fintrack.demo.user.dto.UpdatePasswordByPerfilDTO;
import com.fintrack.demo.user.dto.UserResponseDTO;

@RestController 
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(@Valid @RequestBody LoginDTO data) {
        LoginResponseDTO responseDTO = this.authService.login(data);
        return ResponseEntity.ok(responseDTO);
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponseDTO> refresh(@Valid @RequestBody RefreshTokenDTO data) {
        LoginResponseDTO responseDTO = this.authService.refreshToken(data.refreshToken());
        return ResponseEntity.ok(responseDTO);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenDTO data) {
        this.authService.logout(data.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password-perfil")
    public ResponseEntity<UserResponseDTO> resetPasswordByPerfil(@Valid @RequestBody UpdatePasswordByPerfilDTO data, @AuthenticationPrincipal String loggedEmail) {
        UserResponseDTO responseDTO = this.authService.resetPasswordByPerfil(loggedEmail, data);
        return ResponseEntity.ok(responseDTO);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordDTO data) {
        this.authService.generateForgotPasswordToken(data.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPasswordByToken(@Valid @RequestBody UpdatePasswordByEmailDTO data) {
        this.authService.resetPasswordByToken(data);
        return ResponseEntity.noContent().build();
    }
}
