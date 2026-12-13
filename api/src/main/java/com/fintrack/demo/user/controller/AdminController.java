package com.fintrack.demo.user.controller;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fintrack.demo.user.dto.UpdateRoleDTO;
import com.fintrack.demo.user.dto.UserResponseDTO;
import com.fintrack.demo.user.service.AdminService;

@RestController
@RequestMapping("/admin")
public class AdminController {
    
    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @PostMapping("/update-role")
    public ResponseEntity<UserResponseDTO> updateUserRole(@AuthenticationPrincipal String loggedEmail, @Valid @RequestBody UpdateRoleDTO updateRoleDTO) {
        UserResponseDTO updatedUser = adminService.updateUserRole(loggedEmail, updateRoleDTO);
        return ResponseEntity.ok(updatedUser);
    }
}
