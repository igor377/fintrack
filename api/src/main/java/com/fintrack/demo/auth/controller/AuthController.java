package com.fintrack.demo.auth.controller;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fintrack.demo.auth.dto.LoginDTO;
import com.fintrack.demo.auth.dto.LoginResponseDTO;
import com.fintrack.demo.auth.service.AuthService;

@RestController 
@RequestMapping("/api/auth")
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
    
}
