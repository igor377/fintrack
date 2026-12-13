package com.fintrack.demo.user.controller;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fintrack.demo.user.dto.ProfileResponseDTO;
import com.fintrack.demo.user.dto.UpdateProfileDTO;
import com.fintrack.demo.user.service.UserService;

@RestController
@RequestMapping("/usuarios/me")
public class ProfileController {

    private final UserService userService;

    public ProfileController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<ProfileResponseDTO> getProfile(@AuthenticationPrincipal String loggedEmail) {
        return ResponseEntity.ok(userService.getProfile(loggedEmail));
    }

    @PutMapping
    public ResponseEntity<ProfileResponseDTO> updateProfile(@AuthenticationPrincipal String loggedEmail,
            @Valid @RequestBody UpdateProfileDTO updateProfileDTO) {
        return ResponseEntity.ok(userService.updateProfile(loggedEmail, updateProfileDTO));
    }
}
